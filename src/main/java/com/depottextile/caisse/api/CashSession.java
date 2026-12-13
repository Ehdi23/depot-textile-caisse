package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CashSession(
        UUID id,
        UUID registerId,
        String status,
        BigDecimal openingFloat,
        BigDecimal expectedCash,
        BigDecimal countedCash,
        BigDecimal difference,
        Instant openedAt) {

    public boolean isClosed() {
        return "CLOSED".equals(status);
    }
}
