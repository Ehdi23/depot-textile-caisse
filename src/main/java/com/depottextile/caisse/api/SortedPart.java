package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.UUID;

public record SortedPart(UUID productId, String productName, String size, String colour, BigDecimal purchasePrice,
        BigDecimal salePrice, int quantity) {
}
