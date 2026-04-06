package com.ticketwar.backend.reservation.service;

import java.util.List;

public record ReservationBatchHoldLockHandle(String token, List<String> lockKeys) {}
