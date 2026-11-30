package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.util.List;

public record Invoice(Long jobId, String customerName, String phone, String device, String issue,
		String status, BigDecimal laborCharge, List<InvoiceLine> parts, BigDecimal partsTotal,
		BigDecimal total, BigDecimal paid, BigDecimal balance, List<Payment> payments) {
}
