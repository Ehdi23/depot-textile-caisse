package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Session(String accessToken, Instant expiresAt, Cashier user) {

    @Override
    public String toString() {
        return "Session[token hidden, user=" + user + "]";
    }
}
