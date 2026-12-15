package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public class HttpCatalogApi implements CatalogApi {

    private static final String ONE_PAGE = "?size=" + MOST;
    private static final int LAST_MOVES = 20;
    private static final String NAME = "name";
    private static final String PRODUCTS = "/api/products";

    private final Wire wire;

    public HttpCatalogApi(Wire wire) {
        this.wire = wire;
    }

    @Override
    public List<ProductSummary> products(Session session, ProductQuery query) {
        StringBuilder path = new StringBuilder(PRODUCTS).append(ONE_PAGE);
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
        return wire.read(wire.get(session, PRODUCTS + "/" + id), Product.class);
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

    @Override
    public Product createProduct(Session session, NewProduct product) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", product.requestId());
        body.put("reference", product.reference());
        body.put(NAME, product.name());
        body.put("description", product.description());
        body.put("categoryId", product.categoryId());
        body.put("brandId", product.brandId());
        body.put("purchasePrice", product.purchasePrice());
        body.put("salePrice", product.salePrice());
        body.put("alertThreshold", product.alertThreshold());
        body.values().removeIf(Objects::isNull);
        body.put("variants", product.variants().stream().map(HttpCatalogApi::bodyOf).collect(Collectors.toList()));
        return wire.read(wire.post(session, PRODUCTS, body), Product.class);
    }

    private static Map<String, Object> bodyOf(NewVariant variant) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("size", variant.size());
        body.put("colour", variant.colour());
        body.put("barcode", variant.barcode());
        body.values().removeIf(Objects::isNull);
        return body;
    }

    @Override
    public Product updateProduct(Session session, UUID id, ProductEdit edit) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(NAME, edit.name());
        body.put("description", edit.description());
        body.put("categoryId", edit.categoryId());
        body.put("brandId", edit.brandId());
        body.put("purchasePrice", edit.purchasePrice());
        body.put("salePrice", edit.salePrice());
        body.put("alertThreshold", edit.alertThreshold());
        body.put("active", edit.active());
        return wire.read(wire.put(session, PRODUCTS + "/" + id, body), Product.class);
    }

    @Override
    public Variant addVariant(Session session, UUID productId, NewVariant variant) {
        return wire.read(wire.post(session, PRODUCTS + "/" + productId + "/variants", bodyOf(variant)), Variant.class);
    }

    @Override
    public Variant updateVariant(Session session, UUID productId, Variant variant) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("size", variant.size());
        body.put("colour", variant.colour());
        body.put("barcode", variant.barcode());
        body.put("active", variant.active());
        String path = PRODUCTS + "/" + productId + "/variants/" + variant.id();
        return wire.read(wire.put(session, path, body), Variant.class);
    }

    @Override
    public List<ShelfLabel> labels(Session session, UUID productId) {
        return List.of(wire.read(wire.get(session, PRODUCTS + "/" + productId + "/labels"), ShelfLabel[].class));
    }

    @Override
    public void splitStock(Session session, StockSplit split) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", split.requestId());
        body.put("storeId", split.storeId());
        body.put("variantId", split.variantId());
        body.put("parts", split.parts());
        wire.post(session, "/api/stock/splits", body);
    }

    @Override
    public void correctStock(Session session, StockCorrection correction) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("variantId", correction.variantId());
        body.put("storeId", correction.storeId());
        body.put("countedQuantity", correction.countedQuantity());
        body.put("reason", correction.reason());
        wire.post(session, "/api/stock/corrections", body);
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
