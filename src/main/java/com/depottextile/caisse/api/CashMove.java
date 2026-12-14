package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CashMove(UUID requestId, boolean takenOut, BigDecimal amount, String reason) {
}
