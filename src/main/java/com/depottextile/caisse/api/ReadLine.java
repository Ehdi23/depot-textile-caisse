package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReadLine(String label, Integer quantity, BigDecimal purchasePrice, boolean doubtful) {
}
