package com.depottextile.caisse.api;

public enum NameKind {

    CATEGORY("/api/categories"),
    BRAND("/api/brands");

    private final String path;

    NameKind(String path) {
        this.path = path;
    }

    String path() {
        return path;
    }
}
