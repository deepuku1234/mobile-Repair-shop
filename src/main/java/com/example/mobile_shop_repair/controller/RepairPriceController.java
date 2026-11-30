package com.example.mobile_shop_repair.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.RepairPriceItem;
import com.example.mobile_shop_repair.service.RepairPriceService;

/** Staff (admin) endpoints to maintain the repair price list. */
@RestController
@RequestMapping("/api/repair-prices")
public class RepairPriceController {

	record PriceBody(BigDecimal price) {
	}

	record NewModelBody(String brand, String model, Long copyFromModelId) {
	}

	private final RepairPriceService service;

	public RepairPriceController(RepairPriceService service) {
		this.service = service;
	}

	@GetMapping("/models")
	public List<PhoneModel> models() {
		return service.models();
	}

	@GetMapping("/models/{modelId}")
	public List<RepairPriceItem> forModel(@PathVariable long modelId) {
		return service.forModel(modelId);
	}

	@PutMapping("/models/{modelId}/issues/{issueId}")
	public List<RepairPriceItem> setPrice(@PathVariable long modelId, @PathVariable long issueId,
			@RequestBody PriceBody body) {
		return service.setPrice(modelId, issueId, body == null ? null : body.price());
	}

	@PostMapping("/models")
	public ResponseEntity<PhoneModel> addModel(@RequestBody NewModelBody body) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(service.addModel(body.brand(), body.model(), body.copyFromModelId()));
	}
}
