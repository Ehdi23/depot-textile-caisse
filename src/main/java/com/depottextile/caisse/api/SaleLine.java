package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SaleLine(
        UUID id,
        String productName,
        String size,
        String colour,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        boolean insufficientStock) {
}
