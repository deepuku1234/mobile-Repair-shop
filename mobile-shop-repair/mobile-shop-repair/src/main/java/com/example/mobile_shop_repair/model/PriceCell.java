package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;

/** The price of one repair issue for one phone model. */
public record PriceCell(Long modelId, Long issueId, BigDecimal price) {
}
