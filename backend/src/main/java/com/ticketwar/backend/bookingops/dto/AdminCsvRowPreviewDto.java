package com.ticketwar.backend.bookingops.dto;

import java.util.List;

public record AdminCsvRowPreviewDto(
    int rowNumber, List<String> values, boolean valid, String error) {}
