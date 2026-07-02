package com.ticketwar.backend.ticket.repository;

import com.ticketwar.backend.ticket.entity.TicketCheckInEvent;
import com.ticketwar.backend.ticket.entity.TicketCheckInResult;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketCheckInEventRepository extends JpaRepository<TicketCheckInEvent, Long> {

  List<TicketCheckInEvent> findByCheckedAtBetweenOrderByCheckedAtDescIdDesc(
      OffsetDateTime from, OffsetDateTime to);

  List<TicketCheckInEvent> findByResultOrderByCheckedAtDescIdDesc(
      TicketCheckInResult result, Pageable pageable);
}
