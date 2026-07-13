package com.ticketwar.backend.membership.service;

import java.util.List;

public interface SeasonPassTicketProjectionPort {

  List<SeasonPassTicketProjection> findByOwnerUserId(Long userId);
}
