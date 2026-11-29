package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;

public record PaymentRequest(BigDecimal amount, String method) {
}
