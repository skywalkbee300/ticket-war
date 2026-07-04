package com.ticketwar.backend.integration.reporting.projection;

public record ReportingDashboardFailureSnapshot(
    long notificationFailureCount, long pendingInquiryCount) {}
