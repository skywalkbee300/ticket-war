package com.ticketwar.backend.pricing.repository;

import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingAccessGrantRepository extends JpaRepository<BookingAccessGrant, Long> {
  List<BookingAccessGrant> findByUserIdAndActiveTrue(Long userId);

  List<BookingAccessGrant> findAllByOrderByIdDesc();
}
