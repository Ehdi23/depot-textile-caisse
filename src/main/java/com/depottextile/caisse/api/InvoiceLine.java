package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.UUID;

public record InvoiceLine(String label, UUID brandId, UUID categoryId, int quantity, BigDecimal purchasePrice) {
}
