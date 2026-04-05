package com.ticketwar.backend.reservation.repository;

import com.ticketwar.backend.reservation.entity.StadiumReservationPolicy;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StadiumReservationPolicyRepository
    extends JpaRepository<StadiumReservationPolicy, Long> {

  Optional<StadiumReservationPolicy> findByStadiumNameIgnoreCase(String stadiumName);
}
