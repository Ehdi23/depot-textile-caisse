package com.depottextile.caisse.api;

import java.util.UUID;

public record NewReception(UUID requestId, UUID storeId, String label) {
}
