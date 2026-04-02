package com.ticketwar.backend.game.repository;

import com.ticketwar.backend.game.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(Long gameId);
}
