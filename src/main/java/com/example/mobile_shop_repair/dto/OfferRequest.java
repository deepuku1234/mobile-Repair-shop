package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;

/** Staff offer (or rejection note) on a sell request. */
public record OfferRequest(BigDecimal offerPrice, String note) {
}
