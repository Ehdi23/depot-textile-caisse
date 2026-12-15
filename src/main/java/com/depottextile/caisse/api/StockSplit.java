package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

public record StockSplit(UUID requestId, UUID storeId, UUID variantId, List<SplitPart> parts) {
}
