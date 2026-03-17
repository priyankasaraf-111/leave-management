sap.ui.define([
    "sap/fe/test/JourneyRunner",
	"app/manager/managerui/test/integration/pages/LeaveRequestsList",
	"app/manager/managerui/test/integration/pages/LeaveRequestsObjectPage"
], function (JourneyRunner, LeaveRequestsList, LeaveRequestsObjectPage) {
    'use strict';

    var runner = new JourneyRunner({
        launchUrl: sap.ui.require.toUrl('app/manager/managerui') + '/test/flpSandbox.html#appmanagermanagerui-tile',
        pages: {
			onTheLeaveRequestsList: LeaveRequestsList,
			onTheLeaveRequestsObjectPage: LeaveRequestsObjectPage
        },
        async: true
    });

    return runner;
});

