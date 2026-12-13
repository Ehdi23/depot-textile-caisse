package com.depottextile.caisse.api;

import java.math.BigDecimal;

public record Payment(BigDecimal cashReceived, BigDecimal cardAmount) {
}
