package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Sale(
        UUID id, String number, String status, List<SaleLine> lines, BigDecimal total, BigDecimal changeGiven) {

    public Sale {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
