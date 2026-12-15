package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Locale;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Cashier(UUID id, String username, String displayName, String role) {

    public String initials() {
        String name = displayName == null ? "" : displayName.trim();
        if (name.isEmpty()) {
            return "?";
        }
        String[] words = name.split("\\s+");
        String letters = words.length > 1
                ? words[0].substring(0, 1) + words[1].substring(0, 1)
                : name.substring(0, Math.min(2, name.length()));
        return letters.toUpperCase(Locale.ROOT);
    }

    public boolean canManage() {
        return "MANAGER".equals(role) || "ADMIN".equals(role);
    }
}
