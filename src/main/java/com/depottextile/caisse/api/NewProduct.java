package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record NewProduct(UUID requestId, String reference, String name, String description, UUID categoryId,
        UUID brandId, BigDecimal purchasePrice, BigDecimal salePrice, int alertThreshold, List<NewVariant> variants) {
}
