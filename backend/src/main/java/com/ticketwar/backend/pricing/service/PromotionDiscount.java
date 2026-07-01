package com.ticketwar.backend.pricing.service;

public record PromotionDiscount(String code, int discountAmount) {

  public static PromotionDiscount none() {
    return new PromotionDiscount(null, 0);
  }
}
