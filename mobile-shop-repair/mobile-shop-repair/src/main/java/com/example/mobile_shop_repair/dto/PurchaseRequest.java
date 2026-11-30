package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;

/** Staff bought the phone: the selling price to list it at, plus optional details. */
public record PurchaseRequest(BigDecimal listingPrice, String color, Integer batteryHealth) {
}
