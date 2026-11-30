package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Payment(Long id, BigDecimal amount, String method, LocalDateTime paidAt) {
}
