package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReceptionPart(UUID id, UUID productId, String productName, String size, String colour,
        BigDecimal purchasePrice, BigDecimal salePrice, int quantity) {
}
