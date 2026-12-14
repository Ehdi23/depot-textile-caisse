package com.depottextile.caisse.scanner;

import java.util.LinkedHashMap;
import java.util.Map;

final class RecentRequests {

    private static final int REMEMBERED = 100;

    private final Map<String, Boolean> seen = new LinkedHashMap<>() {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > REMEMBERED;
        }
    };

    synchronized boolean isNew(String id) {
        return seen.put(id, Boolean.TRUE) == null;
    }
}
