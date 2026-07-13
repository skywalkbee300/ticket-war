package com.ticketwar.backend.integration.reporting;

public interface SettlementPaymentProjectionPort {

  void syncGamePayments(Long gameId);
}
