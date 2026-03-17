using { leave as db } from '../db/schema';

// ─────────────────────────────────────────────
//  Employee-facing service
// ─────────────────────────────────────────────
service EmployeeService @(path:'/odata/v4/EmployeeService') {

    // Read-only: logged-in employee's own requests (filtered in handler)
    @readonly
    entity MyLeaveRequests as projection on db.LeaveRequests {
        *,
        employee.name   as employeeName,
        employee.userId as employeeUserId
    };

    // Create new leave request
    @odata.draft.enabled
    @Capabilities: {
        Insertable : true,
        Updatable  : true,
        Deletable  : true
    }
    entity LeaveRequests   as projection on db.LeaveRequests
        actions {
            action submitLeave() returns LeaveRequests;
        };

    // Read-only: leave balance per type for logged-in employee
    @readonly
    entity MyLeaveBalance  as projection on db.LeaveBalance {
        *,
        (total - used) as remaining : Integer
    };

    // Fixed value-help for leave type dropdown
    @readonly
    entity LeaveTypeVH as projection on db.LeaveTypes;
}

// ─────────────────────────────────────────────
//  Manager-facing service
// ─────────────────────────────────────────────
service ManagerService @(path:'/odata/v4/ManagerService') {

    // All employees (read-only)
    @readonly
    entity Employees       as projection on db.Employees;

    // All leave requests (manager sees everything)
    entity LeaveRequests   as projection on db.LeaveRequests {
        *,
        employee.name     as employeeName,
        employee.userId   as employeeUserId
    } actions {
        action approveRequest(comments: String) returns String;
        action rejectRequest (comments: String) returns String;
    };

    // All balances (manager can inspect)
    @readonly
    entity LeaveBalance    as projection on db.LeaveBalance {
        *,
        (total - used) as remaining : Integer
    };

    // Manager actions
}