package com.ticketwar.backend.game.service;

import com.ticketwar.backend.game.entity.Seat;
import java.util.List;
import java.util.Map;

public interface SeasonSeatProtectionPort {
  Map<Long, Long> syncAndFindOwners(List<Seat> seats);
}
