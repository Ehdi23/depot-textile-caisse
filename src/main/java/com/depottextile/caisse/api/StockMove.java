package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record StockMove(UUID id, String type, int quantity, int quantityAfter, Instant occurredAt, String reason) {
}
