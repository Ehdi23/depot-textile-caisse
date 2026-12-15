package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReceptionLine(UUID id, Named brand, Named category, String invoiceLabel, Integer expectedQuantity,
        BigDecimal purchasePrice, Cartons cartons, List<String> cartonCodes, Integer countedQuantity,
        Quantities quantities, List<ReceptionPart> parts) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Quantities(int announced, int real, int gap, int sorted) {
    }

    public boolean isSorted() {
        return quantities.sorted() == quantities.real();
    }
}
