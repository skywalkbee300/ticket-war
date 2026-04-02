package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.service.ReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final ReservationService reservationService;
    private final SeatEventPublisher seatEventPublisher;

    public PaymentService(
            PaymentRepository paymentRepository,
            ReservationService reservationService,
            SeatEventPublisher seatEventPublisher
    ) {
        this.paymentRepository = paymentRepository;
        this.reservationService = reservationService;
        this.seatEventPublisher = seatEventPublisher;
    }

    @Transactional
    public PaymentEntryResponseDto entry(Long userId, PaymentEntryRequestDto request) {
        if (userId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        Payment idempotentPayment = paymentRepository.findByIdempotencyKey(request.idempotencyKey()).orElse(null);
        if (idempotentPayment != null) {
            validateOwner(userId, idempotentPayment);
            return toEntryResponse(idempotentPayment);
        }

        Reservation reservation = reservationService.holdForPayment(userId, request.gameId(), request.seatId());
        String paymentRequestId = "pay_" + UUID.randomUUID().toString().replace("-", "");

        Payment payment = new Payment(
                reservation,
                paymentRequestId,
                request.idempotencyKey(),
                request.amount()
        );

        Payment saved = paymentRepository.save(payment);
        log.info("Payment entry created: userId={}, paymentRequestId={}, reservationId={}, seatId={}",
                userId, saved.getPaymentRequestId(), reservation.getId(), reservation.getSeat().getId());

        return toEntryResponse(saved);
    }

    @Transactional
    public PaymentResultResponseDto success(Long userId, String paymentRequestId) {
        Payment payment = paymentRepository.findByPaymentRequestIdForUpdate(paymentRequestId)
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        validateOwner(userId, payment);

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return toResultResponse(payment);
        }

        if (payment.getStatus() != PaymentStatus.READY) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
        }

        Reservation reservation = payment.getReservation();
        Seat seat = reservation.getSeat();

        if (reservation.isExpired(OffsetDateTime.now())) {
            if (seat.getStatus() == SeatStatus.HELD) {
                seat.markAvailable();
            }
            reservation.expire();
            payment.markCancelled("Hold expired before payment success");
            seatEventPublisher.publish(new SeatStatusEvent(
                    SeatEventType.SEAT_HOLD_EXPIRED,
                    reservation.getGame().getId(),
                    seat.getId(),
                    seat.getStatus().name(),
                    reservation.getStatus().name(),
                    payment.getStatus().name(),
                    reservation.getUserId(),
                    reservation.getHoldExpiresAt(),
                    OffsetDateTime.now()
            ));
            throw new BusinessException(PaymentErrorCode.PAYMENT_HOLD_EXPIRED);
        }

        if (seat.getStatus() != SeatStatus.HELD) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_INVALID_STATE);
        }

        payment.markSuccess();
        reservation.confirm();
        seat.markBooked();

        log.info("Reservation confirmed: paymentRequestId={}, reservationId={}, seatId={}",
                paymentRequestId, reservation.getId(), seat.getId());
        seatEventPublisher.publish(new SeatStatusEvent(
                SeatEventType.RESERVATION_CONFIRMED,
                reservation.getGame().getId(),
                seat.getId(),
                seat.getStatus().name(),
                reservation.getStatus().name(),
                payment.getStatus().name(),
                reservation.getUserId(),
                reservation.getHoldExpiresAt(),
                OffsetDateTime.now()
        ));

        return toResultResponse(payment);
    }

    @Transactional
    public PaymentResultResponseDto fail(Long userId, String paymentRequestId, String reason) {
        Payment payment = paymentRepository.findByPaymentRequestIdForUpdate(paymentRequestId)
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        validateOwner(userId, payment);

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
        }

        if (payment.getStatus() == PaymentStatus.FAILED || payment.getStatus() == PaymentStatus.CANCELLED) {
            return toResultResponse(payment);
        }

        Reservation reservation = payment.getReservation();
        Seat seat = reservation.getSeat();

        payment.markFailed(reason == null || reason.isBlank() ? "Payment failed" : reason);
        reservation.fail(payment.getFailReason());
        if (seat.getStatus() == SeatStatus.HELD) {
            seat.markAvailable();
        }

        log.info("Reservation released by payment failure: paymentRequestId={}, reservationId={}, seatId={}, reason={}",
                paymentRequestId, reservation.getId(), seat.getId(), payment.getFailReason());
        seatEventPublisher.publish(new SeatStatusEvent(
                SeatEventType.PAYMENT_FAILED,
                reservation.getGame().getId(),
                seat.getId(),
                seat.getStatus().name(),
                reservation.getStatus().name(),
                payment.getStatus().name(),
                reservation.getUserId(),
                reservation.getHoldExpiresAt(),
                OffsetDateTime.now()
        ));
        seatEventPublisher.publish(new SeatStatusEvent(
                SeatEventType.SEAT_RELEASED,
                reservation.getGame().getId(),
                seat.getId(),
                seat.getStatus().name(),
                reservation.getStatus().name(),
                payment.getStatus().name(),
                reservation.getUserId(),
                reservation.getHoldExpiresAt(),
                OffsetDateTime.now()
        ));

        return toResultResponse(payment);
    }

    private void validateOwner(Long userId, Payment payment) {
        if (userId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }
        if (!payment.getReservation().getUserId().equals(userId)) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_OWNED);
        }
    }

    private PaymentEntryResponseDto toEntryResponse(Payment payment) {
        Reservation reservation = payment.getReservation();
        return new PaymentEntryResponseDto(
                payment.getPaymentRequestId(),
                reservation.getId(),
                reservation.getSeat().getId(),
                payment.getStatus().name(),
                reservation.getStatus().name(),
                reservation.getSeat().getStatus().name(),
                reservation.getHoldExpiresAt()
        );
    }

    private PaymentResultResponseDto toResultResponse(Payment payment) {
        Reservation reservation = payment.getReservation();
        return new PaymentResultResponseDto(
                payment.getPaymentRequestId(),
                payment.getStatus().name(),
                reservation.getStatus().name(),
                reservation.getSeat().getStatus().name(),
                payment.getRespondedAt()
        );
    }
}
