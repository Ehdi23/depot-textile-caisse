package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class HttpCatalogApi implements CatalogApi {

    private static final String ONE_PAGE = "?size=" + MOST;
    private static final int LAST_MOVES = 20;
    private static final String NAME = "name";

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
    public List<Named> names(Session session, NameKind kind) {
        return wire.read(wire.get(session, kind.path() + ONE_PAGE), Names.class).content();
    }

    @Override
    public Named addName(Session session, NameKind kind, String name) {
        return wire.read(wire.post(session, kind.path(), Map.of(NAME, name)), Named.class);
    }

    @Override
    public Named rename(Session session, NameKind kind, Named renamed) {
        String path = kind.path() + "/" + renamed.id();
        return wire.read(wire.put(session, path, Map.of(NAME, renamed.name())), Named.class);
    }

    @Override
    public void removeName(Session session, NameKind kind, UUID id) {
        wire.delete(session, kind.path() + "/" + id);
    }

    @Override
    public List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds) {
        String ids = productIds.stream().map(UUID::toString).collect(Collectors.joining(","));
        String path = "/api/stock/stores/" + storeId + "/products?productIds=" + ids;
        return List.of(wire.read(wire.get(session, path), ProductStock[].class));
    }

    @Override
    public Product product(Session session, UUID id) {
        return wire.read(wire.get(session, "/api/products/" + id), Product.class);
    }

    @Override
    public VariantStock stockOfVariant(Session session, UUID variantId) {
        return wire.read(wire.get(session, "/api/stock/variants/" + variantId), VariantStock.class);
    }

    @Override
    public List<StockMove> movements(Session session, UUID variantId, UUID storeId) {
        String path = "/api/stock/movements?size=" + LAST_MOVES + "&variantId=" + variantId + "&storeId=" + storeId;
        return wire.read(wire.get(session, path), Moves.class).content();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Moves(List<StockMove> content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Products(List<ProductSummary> content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Names(List<Named> content) {
    }
}
