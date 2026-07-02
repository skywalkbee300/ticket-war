package com.ticketwar.backend.bookingops.controller;

import com.ticketwar.backend.bookingops.dto.BookingOpsContentListResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeListResponseDto;
import com.ticketwar.backend.bookingops.service.BookingOpsGovernanceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notices")
public class BookingOpsNoticeController {

  private final BookingOpsGovernanceService bookingOpsGovernanceService;

  public BookingOpsNoticeController(BookingOpsGovernanceService bookingOpsGovernanceService) {
    this.bookingOpsGovernanceService = bookingOpsGovernanceService;
  }

  @GetMapping
  public ResponseEntity<BookingOpsNoticeListResponseDto> getActiveNotices(
      @RequestParam(defaultValue = "HOME") String screen) {
    return ResponseEntity.ok(bookingOpsGovernanceService.getActiveNotices(screen));
  }

  @GetMapping("/contents")
  public ResponseEntity<BookingOpsContentListResponseDto> getActiveContents(
      @RequestParam(defaultValue = "SEAT") String screen) {
    return ResponseEntity.ok(bookingOpsGovernanceService.getActiveContents(screen));
  }
}
