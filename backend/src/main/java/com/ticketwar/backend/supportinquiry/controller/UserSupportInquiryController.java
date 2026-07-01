package com.ticketwar.backend.supportinquiry.controller;

import com.ticketwar.backend.supportinquiry.dto.SupportInquiryCreateRequestDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryItemResponseDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryListResponseDto;
import com.ticketwar.backend.supportinquiry.service.SupportInquiryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support/inquiries")
public class UserSupportInquiryController {

  private final SupportInquiryService supportInquiryService;

  public UserSupportInquiryController(SupportInquiryService supportInquiryService) {
    this.supportInquiryService = supportInquiryService;
  }

  @GetMapping
  public ResponseEntity<SupportInquiryListResponseDto> getMyInquiries(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(supportInquiryService.getMyInquiries(userId));
  }

  @GetMapping("/{inquiryId}")
  public ResponseEntity<SupportInquiryItemResponseDto> getMyInquiry(
      @AuthenticationPrincipal Long userId, @PathVariable Long inquiryId) {
    return ResponseEntity.ok(supportInquiryService.getMyInquiry(userId, inquiryId));
  }

  @PostMapping
  public ResponseEntity<SupportInquiryItemResponseDto> create(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody SupportInquiryCreateRequestDto request) {
    return ResponseEntity.ok(supportInquiryService.create(userId, request));
  }
}
