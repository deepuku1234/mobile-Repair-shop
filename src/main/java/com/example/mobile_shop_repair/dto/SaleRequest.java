package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;

/** Staff records that a listed phone was sold. */
public record SaleRequest(BigDecimal soldPrice, String buyerName, String buyerPhone) {
}
