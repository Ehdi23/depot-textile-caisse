package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

public record Sorting(UUID categoryId, Integer countedQuantity, List<SortedPart> parts) {
}
