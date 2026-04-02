package com.ticketwar.backend.reservation.service;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ReservationService {

    private static final List<ReservationStatus> ACTIVE_HOLD_STATUSES = List.of(
            ReservationStatus.HOLDING,
            ReservationStatus.PAYMENT_PENDING
    );

    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationProperties reservationProperties;

    public ReservationService(
            SeatRepository seatRepository,
            ReservationRepository reservationRepository,
            ReservationProperties reservationProperties
    ) {
        this.seatRepository = seatRepository;
        this.reservationRepository = reservationRepository;
        this.reservationProperties = reservationProperties;
    }

    @Transactional
    public HoldSeatResponseDto hold(Long userId, HoldSeatRequestDto request) {
        Reservation reservation = holdInternal(userId, request.gameId(), request.seatId(), false);
        return toResponse(reservation);
    }

    @Transactional
    public Reservation holdForPayment(Long userId, Long gameId, Long seatId) {
        return holdInternal(userId, gameId, seatId, true);
    }

    @Transactional
    public int expireHolds() {
        OffsetDateTime now = OffsetDateTime.now();
        List<Reservation> expiredReservations = reservationRepository.findExpiredReservations(ACTIVE_HOLD_STATUSES, now);

        int expiredCount = 0;
        for (Reservation reservation : expiredReservations) {
            Seat seat = seatRepository.findByIdForUpdate(reservation.getSeat().getId())
                    .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));

            if (seat.getStatus() == SeatStatus.HELD) {
                seat.markAvailable();
            }
            reservation.expire();
            expiredCount++;
        }

        return expiredCount;
    }

    private Reservation holdInternal(Long userId, Long gameId, Long seatId, boolean paymentEntry) {
        if (userId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        Seat seat = seatRepository.findByIdForUpdate(seatId)
                .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));

        if (!seat.getGame().getId().equals(gameId)) {
            throw new BusinessException(ReservationErrorCode.SEAT_GAME_MISMATCH);
        }

        OffsetDateTime now = OffsetDateTime.now();
        Optional<Reservation> activeSeatHold = reservationRepository.findActiveSeatHolds(
                seat.getId(),
                ACTIVE_HOLD_STATUSES,
                now
        ).stream().findFirst();

        if (activeSeatHold.isPresent()) {
            Reservation reservation = activeSeatHold.get();
            if (!reservation.getUserId().equals(userId)) {
                throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
            }
            if (paymentEntry && reservation.getStatus() == ReservationStatus.HOLDING) {
                reservation.markPaymentPending();
            }
            return reservation;
        }

        long activeHoldCount = reservationRepository.countActiveHoldsByUserId(userId, ACTIVE_HOLD_STATUSES, now);
        if (activeHoldCount >= reservationProperties.getMaxHoldPerUser()) {
            throw new BusinessException(ReservationErrorCode.HOLD_LIMIT_EXCEEDED);
        }

        if (seat.getStatus() == SeatStatus.BOOKED) {
            throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_BOOKED);
        }

        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            throw new BusinessException(ReservationErrorCode.SEAT_NOT_HOLDABLE);
        }

        OffsetDateTime expiresAt = now.plusSeconds(reservationProperties.getHoldSeconds());
        seat.markHeld();

        Reservation reservation = new Reservation(
                userId,
                seat.getGame(),
                seat,
                paymentEntry ? ReservationStatus.PAYMENT_PENDING : ReservationStatus.HOLDING,
                expiresAt
        );

        return reservationRepository.save(reservation);
    }

    private HoldSeatResponseDto toResponse(Reservation reservation) {
        return new HoldSeatResponseDto(
                reservation.getId(),
                reservation.getGame().getId(),
                reservation.getSeat().getId(),
                reservation.getSeat().getStatus().name(),
                reservation.getHoldExpiresAt()
        );
    }
}
