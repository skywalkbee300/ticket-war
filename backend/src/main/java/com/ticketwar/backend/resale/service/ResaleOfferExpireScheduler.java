package com.ticketwar.backend.resale.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ResaleOfferExpireScheduler {

  private static final Logger log = LoggerFactory.getLogger(ResaleOfferExpireScheduler.class);

  private final ResaleService resaleService;

  public ResaleOfferExpireScheduler(ResaleService resaleService) {
    this.resaleService = resaleService;
  }

  @Scheduled(fixedDelayString = "${app.resale.offer-expire-scan-ms:60000}")
  public void expireOffers() {
    int expiredCount = resaleService.expireOffers();
    if (expiredCount > 0) {
      log.info("Expired resale offers: count={}", expiredCount);
    }
  }
}
