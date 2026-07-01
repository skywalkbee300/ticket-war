package com.ticketwar.backend.game.repository;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {
  List<Seat> findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(Long gameId);

  Optional<Seat> findByGameIdAndSectionAndRowLabelAndSeatNumber(
      Long gameId, String section, String rowLabel, Integer seatNumber);

  List<Seat> findAllByGameIdAndGrade(Long gameId, SeatGrade grade);

  long countByGameId(Long gameId);

  boolean existsByGameId(Long gameId);

  @Query(
      """
            select s
            from Seat s
            join fetch s.game g
            where g.id in :gameIds
            """)
  List<Seat> findAllByGameIds(@Param("gameIds") Collection<Long> gameIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from Seat s join fetch s.game where s.id = :seatId")
  Optional<Seat> findByIdForUpdate(@Param("seatId") Long seatId);
}
