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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.BulkPriceRequest;
import com.example.mobile_shop_repair.dto.BulkPriceRowsRequest;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.model.BulkPriceResult;
import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.PriceCell;
import com.example.mobile_shop_repair.model.RepairIssue;
import com.example.mobile_shop_repair.model.RepairPriceItem;
import com.example.mobile_shop_repair.service.RepairPriceService;

/** Staff (admin) endpoints to maintain the repair price list. */
@RestController
@RequestMapping("/api/repair-prices")
public class RepairPriceController {

	record PriceBody(BigDecimal price) {
	}

	/** One model. copyFromModelId is optional: without it the model starts with no prices. */
	record NewModelBody(String brand, String model, Long copyFromModelId) {
	}

	/** A brand and its models, e.g. {"brand":"Nothing","models":["Phone (2a)","Phone (3)"]}. */
	record NewBrandBody(String brand, List<String> models, Long copyFromModelId) {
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
		if (body == null) {
			throw new BadRequestException("Request body is required");
		}
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(service.addModel(body.brand(), body.model(), body.copyFromModelId()));
	}

	/** The repair issues the shop offers (the columns of the price list). */
	@GetMapping("/issues")
	public List<RepairIssue> issues() {
		return service.issues();
	}

	/** Every price set for one brand's models, to edit them side by side: GET /cells?brand=Samsung. */
	@GetMapping("/cells")
	public List<PriceCell> cells(@RequestParam String brand) {
		return service.pricesForBrand(brand);
	}

	/**
	 * Gives the same prices to a group of models in one request: one brand, a list of model ids, or all
	 * models. Example: {"brand":"Samsung","prices":[{"issue":"Display Replacement","price":3000}]}.
	 */
	@PutMapping("/bulk")
	public BulkPriceResult bulk(@RequestBody BulkPriceRequest body) {
		return service.bulkApply(body);
	}

	/**
	 * Sets many different prices in one request, one row per price (like a spreadsheet). Example:
	 * {"rows":[{"brand":"Samsung","model":"Galaxy A14","issue":"Display Replacement","price":3000}]}.
	 */
	@PutMapping("/bulk/rows")
	public BulkPriceResult bulkRows(@RequestBody BulkPriceRowsRequest body) {
		return service.bulkRows(body);
	}

	/** Adds a new brand with its models, or more models to an existing brand, in one request. */
	@PostMapping("/brands")
	public ResponseEntity<List<PhoneModel>> addBrand(@RequestBody NewBrandBody body) {
		if (body == null) {
			throw new BadRequestException("Request body is required");
		}
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(service.addModels(body.brand(), body.models(), body.copyFromModelId()));
	}
}
