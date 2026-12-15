package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Product(UUID id, String reference, String name, String description, Named category, Named brand,
        BigDecimal purchasePrice, BigDecimal salePrice, int alertThreshold, boolean active, List<Variant> variants) {
}
