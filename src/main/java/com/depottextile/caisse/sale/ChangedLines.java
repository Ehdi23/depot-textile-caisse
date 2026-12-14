package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.SaleLine;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class ChangedLines {

    private ChangedLines() {
    }

    public static Set<UUID> between(List<SaleLine> before, List<SaleLine> after) {
        Map<UUID, Integer> quantities = before.stream().collect(Collectors.toMap(SaleLine::id, SaleLine::quantity));
        return after.stream()
                .filter(line -> !Integer.valueOf(line.quantity()).equals(quantities.get(line.id())))
                .map(SaleLine::id)
                .collect(Collectors.toSet());
    }
}
