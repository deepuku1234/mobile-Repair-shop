package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.dto.BulkPriceRequest;
import com.example.mobile_shop_repair.dto.BulkPriceRowsRequest;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.BulkPriceResult;
import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.PriceCell;
import com.example.mobile_shop_repair.model.RepairIssue;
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

	/* ---------- bulk updates ---------- */

	/** The most prices one bulk request may carry (about 2,500 models x 8 issues). */
	static final int MAX_BULK_PRICES = 20_000;
	private static final int MAX_MODEL_IDS = 2_000;
	/** How many row problems are listed in an error message. */
	private static final int MAX_PROBLEMS_SHOWN = 10;

	public List<RepairIssue> issues() {
		return prices.activeIssues();
	}

	public List<PriceCell> pricesForBrand(String brand) {
		return prices.pricesForBrand(Validation.required(brand, "brand", 50));
	}

	/**
	 * Gives the same prices to a group of models: one brand, a list of models, or all of them. All or
	 * nothing: if anything in the request is wrong, no price is saved.
	 */
	@Transactional
	public BulkPriceResult bulkApply(BulkPriceRequest r) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		List<PhoneModel> targets = targetModels(r);
		Map<Long, RepairIssue> issues = issuesById();
		Map<Long, BigDecimal> perIssue = new LinkedHashMap<>();
		if (r.prices() == null || r.prices().isEmpty()) {
			throw new BadRequestException("prices is required: list at least one repair issue and its price");
		}
		for (BulkPriceRequest.PriceInput p : r.prices()) {
			if (p == null) {
				throw new BadRequestException("prices contains an empty entry");
			}
			RepairIssue issue = resolveIssue(p.issueId(), p.issue(), issues);
			perIssue.put(issue.id(), Validation.positiveMoney(p.price(), "price for " + issue.name()));
		}
		long total = (long) targets.size() * perIssue.size();
		if (total > MAX_BULK_PRICES) {
			throw new BadRequestException("That would set " + total + " prices at once. The limit is "
					+ MAX_BULK_PRICES + ": choose a smaller group.");
		}
		List<PriceCell> cells = new ArrayList<>((int) total);
		for (PhoneModel m : targets) {
			perIssue.forEach((issueId, price) -> cells.add(new PriceCell(m.id(), issueId, price)));
		}
		return save(cells, targets.size(), r.onlyMissing());
	}

	/**
	 * Sets many different prices, one row each. Every row is checked before anything is saved: if any
	 * row is wrong, nothing is saved and the message lists the first problems with their row numbers.
	 */
	@Transactional
	public BulkPriceResult bulkRows(BulkPriceRowsRequest r) {
		if (r == null || r.rows() == null || r.rows().isEmpty()) {
			throw new BadRequestException("rows is required: list at least one price");
		}
		if (r.rows().size() > MAX_BULK_PRICES) {
			throw new BadRequestException("At most " + MAX_BULK_PRICES + " prices can be sent at once");
		}
		Map<Long, RepairIssue> issues = issuesById();
		Map<String, Long> modelsByName = new LinkedHashMap<>();
		Map<Long, PhoneModel> modelsById = new LinkedHashMap<>();
		for (PhoneModel m : prices.activeModels()) {
			modelsById.put(m.id(), m);
			modelsByName.put(nameKey(m.brand(), m.model()), m.id());
		}
		// Keyed by model and issue, so a price listed twice keeps the last one.
		Map<String, PriceCell> cells = new LinkedHashMap<>();
		List<String> problems = new ArrayList<>();
		int number = 0;
		for (BulkPriceRowsRequest.Row row : r.rows()) {
			number++;
			try {
				if (row == null) {
					throw new BadRequestException("the row is empty");
				}
				Long modelId = row.modelId();
				if (modelId == null) {
					String brand = Validation.required(row.brand(), "brand", 50);
					String model = Validation.required(row.model(), "model", 100);
					modelId = modelsByName.get(nameKey(brand, model));
					if (modelId == null) {
						throw new BadRequestException("no model called " + brand + " " + model);
					}
				}
				else if (!modelsById.containsKey(modelId)) {
					throw new BadRequestException("no model with id " + modelId);
				}
				RepairIssue issue = resolveIssue(row.issueId(), row.issue(), issues);
				BigDecimal price = Validation.positiveMoney(row.price(), "price");
				cells.put(modelId + ":" + issue.id(), new PriceCell(modelId, issue.id(), price));
			}
			catch (BadRequestException e) {
				problems.add("row " + number + ": " + e.getMessage());
			}
		}
		if (!problems.isEmpty()) {
			String shown = String.join("; ", problems.subList(0, Math.min(problems.size(), MAX_PROBLEMS_SHOWN)));
			throw new BadRequestException(problems.size() + " of " + r.rows().size()
					+ " rows have a problem, so nothing was saved. " + shown
					+ (problems.size() > MAX_PROBLEMS_SHOWN ? "; and more" : ""));
		}
		int models = (int) cells.values().stream().map(PriceCell::modelId).distinct().count();
		return save(new ArrayList<>(cells.values()), models, r.onlyMissing());
	}

	private BulkPriceResult save(List<PriceCell> cells, int models, Boolean onlyMissing) {
		boolean overwrite = !Boolean.TRUE.equals(onlyMissing);
		int saved = prices.upsertPrices(cells, overwrite);
		return new BulkPriceResult(models, cells.size(), saved, cells.size() - saved);
	}

	/** The models a bulk update covers: exactly one of brand, modelIds or all. */
	private List<PhoneModel> targetModels(BulkPriceRequest r) {
		boolean byBrand = r.brand() != null && !r.brand().isBlank();
		boolean byIds = r.modelIds() != null && !r.modelIds().isEmpty();
		boolean everyone = Boolean.TRUE.equals(r.all());
		if ((byBrand ? 1 : 0) + (byIds ? 1 : 0) + (everyone ? 1 : 0) != 1) {
			throw new BadRequestException("Choose who to update with exactly one of: brand, modelIds, or all=true");
		}
		List<PhoneModel> active = prices.activeModels();
		List<PhoneModel> targets;
		if (byBrand) {
			String brand = r.brand().trim();
			targets = active.stream().filter(m -> m.brand().equalsIgnoreCase(brand)).toList();
			if (targets.isEmpty()) {
				throw new BadRequestException("No models found for brand " + brand);
			}
		}
		else if (byIds) {
			if (r.modelIds().size() > MAX_MODEL_IDS) {
				throw new BadRequestException("At most " + MAX_MODEL_IDS + " models can be updated at once");
			}
			Set<Long> wanted = new LinkedHashSet<>(r.modelIds());
			targets = active.stream().filter(m -> wanted.contains(m.id())).toList();
			if (targets.size() != wanted.size()) {
				Set<Long> found = new HashSet<>();
				targets.forEach(m -> found.add(m.id()));
				List<Long> unknown = wanted.stream().filter(id -> !found.contains(id)).limit(MAX_PROBLEMS_SHOWN).toList();
				throw new BadRequestException("These model ids do not exist or are switched off: " + unknown);
			}
		}
		else {
			targets = active;
			if (targets.isEmpty()) {
				throw new BadRequestException("There are no models to update");
			}
		}
		return targets;
	}

	private Map<Long, RepairIssue> issuesById() {
		Map<Long, RepairIssue> issues = new LinkedHashMap<>();
		prices.activeIssues().forEach(i -> issues.put(i.id(), i));
		return issues;
	}

	/** A repair issue by id or, failing that, by name (ignoring case). */
	private static RepairIssue resolveIssue(Long id, String name, Map<Long, RepairIssue> issues) {
		if (id != null) {
			RepairIssue found = issues.get(id);
			if (found == null) {
				throw new BadRequestException("no repair issue with id " + id);
			}
			return found;
		}
		if (name == null || name.isBlank()) {
			throw new BadRequestException("each price needs a repair issue (issueId or issue)");
		}
		return issues.values().stream().filter(i -> i.name().equalsIgnoreCase(name.trim())).findFirst()
				.orElseThrow(() -> new BadRequestException("no repair issue called '" + name.trim() + "'. Use one of: "
						+ issues.values().stream().map(RepairIssue::name).toList()));
	}

	private static String nameKey(String brand, String model) {
		return brand.trim().toLowerCase(Locale.ROOT) + "|" + model.trim().toLowerCase(Locale.ROOT);
	}

	private void requireModel(long id) {
		if (!prices.modelExists(id)) {
			throw new NotFoundException("Phone model", id);
		}
	}
}
