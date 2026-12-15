package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

public interface CatalogApi {

    int MOST = 200;

    List<ProductSummary> products(Session session, ProductQuery query);

    List<Named> categories(Session session);

    List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds);

    Product product(Session session, UUID id);

    VariantStock stockOfVariant(Session session, UUID variantId);

    List<StockMove> movements(Session session, UUID variantId, UUID storeId);
}
