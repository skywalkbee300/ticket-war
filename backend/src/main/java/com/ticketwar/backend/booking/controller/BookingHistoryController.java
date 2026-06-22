package com.ticketwar.backend.booking.controller;

import com.ticketwar.backend.booking.dto.BookingHistoryListResponseDto;
import com.ticketwar.backend.booking.service.BookingHistoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingHistoryController {

  private final BookingHistoryService bookingHistoryService;

  public BookingHistoryController(BookingHistoryService bookingHistoryService) {
    this.bookingHistoryService = bookingHistoryService;
  }

  @GetMapping
  public ResponseEntity<BookingHistoryListResponseDto> getMyBookingHistory(
      @AuthenticationPrincipal Long userId, @RequestParam(required = false) String status) {
    return ResponseEntity.ok(bookingHistoryService.getMyBookingHistory(userId, status));
  }
}
