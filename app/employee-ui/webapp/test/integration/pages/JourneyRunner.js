sap.ui.define([
    "sap/fe/test/JourneyRunner",
	"app/employee/employeeui/test/integration/pages/MyLeaveRequestsList",
	"app/employee/employeeui/test/integration/pages/MyLeaveRequestsObjectPage"
], function (JourneyRunner, MyLeaveRequestsList, MyLeaveRequestsObjectPage) {
    'use strict';

    var runner = new JourneyRunner({
        launchUrl: sap.ui.require.toUrl('app/employee/employeeui') + '/test/flpSandbox.html#appemployeeemployeeui-tile',
        pages: {
			onTheMyLeaveRequestsList: MyLeaveRequestsList,
			onTheMyLeaveRequestsObjectPage: MyLeaveRequestsObjectPage
        },
        async: true
    });

    return runner;
});

