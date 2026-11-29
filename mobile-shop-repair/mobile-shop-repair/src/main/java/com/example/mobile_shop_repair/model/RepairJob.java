package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RepairJob(
		Long id,
		Long customerId,
		String customerName,
		String phone,
		String deviceBrand,
		String deviceModel,
		String imei,
		String issue,
		String status,
		String assignedTo,
		BigDecimal estimatedCost,
		BigDecimal laborCharge,
		LocalDateTime createdAt) {

	public RepairJob withCustomerId(Long cid) {
		return new RepairJob(id, cid, customerName, phone, deviceBrand, deviceModel, imei, issue,
				status, assignedTo, estimatedCost, laborCharge, createdAt);
	}
}
