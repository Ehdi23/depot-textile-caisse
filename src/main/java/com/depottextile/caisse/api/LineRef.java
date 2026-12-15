package com.depottextile.caisse.api;

import java.util.UUID;

public record LineRef(UUID receptionId, UUID lineId) {
}
