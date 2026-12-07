package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.RepairPriceItem;
import com.example.mobile_shop_repair.repository.RepairPriceRepository;
import com.example.mobile_shop_repair.util.Validation;

/** Staff management of the repair price list. */
@Service
public class RepairPriceService {

	/** Limit for one "add brand" request, so a pasted list cannot flood the price list by mistake. */
	static final int MAX_MODELS_PER_REQUEST = 50;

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

	/** Adds one model. See {@link #addModels}. */
	@Transactional
	public PhoneModel addModel(String brand, String model, Long copyFromModelId) {
		return addModels(brand, model == null ? null : List.of(model), copyFromModelId).get(0);
	}

	/**
	 * Adds a brand's models in one go (a new brand, or more models for an existing one), all or nothing.
	 * With copyFromModelId each new model starts with that model's prices; without it the models start
	 * with no prices: customers can still pick them and describe the problem, and the shop quotes.
	 * A brand typed in a different case ("samsung") is filed under the existing spelling ("Samsung").
	 */
	@Transactional
	public List<PhoneModel> addModels(String brand, List<String> models, Long copyFromModelId) {
		if (copyFromModelId != null) {
			requireModel(copyFromModelId);
		}
		String typed = Validation.required(brand, "brand", 50);
		String b = prices.existingBrandSpelling(typed).orElse(typed);
		List<String> names = cleanModelNames(models);
		for (String m : names) {
			if (prices.modelNameExists(b, m)) {
				throw new ConflictException(b + " " + m + " is already in the list");
			}
		}
		List<PhoneModel> created = new ArrayList<>();
		try {
			for (String m : names) {
				long id = prices.insertModel(b, m);
				if (copyFromModelId != null) {
					prices.copyPrices(copyFromModelId, id);
				}
				created.add(new PhoneModel(id, b, m));
			}
		}
		catch (DuplicateKeyException e) {
			// Someone else added the same model at the same moment.
			throw new ConflictException("One of these models was just added by someone else. Refresh and try again.");
		}
		return created;
	}

	/** Trimmed, blank lines dropped, duplicates (ignoring case) removed; 1 to MAX_MODELS_PER_REQUEST names. */
	private static List<String> cleanModelNames(List<String> models) {
		Map<String, String> unique = new LinkedHashMap<>();
		if (models != null) {
			for (String raw : models) {
				if (raw == null || raw.isBlank()) {
					continue;
				}
				String m = Validation.required(raw, "model", 100);
				unique.putIfAbsent(m.toLowerCase(Locale.ROOT), m);
			}
		}
		if (unique.isEmpty()) {
			throw new BadRequestException("at least one model is required");
		}
		if (unique.size() > MAX_MODELS_PER_REQUEST) {
			throw new BadRequestException("add at most " + MAX_MODELS_PER_REQUEST + " models at a time");
		}
		return List.copyOf(unique.values());
	}

	private void requireModel(long id) {
		if (!prices.modelExists(id)) {
			throw new NotFoundException("Phone model", id);
		}
	}
}
