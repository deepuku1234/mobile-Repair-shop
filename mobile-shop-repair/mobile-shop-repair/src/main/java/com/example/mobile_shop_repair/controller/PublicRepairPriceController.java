package com.example.mobile_shop_repair.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.RepairPriceItem;
import com.example.mobile_shop_repair.repository.RepairPriceRepository;

/** Public (no login) repair price list, used by the booking page dropdowns. */
@RestController
@RequestMapping("/api/public/repair-prices")
public class PublicRepairPriceController {

	private final RepairPriceRepository prices;

	public PublicRepairPriceController(RepairPriceRepository prices) {
		this.prices = prices;
	}

	/**
	 * Every active brand and model; the page groups them by brand. A model with no prices is still listed:
	 * the booking page then lets the customer describe the problem and the shop quotes after checking it.
	 */
	@GetMapping("/models")
	public List<PhoneModel> models() {
		return prices.activeModels();
	}

	/** Repair issues and prices for one model. */
	@GetMapping("/models/{modelId}")
	public List<RepairPriceItem> forModel(@PathVariable long modelId) {
		return prices.pricesForModel(modelId);
	}
}
