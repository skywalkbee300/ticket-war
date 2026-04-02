package com.ticketwar.backend.reservation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationExpireScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpireScheduler.class);

    private final ReservationService reservationService;

    public ReservationExpireScheduler(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @Scheduled(fixedDelayString = "${app.reservation.expire-scan-ms:1000}")
    public void expireHolds() {
        int expiredCount = reservationService.expireHolds();
        if (expiredCount > 0) {
            log.info("Expired {} hold reservations.", expiredCount);
        }
    }
}
