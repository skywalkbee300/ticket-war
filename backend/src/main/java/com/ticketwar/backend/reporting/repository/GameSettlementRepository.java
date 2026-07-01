package com.ticketwar.backend.reporting.repository;

import com.ticketwar.backend.reporting.entity.GameSettlement;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GameSettlementRepository extends JpaRepository<GameSettlement, Long> {

  Optional<GameSettlement> findByGameId(Long gameId);

  @Query(
      """
          select settlement
          from GameSettlement settlement
          join fetch settlement.game game
          where game.id in :gameIds
          """)
  List<GameSettlement> findAllByGameIds(@Param("gameIds") Collection<Long> gameIds);
}
