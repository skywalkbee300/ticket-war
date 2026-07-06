package com.ticketwar.reportingservice.reporting.projection;

public record ReportingDashboardFailureSnapshot(
    long notificationFailureCount, long pendingInquiryCount) {}
