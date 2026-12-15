package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductEdit(String name, String description, UUID categoryId, UUID brandId, BigDecimal purchasePrice,
        BigDecimal salePrice, int alertThreshold, boolean active) {
}
