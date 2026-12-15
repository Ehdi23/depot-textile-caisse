package com.depottextile.caisse.api;

import java.util.UUID;

public record StockCorrection(UUID variantId, UUID storeId, int countedQuantity, String reason) {
}
