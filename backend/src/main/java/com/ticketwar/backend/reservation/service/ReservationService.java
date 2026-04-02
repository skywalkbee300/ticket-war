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
        if (userId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        Seat seat = seatRepository.findByIdForUpdate(request.seatId())
                .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));

        if (!seat.getGame().getId().equals(request.gameId())) {
            throw new BusinessException(ReservationErrorCode.SEAT_GAME_MISMATCH);
        }

        OffsetDateTime now = OffsetDateTime.now();
        long activeHoldCount = reservationRepository.countByUserIdAndStatusAndHoldExpiresAtAfter(
                userId,
                ReservationStatus.HOLDING,
                now
        );

        if (activeHoldCount >= reservationProperties.getMaxHoldPerUser()) {
            throw new BusinessException(ReservationErrorCode.HOLD_LIMIT_EXCEEDED);
        }

        Optional<Reservation> activeSeatHold = reservationRepository.findFirstBySeatIdAndStatusAndHoldExpiresAtAfter(
                seat.getId(),
                ReservationStatus.HOLDING,
                now
        );

        if (activeSeatHold.isPresent()) {
            Reservation reservation = activeSeatHold.get();
            if (reservation.getUserId().equals(userId)) {
                return toResponse(reservation);
            }
            throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
        }

        if (seat.getStatus() == SeatStatus.BOOKED) {
            throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_BOOKED);
        }

        if (seat.getStatus() == SeatStatus.HELD) {
            seat.markAvailable();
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
                ReservationStatus.HOLDING,
                expiresAt
        );

        Reservation saved = reservationRepository.save(reservation);
        return toResponse(saved);
    }

    @Transactional
    public int expireHolds() {
        OffsetDateTime now = OffsetDateTime.now();
        List<Reservation> expiredReservations = reservationRepository.findExpiredReservations(ReservationStatus.HOLDING, now);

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
