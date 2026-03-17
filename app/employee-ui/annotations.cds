using EmployeeService as service from '../../srv/leave-service';

// ── Field-level constraints & value help ──────────────────────────────────────
annotate service.LeaveRequests with {

    leaveType  @title : 'Leave Type'
               @mandatory
               @Common.ValueListWithFixedValues : true
               @Common.ValueList : {
                   $Type          : 'Common.ValueListType',
                   CollectionPath : 'LeaveTypeVH',
                   Parameters     : [{
                       $Type             : 'Common.ValueListParameterInOut',
                       LocalDataProperty : leaveType,
                       ValueListProperty : 'name',
                   }]
               };

    startDate  @title : 'Start Date'  @mandatory;
    endDate    @title : 'End Date'    @mandatory;
    reason     @title : 'Reason';

    // These fields are set by system/manager — employees must not edit them
    duration   @title : 'Duration (Days)'  @Core.Computed : true;
    status     @title : 'Status'           @Core.Computed : true;
    approvedBy @title : 'Approved By'      @Core.Computed : true;
    comments   @title : 'Comments'         @Core.Computed : true;
}

// ── Main UI annotations ───────────────────────────────────────────────────────
annotate service.LeaveRequests with @(

    UI.HeaderInfo : {
        TypeName       : 'Leave Request',
        TypeNamePlural : 'Leave Requests',
        Title          : { Value : leaveType },
        Description    : { Value : status }
    },

    // ── Object Page Tab 1 — fields the employee fills in ─────────────────────
    UI.FieldGroup #RequestDetails : {
        $Type : 'UI.FieldGroupType',
        Data  : [
            { $Type : 'UI.DataField', Label : 'Leave Type', Value : leaveType },
            { $Type : 'UI.DataField', Label : 'Start Date', Value : startDate },
            { $Type : 'UI.DataField', Label : 'End Date',   Value : endDate   },
            { $Type : 'UI.DataField', Label : 'Reason',     Value : reason    },
        ],
    },

    // ── Object Page Tab 2 — read-only, set by system/manager ─────────────────
    UI.FieldGroup #StatusDetails : {
        $Type : 'UI.FieldGroupType',
        Data  : [
            { $Type : 'UI.DataField', Label : 'Status',          Value : status     },
            { $Type : 'UI.DataField', Label : 'Duration (Days)', Value : duration   },
            { $Type : 'UI.DataField', Label : 'Approved By',     Value : approvedBy },
            { $Type : 'UI.DataField', Label : 'Comments',        Value : comments   },
        ],
    },

    UI.Facets : [
        {
            $Type  : 'UI.ReferenceFacet',
            ID     : 'RequestDetails',
            Label  : 'Request Details',
            Target : '@UI.FieldGroup#RequestDetails',
        },
        {
            $Type  : 'UI.ReferenceFacet',
            ID     : 'StatusDetails',
            Label  : 'Status Details',
            Target : '@UI.FieldGroup#StatusDetails',
        },
    ],

    UI.LineItem : [
        { $Type : 'UI.DataField', Label : 'Leave Type',      Value : leaveType },
        { $Type : 'UI.DataField', Label : 'Start Date',      Value : startDate },
        { $Type : 'UI.DataField', Label : 'End Date',        Value : endDate   },
        { $Type : 'UI.DataField', Label : 'Duration (Days)', Value : duration  },
        { $Type : 'UI.DataField', Label : 'Reason',          Value : reason    },
        { $Type : 'UI.DataField', Label : 'Status',          Value : status    },
    ],
);

// ── Value-help entity label ───────────────────────────────────────────────────
annotate service.LeaveTypeVH with {
    name @title : 'Leave Type';
}
