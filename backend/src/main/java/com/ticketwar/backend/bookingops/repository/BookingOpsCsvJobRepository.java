package com.ticketwar.backend.bookingops.repository;

import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJob;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingOpsCsvJobRepository extends JpaRepository<BookingOpsCsvJob, Long> {

  List<BookingOpsCsvJob> findAllByOrderByCreatedAtDescIdDesc();
}
