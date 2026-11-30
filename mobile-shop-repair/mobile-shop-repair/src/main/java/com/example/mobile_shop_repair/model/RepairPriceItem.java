package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;

/** One repair issue and what it costs for a given phone model. */
public record RepairPriceItem(Long issueId, String issue, BigDecimal price) {
}
