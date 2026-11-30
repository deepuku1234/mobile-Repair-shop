package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.RepairPriceItem;
import com.example.mobile_shop_repair.repository.RepairPriceRepository;
import com.example.mobile_shop_repair.util.Validation;

/** Staff management of the repair price list. */
@Service
public class RepairPriceService {

	private final RepairPriceRepository prices;

	public RepairPriceService(RepairPriceRepository prices) {
		this.prices = prices;
	}

	public List<PhoneModel> models() {
		return prices.activeModels();
	}

	public List<RepairPriceItem> forModel(long modelId) {
		requireModel(modelId);
		return prices.allIssuesForModel(modelId);
	}

	public List<RepairPriceItem> setPrice(long modelId, long issueId, BigDecimal price) {
		requireModel(modelId);
		if (!prices.issueExists(issueId)) {
			throw new NotFoundException("Repair issue", issueId);
		}
		prices.upsertPrice(modelId, issueId, Validation.positiveMoney(price, "price"));
		return prices.allIssuesForModel(modelId);
	}

	/** Adds a model and copies all prices from an existing model, so it is never listed without prices. */
	@Transactional
	public PhoneModel addModel(String brand, String model, Long copyFromModelId) {
		if (copyFromModelId == null) {
			throw new BadRequestException("copyFromModelId is required");
		}
		requireModel(copyFromModelId);
		String b = Validation.required(brand, "brand", 50);
		String m = Validation.required(model, "model", 100);
		long id = prices.insertModel(b, m);
		prices.copyPrices(copyFromModelId, id);
		return new PhoneModel(id, b, m);
	}

	private void requireModel(long id) {
		if (!prices.modelExists(id)) {
			throw new NotFoundException("Phone model", id);
		}
	}
}
