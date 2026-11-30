package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;

/** A part used on a repair job. */
public record InvoiceLine(Long id, String partName, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
}
