package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Cartons(int count, int piecesPerCarton) {

    public int pieces() {
        return count * piecesPerCarton;
    }
}
