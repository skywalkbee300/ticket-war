package com.ticketwar.backend.integration.reportingservice;

import java.util.List;

public record ExternalReportingSeatProjectionRequest(
    List<ExternalReportingSeatProjectionItem> seats) {}
