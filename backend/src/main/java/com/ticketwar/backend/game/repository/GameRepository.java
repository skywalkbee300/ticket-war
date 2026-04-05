package com.ticketwar.backend.game.repository;

import com.ticketwar.backend.game.entity.Game;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, Long> {
  List<Game> findAllByOrderByStartsAtAsc();

  boolean existsByStadiumNameIgnoreCase(String stadiumName);
}
