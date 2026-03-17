using ManagerService as service from '../../srv/leave-service';

////////////////////////////////////////////////////////////////////////////////
// LINE ITEM (TABLE VIEW)
////////////////////////////////////////////////////////////////////////////////

annotate service.LeaveRequests with @(
    UI.LineItem : [

        {
            $Type : 'UI.DataField',
            Label : 'Employee',
            Value : employeeName,
        },
        {
            $Type : 'UI.DataField',
            Label : 'User ID',
            Value : employeeUserId,
        },
        {
            $Type : 'UI.DataField',
            Label : 'Leave Type',
            Value : leaveType,
        },
        {
            $Type : 'UI.DataField',
            Label : 'Start Date',
            Value : startDate,
        },
        {
            $Type : 'UI.DataField',
            Label : 'End Date',
            Value : endDate,
        },
        {
            $Type : 'UI.DataField',
            Label : 'Duration (Days)',
            Value : duration,
        },
        {
            $Type : 'UI.DataField',
            Label : 'Status',
            Value : status,
        },

        // 🔥 ACTION BUTTONS
        {
            $Type : 'UI.DataFieldForAction',
            Action : 'ManagerService.LeaveRequests_approveRequest',
            Label : 'Approve',
        },
        {
            $Type : 'UI.DataFieldForAction',
            Action : 'ManagerService.LeaveRequests_rejectRequest',
            Label : 'Reject',
        }
    ],

////////////////////////////////////////////////////////////////////////////////
// HEADER
////////////////////////////////////////////////////////////////////////////////

    UI.HeaderInfo: {
        TypeName: 'Leave Request',
        TypeNamePlural: 'Leave Requests',
        Title: { Value: employeeName },
        Description: { Value: leaveType }
    }
);

////////////////////////////////////////////////////////////////////////////////
// OBJECT PAGE (DETAIL VIEW)
////////////////////////////////////////////////////////////////////////////////

annotate service.LeaveRequests with @(
    UI.FieldGroup #General : {
        $Type : 'UI.FieldGroupType',
        Data : [

            { $Type : 'UI.DataField', Label : 'Employee', Value : employeeName },
            { $Type : 'UI.DataField', Label : 'User ID', Value : employeeUserId },

            { $Type : 'UI.DataField', Label : 'Leave Type', Value : leaveType },
            { $Type : 'UI.DataField', Label : 'Start Date', Value : startDate },
            { $Type : 'UI.DataField', Label : 'End Date', Value : endDate },
            { $Type : 'UI.DataField', Label : 'Duration (Days)', Value : duration },

            { $Type : 'UI.DataField', Label : 'Reason', Value : reason },
            { $Type : 'UI.DataField', Label : 'Status', Value : status },

            { $Type : 'UI.DataField', Label : 'Approved By', Value : approvedBy },
            { $Type : 'UI.DataField', Label : 'Comments', Value : comments }
        ],
    },

    UI.Facets : [
        {
            $Type : 'UI.ReferenceFacet',
            ID : 'GeneralInfo',
            Label : 'General Information',
            Target : '@UI.FieldGroup#General',
        }
    ]
);

////////////////////////////////////////////////////////////////////////////////
// STATUS COLOR (UX IMPROVEMENT)
////////////////////////////////////////////////////////////////////////////////

annotate service.LeaveRequests with {
    status @UI.Criticality : #Neutral
};

////////////////////////////////////////////////////////////////////////////////
// VALUE HELP FOR EMPLOYEE (DROPDOWN)
////////////////////////////////////////////////////////////////////////////////

annotate service.LeaveRequests with {
    employee @Common.ValueList : {
        $Type : 'Common.ValueListType',
        CollectionPath : 'Employees',
        Parameters : [
            {
                $Type : 'Common.ValueListParameterInOut',
                LocalDataProperty : employee_ID,
                ValueListProperty : 'ID',
            },
            {
                $Type : 'Common.ValueListParameterDisplayOnly',
                ValueListProperty : 'userId',
            },
            {
                $Type : 'Common.ValueListParameterDisplayOnly',
                ValueListProperty : 'name',
            },
            {
                $Type : 'Common.ValueListParameterDisplayOnly',
                ValueListProperty : 'role',
            }
        ]
    }
};