package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;

public record Part(Long id, String name, String sku, int quantity, int minQuantity, BigDecimal unitPrice) {
}
