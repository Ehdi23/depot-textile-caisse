package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReceptionSummary(UUID id, String label, String status, Instant createdAt, int lineCount,
        int announcedQuantity) {
}
