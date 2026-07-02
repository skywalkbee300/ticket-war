package com.ticketwar.backend.reporting.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reporting.dto.AdminSettlementActionRequestDto;
import com.ticketwar.backend.reporting.entity.GameSettlement;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminSettlementServiceTest {

  @Mock private GameRepository gameRepository;
  @Mock private PaymentRepository paymentRepository;
  @Mock private GameSettlementRepository gameSettlementRepository;
  @Mock private AdminAuditLogService adminAuditLogService;

  private AdminSettlementService service;

  @BeforeEach
  void setUp() {
    service =
        new AdminSettlementService(
            gameRepository,
            paymentRepository,
            gameSettlementRepository,
            adminAuditLogService,
            Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void validateSettlement_shouldBlockWhenPendingPaymentExists() {
    Game game = game(1L);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(paymentRepository.findReconciliationPayments(1L, null, null))
        .thenReturn(
            List.of(
                payment(
                    1L,
                    reservation(
                        1L,
                        10L,
                        game,
                        seat(1L, game, SeatStatus.BOOKED),
                        ReservationStatus.CONFIRMED,
                        null),
                    "pay_1",
                    "idem_1",
                    100000,
                    PaymentStatus.READY)));
    when(gameSettlementRepository.findByGameId(1L)).thenReturn(Optional.empty());
    when(gameSettlementRepository.save(any(GameSettlement.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var response = service.validateSettlement(1L);

    assertThat(response.validationStatus()).isEqualTo("BLOCKED");
    assertThat(response.blockingIssueCount()).isEqualTo(1);
  }

  @Test
  void closeSettlement_shouldRecordAuditWhenValidationPasses() {
    Game game = game(1L);
    GameSettlement settlement =
        GameSettlement.open(game, java.time.OffsetDateTime.parse("2026-07-01T00:00:00Z"));
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(paymentRepository.findReconciliationPayments(1L, null, null)).thenReturn(List.of());
    when(gameSettlementRepository.findByGameId(1L))
        .thenReturn(Optional.of(settlement))
        .thenReturn(Optional.of(settlement));

    var response =
        service.closeSettlement(99L, 1L, new AdminSettlementActionRequestDto("정산 확인 완료"));

    assertThat(response.status()).isEqualTo("CLOSED");
    verify(adminAuditLogService)
        .record(99L, "PAYMENT_ADMIN", "SETTLEMENT_CLOSED", "GAME", "1", "정산 확인 완료");
  }

  @Test
  void closeSettlement_shouldThrowWhenValidationBlocked() {
    Game game = game(1L);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(paymentRepository.findReconciliationPayments(1L, null, null))
        .thenReturn(
            List.of(
                payment(
                    1L,
                    reservation(
                        1L,
                        10L,
                        game,
                        seat(1L, game, SeatStatus.BOOKED),
                        ReservationStatus.CONFIRMED,
                        null),
                    "pay_1",
                    "idem_1",
                    100000,
                    PaymentStatus.TIMEOUT)));
    when(gameSettlementRepository.findByGameId(1L)).thenReturn(Optional.empty());
    when(gameSettlementRepository.save(any(GameSettlement.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    assertThrows(
        BusinessException.class,
        () -> service.closeSettlement(99L, 1L, new AdminSettlementActionRequestDto("마감")));
  }

  @Test
  void validateSettlement_shouldWarnWhenSuccessPaymentMissingPgEvidence() {
    Game game = game(1L);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(paymentRepository.findReconciliationPayments(1L, null, null))
        .thenReturn(
            List.of(
                payment(
                    1L,
                    reservation(
                        1L,
                        10L,
                        game,
                        seat(1L, game, SeatStatus.BOOKED),
                        ReservationStatus.CONFIRMED,
                        null),
                    "pay_1",
                    "idem_1",
                    100000,
                    PaymentStatus.SUCCESS)));
    when(gameSettlementRepository.findByGameId(1L)).thenReturn(Optional.empty());
    when(gameSettlementRepository.save(any(GameSettlement.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var response = service.validateSettlement(1L);

    assertThat(response.validationStatus()).isEqualTo("WARNING");
    assertThat(response.warningIssueCount()).isEqualTo(2);
    assertThat(response.issues())
        .extracting(issue -> issue.code())
        .contains("PAYMENT_PROVIDER_TRANSACTION_MISSING", "PAYMENT_METHOD_UNKNOWN");
  }
}
