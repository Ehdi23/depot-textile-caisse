package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

/** A test overrides the calls its screen makes: any other call is a mistake and fails loudly. */
public class UnusedCatalogApi implements CatalogApi {

    @Override
    public List<ProductSummary> products(Session session, ProductQuery query) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Named> names(Session session, NameKind kind) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Named addName(Session session, NameKind kind, String name) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Named rename(Session session, NameKind kind, Named renamed) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void removeName(Session session, NameKind kind, UUID id) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Product product(Session session, UUID id) {
        throw new UnsupportedOperationException();
    }

    @Override
    public VariantStock stockOfVariant(Session session, UUID variantId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<StockMove> movements(Session session, UUID variantId, UUID storeId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Product createProduct(Session session, NewProduct product) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void correctStock(Session session, StockCorrection correction) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Product updateProduct(Session session, UUID id, ProductEdit edit) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Variant addVariant(Session session, UUID productId, NewVariant variant) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Variant updateVariant(Session session, UUID productId, Variant variant) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<ShelfLabel> labels(Session session, UUID productId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void splitStock(Session session, StockSplit split) {
        throw new UnsupportedOperationException();
    }
}
