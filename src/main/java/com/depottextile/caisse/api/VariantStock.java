package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VariantStock(UUID variantId, int total, List<StoreStock> stores) {

    public int in(UUID storeId) {
        return stores.stream().filter(store -> store.storeId().equals(storeId)).mapToInt(StoreStock::quantity).sum();
    }
}
