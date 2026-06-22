package com.ticketwar.backend.booking.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.dto.BookingHistoryItemResponseDto;
import com.ticketwar.backend.booking.dto.BookingHistoryListResponseDto;
import com.ticketwar.backend.booking.service.BookingHistoryService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class BookingHistoryControllerTest {

  @Mock private BookingHistoryService bookingHistoryService;

  private BookingHistoryController controller;

  @BeforeEach
  void setUp() {
    controller = new BookingHistoryController(bookingHistoryService);
  }

  @Test
  void getMyBookingHistory_shouldDelegateToService() {
    Long userId = 10L;
    BookingHistoryListResponseDto serviceResponse =
        new BookingHistoryListResponseDto(
            List.of(
                new BookingHistoryItemResponseDto(
                    1001L,
                    "CONFIRMED",
                    1L,
                    "잠실야구장",
                    "두산",
                    "LG",
                    OffsetDateTime.parse("2026-05-10T18:30:00+09:00"),
                    101L,
                    "R",
                    "A",
                    12,
                    "R",
                    120000,
                    "CONFIRMED",
                    null,
                    null,
                    "pay_1",
                    "SUCCESS",
                    120000,
                    OffsetDateTime.parse("2026-05-10T18:10:00+09:00"),
                    OffsetDateTime.parse("2026-05-10T18:12:00+09:00"),
                    "tk_1",
                    "ISSUED",
                    OffsetDateTime.parse("2026-05-10T18:12:10+09:00"),
                    null,
                    true,
                    OffsetDateTime.parse("2026-05-10T18:00:00+09:00"),
                    "취소/환불 가능 시간이 남아 있습니다.",
                    List.of())));
    when(bookingHistoryService.getMyBookingHistory(userId, "CONFIRMED"))
        .thenReturn(serviceResponse);

    ResponseEntity<BookingHistoryListResponseDto> response =
        controller.getMyBookingHistory(userId, "CONFIRMED");

    assertEquals(200, response.getStatusCode().value());
    assertEquals(1, response.getBody().bookings().size());
    verify(bookingHistoryService).getMyBookingHistory(userId, "CONFIRMED");
  }
}
