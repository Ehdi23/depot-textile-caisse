package com.depottextile.caisse.api;

import java.util.UUID;

public record Scan(UUID requestId, String code) {
}
