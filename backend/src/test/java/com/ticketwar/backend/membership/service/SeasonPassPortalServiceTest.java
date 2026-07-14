package com.ticketwar.backend.membership.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SeasonPassPortalServiceTest {

  @Mock private SeasonPassTicketProjectionPort ticketProjectionPort;

  @InjectMocks private SeasonPassPortalService service;

  @Test
  void getMySeasonPassPortal_shouldReturnSeasonTicketSummary() {
    SeasonPassTicketProjection ticket =
        new SeasonPassTicketProjection(
            "tk_1",
            1L,
            "홈팀",
            "원정팀",
            "가상 야구장",
            OffsetDateTime.parse("2026-07-20T18:30:00+09:00"),
            "SCHEDULED",
            1L,
            "1루 스카이존",
            "A",
            1,
            "ISSUED",
            true);
    when(ticketProjectionPort.findByOwnerUserId(10L)).thenReturn(List.of(ticket));

    var response = service.getMySeasonPassPortal(10L);

    assertThat(response.totalTicketCount()).isEqualTo(1);
    assertThat(response.unusedTicketCount()).isEqualTo(1);
    assertThat(response.tickets().getFirst().transferable()).isTrue();
  }

  @Test
  void getMySeasonPassPortal_shouldThrowWhenUserMissing() {
    assertThrows(BusinessException.class, () -> service.getMySeasonPassPortal(null));
  }
}
