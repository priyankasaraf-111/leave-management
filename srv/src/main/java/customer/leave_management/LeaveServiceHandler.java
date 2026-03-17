package customer.leave_management;

import com.sap.cds.Result;
import com.sap.cds.ql.Update;
import com.sap.cds.ql.Insert;
import com.sap.cds.ql.Select;
import com.sap.cds.services.persistence.PersistenceService;
import com.sap.cds.services.handler.EventHandler;
import com.sap.cds.services.handler.annotations.*;
import com.sap.cds.services.cds.CdsCreateEventContext;
import com.sap.cds.services.cds.CdsReadEventContext;
import com.sap.cds.services.cds.CdsUpdateEventContext;
import com.sap.cds.services.ServiceException;
import com.sap.cds.services.ErrorStatuses;
import com.sap.cds.services.EventContext;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Handles all business logic for EmployeeService and ManagerService.
 *
 * Key rules:
 *  - Balance is deducted when leave is APPROVED (not on submit).
 *  - Balance is restored when an APPROVED leave is later REJECTED.
 *  - duration (days inclusive) is computed and stored on create.
 *  - Employees can only read their own leave requests / balances.
 *  - Managers can read / approve / reject all leave requests.
 */
@Component
@ServiceName(value = {"EmployeeService", "ManagerService"})
public class LeaveServiceHandler implements EventHandler {

    @Autowired
    private PersistenceService db;

    // CDS entity fully-qualified names (db layer)
    private static final String LEAVE_REQUESTS = "leave.LeaveRequests";
    private static final String LEAVE_BALANCE  = "leave.LeaveBalance";
    private static final String EMPLOYEES      = "leave.Employees";

    // =========================================================
    // EMPLOYEE SERVICE — CREATE LEAVE REQUEST
    // =========================================================

    @Before(event = "CREATE", entity = "EmployeeService.LeaveRequests")
    public void beforeCreateLeave(CdsCreateEventContext context) {

        List<Map<String, Object>> entries = context.getCqn().entries();

        for (Map<String, Object> entry : entries) {

            String user       = context.getUserInfo().getName();
            String employeeId = resolveEmployeeId(user);

            LocalDate startDate = parseDate(entry.get("startDate"));
            LocalDate endDate   = parseDate(entry.get("endDate"));

            if (startDate == null || endDate == null) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST, "startDate and endDate are required");
            }
            if (startDate.isAfter(endDate)) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST, "startDate must be before or equal to endDate");
            }
            if (startDate.isBefore(LocalDate.now())) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Cannot apply leave for past dates");
            }

            String leaveType = (String) entry.get("leaveType");
            if (leaveType == null || leaveType.isBlank()) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST, "leaveType is required");
            }

            // Overlap check — ignore REJECTED requests
            Result overlap = db.run(
                Select.from(LEAVE_REQUESTS)
                    .where(b -> b.get("employee_ID").eq(employeeId)
                        .and(b.get("startDate").le(endDate.toString()))
                        .and(b.get("endDate").ge(startDate.toString()))
                        .and(b.get("status").ne("REJECTED")))
            );
            if (overlap.rowCount() > 0) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                    "Leave dates overlap with an existing request");
            }

            // Balance check (check at submit time, deduct only on approval)
            long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
            int remaining = getRemainingBalance(employeeId, leaveType);
            if (remaining < days) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                    "Insufficient " + leaveType + " balance. Available: " + remaining + " day(s)");
            }

            // Set derived fields — employees cannot override these
            entry.put("employee_ID", employeeId);
            entry.put("status",      "PENDING");
            entry.put("duration",    (int) days);
            // Clear any values employee may have tried to set for locked fields
            entry.remove("approvedBy");
            entry.remove("comments");
        }
    }

    // =========================================================
    // EMPLOYEE SERVICE — DRAFT PATCH (auto-compute duration,
    //                                 lock status fields)
    // =========================================================

    @Before(event = "UPDATE", entity = "EmployeeService.LeaveRequests")
    public void beforeUpdateLeave(CdsUpdateEventContext context) {
        List<Map<String, Object>> entries = context.getCqn().entries();
        for (Map<String, Object> entry : entries) {
            // Lock — employees must never change these fields
            entry.remove("status");
            entry.remove("approvedBy");
            entry.remove("comments");

            // Auto-compute duration whenever dates are provided in the patch
            LocalDate startDate = parseDate(entry.get("startDate"));
            LocalDate endDate   = parseDate(entry.get("endDate"));

            if (startDate != null && endDate != null && !endDate.isBefore(startDate)) {
                long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
                entry.put("duration", (int) days);
            }
        }
    }

    // =========================================================
    // EMPLOYEE SERVICE — FILTER READ TO OWN DATA
    // =========================================================

    @Before(event = "READ", entity = "EmployeeService.MyLeaveRequests")
    public void beforeReadMyLeaveRequests(CdsReadEventContext context) {
        String user       = context.getUserInfo().getName();
        String employeeId = resolveEmployeeId(user);
        context.setCqn(
            Select.from("EmployeeService.MyLeaveRequests")
                .where(b -> b.get("employee_ID").eq(employeeId))
        );
    }

    @Before(event = "READ", entity = "EmployeeService.MyLeaveBalance")
    public void beforeReadMyLeaveBalance(CdsReadEventContext context) {
        String user       = context.getUserInfo().getName();
        String employeeId = resolveEmployeeId(user);
        context.setCqn(
            Select.from("EmployeeService.MyLeaveBalance")
                .where(b -> b.get("employee_ID").eq(employeeId))
        );
    }

    // =========================================================
    // MANAGER SERVICE — APPROVE
    // =========================================================

    @On(event = "approveRequest", entity = "ManagerService.LeaveRequests")
    public void approveRequest(EventContext context) {

        if (!context.getUserInfo().hasRole("MANAGER")) {
            throw new ServiceException(ErrorStatuses.FORBIDDEN, "Only managers can approve leave requests");
        }

        String id       = (String) context.get("ID");
        String comments = (String) context.get("comments");
        String approver = context.getUserInfo().getName();

        Map<String, Object> leave = fetchLeaveRequest(id);

        if (!"PENDING".equals(leave.get("status"))) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                "Only PENDING requests can be approved. Current status: " + leave.get("status"));
        }

        db.run(
            Update.entity(LEAVE_REQUESTS)
                .data("status",     "APPROVED")
                .data("approvedBy", approver)
                .data("comments",   comments != null ? comments : "")
                .where(b -> b.get("ID").eq(id))
        );

        // Deduct balance on approval
        String employeeId = (String) leave.get("employee_ID");
        String leaveType  = (String) leave.get("leaveType");
        int    duration   = leave.get("duration") != null ? (Integer) leave.get("duration") : 0;
        deductBalance(employeeId, leaveType, duration);

        context.put("return", "Approved successfully");
        context.setCompleted();
    }

    // =========================================================
    // MANAGER SERVICE — REJECT
    // =========================================================

    @On(event = "rejectRequest", entity = "ManagerService.LeaveRequests")
    public void rejectRequest(EventContext context) {

        if (!context.getUserInfo().hasRole("MANAGER")) {
            throw new ServiceException(ErrorStatuses.FORBIDDEN, "Only managers can reject leave requests");
        }

        String id       = (String) context.get("ID");
        String comments = (String) context.get("comments");
        String approver = context.getUserInfo().getName();

        Map<String, Object> leave = fetchLeaveRequest(id);

        if ("REJECTED".equals(leave.get("status"))) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Request is already rejected");
        }

        String previousStatus = (String) leave.get("status");

        db.run(
            Update.entity(LEAVE_REQUESTS)
                .data("status",     "REJECTED")
                .data("approvedBy", approver)
                .data("comments",   comments != null ? comments : "")
                .where(b -> b.get("ID").eq(id))
        );

        // Restore balance ONLY if it was previously APPROVED
        if ("APPROVED".equals(previousStatus)) {
            String employeeId = (String) leave.get("employee_ID");
            String leaveType  = (String) leave.get("leaveType");
            int    duration   = leave.get("duration") != null ? (Integer) leave.get("duration") : 0;
            restoreBalance(employeeId, leaveType, duration);
        }

        context.put("return", "Rejected successfully");
        context.setCompleted();
    }

    // =========================================================
    // PRIVATE HELPERS
    // =========================================================

    private Map<String, Object> fetchLeaveRequest(String id) {
        Result res = db.run(
            Select.from(LEAVE_REQUESTS).where(b -> b.get("ID").eq(id))
        );
        if (res.rowCount() == 0) {
            throw new ServiceException(ErrorStatuses.NOT_FOUND, "Leave request not found: " + id);
        }
        return res.single();
    }

    private int getRemainingBalance(String employeeId, String leaveType) {
        Result res = db.run(
            Select.from(LEAVE_BALANCE)
                .where(b -> b.get("employee_ID").eq(employeeId)
                    .and(b.get("leaveType").eq(leaveType)))
        );
        if (res.rowCount() == 0) return Integer.MAX_VALUE;
        Map<String, Object> bal = res.single();
        int total = bal.get("total") != null ? (Integer) bal.get("total") : 0;
        int used  = bal.get("used")  != null ? (Integer) bal.get("used")  : 0;
        return total - used;
    }

    private void deductBalance(String employeeId, String leaveType, int days) {
        Result res = db.run(
            Select.from(LEAVE_BALANCE)
                .where(b -> b.get("employee_ID").eq(employeeId)
                    .and(b.get("leaveType").eq(leaveType)))
        );
        if (res.rowCount() == 0) return;
        Map<String, Object> bal = res.single();
        int used = bal.get("used") != null ? (Integer) bal.get("used") : 0;
        db.run(
            Update.entity(LEAVE_BALANCE)
                .data("used", used + days)
                .where(b -> b.get("employee_ID").eq(employeeId)
                    .and(b.get("leaveType").eq(leaveType)))
        );
    }

    private void restoreBalance(String employeeId, String leaveType, int days) {
        Result res = db.run(
            Select.from(LEAVE_BALANCE)
                .where(b -> b.get("employee_ID").eq(employeeId)
                    .and(b.get("leaveType").eq(leaveType)))
        );
        if (res.rowCount() == 0) return;
        Map<String, Object> bal = res.single();
        int used = bal.get("used") != null ? (Integer) bal.get("used") : 0;
        db.run(
            Update.entity(LEAVE_BALANCE)
                .data("used", Math.max(0, used - days))
                .where(b -> b.get("employee_ID").eq(employeeId)
                    .and(b.get("leaveType").eq(leaveType)))
        );
    }

    private String resolveEmployeeId(String userId) {
        Result res = db.run(
            Select.from(EMPLOYEES).where(b -> b.get("userId").eq(userId))
        );
        if (res.rowCount() > 0) {
            return (String) res.single().get("ID");
        }
        String id = UUID.randomUUID().toString();
        db.run(
            Insert.into(EMPLOYEES).entry(Map.of(
                "ID",     id,
                "userId", userId,
                "name",   userId,
                "role",   "EMPLOYEE"
            ))
        );
        return id;
    }

    private LocalDate parseDate(Object raw) {
        if (raw == null) return null;
        if (raw instanceof LocalDate) return (LocalDate) raw;
        try { return LocalDate.parse(raw.toString()); }
        catch (Exception e) { return null; }
    }
}
