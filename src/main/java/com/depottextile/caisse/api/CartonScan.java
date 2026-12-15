package com.depottextile.caisse.api;

import java.util.UUID;

public record CartonScan(UUID requestId, String code, UUID brandId, UUID categoryId, int piecesPerCarton) {
}
