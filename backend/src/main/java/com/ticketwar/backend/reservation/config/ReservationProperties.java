package com.ticketwar.backend.reservation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.reservation")
public class ReservationProperties {

    private long holdSeconds = 180;
    private int maxHoldPerUser = 2;

    public long getHoldSeconds() {
        return holdSeconds;
    }

    public void setHoldSeconds(long holdSeconds) {
        this.holdSeconds = holdSeconds;
    }

    public int getMaxHoldPerUser() {
        return maxHoldPerUser;
    }

    public void setMaxHoldPerUser(int maxHoldPerUser) {
        this.maxHoldPerUser = maxHoldPerUser;
    }
}
