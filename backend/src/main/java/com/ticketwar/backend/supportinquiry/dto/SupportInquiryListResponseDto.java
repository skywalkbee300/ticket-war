package com.ticketwar.backend.supportinquiry.dto;

import java.util.List;

public record SupportInquiryListResponseDto(List<SupportInquiryItemResponseDto> inquiries) {}
