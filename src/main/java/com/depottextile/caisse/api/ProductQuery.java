package com.depottextile.caisse.api;

import java.util.UUID;

public record ProductQuery(String text, UUID categoryId, boolean withInactive) {

    public ProductQuery {
        text = text == null ? "" : text.trim();
    }
}
