package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

public interface CatalogApi {

    int MOST = 200;

    List<ProductSummary> products(Session session, ProductQuery query);

    List<Named> names(Session session, NameKind kind);

    Named addName(Session session, NameKind kind, String name);

    Named rename(Session session, NameKind kind, Named renamed);

    void removeName(Session session, NameKind kind, UUID id);

    List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds);

    Product product(Session session, UUID id);

    VariantStock stockOfVariant(Session session, UUID variantId);

    List<StockMove> movements(Session session, UUID variantId, UUID storeId);

    Product createProduct(Session session, NewProduct product);

    void correctStock(Session session, StockCorrection correction);

    Product updateProduct(Session session, UUID id, ProductEdit edit);

    Variant addVariant(Session session, UUID productId, NewVariant variant);

    Variant updateVariant(Session session, UUID productId, Variant variant);

    List<ShelfLabel> labels(Session session, UUID productId);

    void splitStock(Session session, StockSplit split);
}
