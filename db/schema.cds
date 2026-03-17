namespace leave;

using { cuid, managed } from '@sap/cds/common';

// Fixed leave type catalogue — seeded via CSV, never changed at runtime
entity LeaveTypes {
    key name : String(100);  // 'Annual Leave' | 'Sick Leave' | 'Casual Leave'
}

entity Employees : cuid, managed {
    userId     : String(100);
    name       : String(200);
    role       : String(50);  // EMPLOYEE | MANAGER
    leaveRequests : Composition of many LeaveRequests on leaveRequests.employee = $self;
    leaveBalances : Composition of many LeaveBalance   on leaveBalances.employee  = $self;
}

/**
 * Per-employee, per-type leave balance.
 * total  = annual entitlement
 * used   = days approved so far (pending NOT counted until approved)
 * remaining = total - used  (virtual, computed in service layer)
 */
entity LeaveBalance : cuid, managed {
    employee   : Association to Employees;
    leaveType  : String(100);  // Annual Leave | Sick Leave | Casual Leave
    total      : Integer default 0;
    used       : Integer default 0;
}

/**
 * Leave request submitted by an employee.
 * duration is stored (days inclusive) for easy display.
 */
entity LeaveRequests : cuid, managed {
    employee    : Association to Employees;
    startDate   : Date;
    endDate     : Date;
    duration    : Integer;          // computed & stored on create
    leaveType   : String(100);      // Annual Leave | Sick Leave | Casual Leave
    reason      : String(500);
    status      : String(20) default 'PENDING'; // PENDING | APPROVED | REJECTED
    approvedBy  : String(100);
    comments    : String(500);
}