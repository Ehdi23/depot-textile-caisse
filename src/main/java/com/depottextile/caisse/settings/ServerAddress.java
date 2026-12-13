package com.depottextile.caisse.settings;

import java.net.URI;

public final class ServerAddress {

    public static final String PROPERTY = "depot.server";
    public static final String DEFAULT = "http://localhost:8080";

    private ServerAddress() {
    }

    public static URI from(String configured) {
        String address = configured == null || configured.isBlank() ? DEFAULT : configured.trim();
        return URI.create(address.endsWith("/") ? address.substring(0, address.length() - 1) : address);
    }
}
