package com.ticketwar.backend.ticket.service;

import java.util.List;

public interface TicketHistoryProjectionPort {

  List<TicketHistoryProjection> findByReservationIds(List<Long> reservationIds);
}
