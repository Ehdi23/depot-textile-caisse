package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Reception(UUID id, UUID storeId, String label, String status, boolean invoiced, Instant createdAt,
        List<ReceptionLine> lines) {
}
