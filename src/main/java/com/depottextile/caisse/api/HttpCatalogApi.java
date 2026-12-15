package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class HttpCatalogApi implements CatalogApi {

    private static final String ONE_PAGE = "?size=" + MOST;

    private final Wire wire;

    public HttpCatalogApi(Wire wire) {
        this.wire = wire;
    }

    @Override
    public List<ProductSummary> products(Session session, ProductQuery query) {
        StringBuilder path = new StringBuilder("/api/products").append(ONE_PAGE);
        if (!query.text().isEmpty()) {
            path.append("&q=").append(Wire.asPathSegment(query.text()));
        }
        if (query.categoryId() != null) {
            path.append("&categoryId=").append(query.categoryId());
        }
        if (!query.withInactive()) {
            path.append("&active=true");
        }
        return wire.read(wire.get(session, path.toString()), Products.class).content();
    }

    @Override
    public List<Named> categories(Session session) {
        return wire.read(wire.get(session, "/api/categories" + ONE_PAGE), Names.class).content();
    }

    @Override
    public List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds) {
        String ids = productIds.stream().map(UUID::toString).collect(Collectors.joining(","));
        String path = "/api/stock/stores/" + storeId + "/products?productIds=" + ids;
        return List.of(wire.read(wire.get(session, path), ProductStock[].class));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Products(List<ProductSummary> content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Names(List<Named> content) {
    }
}
