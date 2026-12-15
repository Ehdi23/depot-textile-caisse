package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductSummary(UUID id, String reference, String name, String categoryName, String brandName,
        BigDecimal salePrice, boolean active, int alertThreshold, int variantCount) {
}
