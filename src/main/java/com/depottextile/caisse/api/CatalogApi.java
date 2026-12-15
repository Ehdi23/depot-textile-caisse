package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

public interface CatalogApi {

    int MOST = 200;

    List<ProductSummary> products(Session session, ProductQuery query);

    List<Named> categories(Session session);

    List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds);
}
