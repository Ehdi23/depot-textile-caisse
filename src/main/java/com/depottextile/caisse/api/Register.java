package com.depottextile.caisse.api;

import java.util.UUID;

public record Register(UUID id, String code, String name, String storeName, boolean active) {
}
