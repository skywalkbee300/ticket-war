package com.ticketwar.backend.game.repository;

import com.ticketwar.backend.game.entity.StadiumSeatTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StadiumSeatTemplateRepository extends JpaRepository<StadiumSeatTemplate, Long> {

  @EntityGraph(attributePaths = "rules")
  List<StadiumSeatTemplate> findAllByOrderByStadiumNameAscNameAsc();

  Optional<StadiumSeatTemplate> findByNameIgnoreCase(String name);

  boolean existsByNameIgnoreCase(String name);
}
