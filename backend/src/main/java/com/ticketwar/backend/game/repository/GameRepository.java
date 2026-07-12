package com.ticketwar.backend.game.repository;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GameRepository extends JpaRepository<Game, Long> {
  List<Game> findAllByOrderByStartsAtAsc();

  List<Game> findAllByOrderByStartsAtAsc(Pageable pageable);

  boolean existsByStadiumNameIgnoreCase(String stadiumName);

  List<Game> findAllByStadiumNameIgnoreCase(String stadiumName);

  @Query(
      """
            select g
            from Game g
            where (:from is null or g.startsAt >= :from)
              and (:to is null or g.startsAt <= :to)
              and (:status is null or g.status = :status)
            order by g.startsAt desc, g.id desc
            """)
  List<Game> findOpsReportGames(
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      @Param("status") GameStatus status);
}
