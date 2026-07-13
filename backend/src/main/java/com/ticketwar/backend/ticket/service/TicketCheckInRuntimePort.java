package com.ticketwar.backend.ticket.service;

import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;

public interface TicketCheckInRuntimePort {

  TicketVerifyResponseDto verifyAndCheckIn(Long adminId, String qrToken, String gate);
}
