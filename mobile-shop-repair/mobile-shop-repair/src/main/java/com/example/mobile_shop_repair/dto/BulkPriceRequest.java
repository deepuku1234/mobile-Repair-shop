package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Give the same prices to a group of phone models in one go. Choose the group with exactly one of
 * brand ("Samsung"), modelIds, or all=true. Each entry in prices names the repair issue (issueId, or
 * its name) and the price. With onlyMissing=true, prices a model already has are left alone.
 */
public record BulkPriceRequest(String brand, List<Long> modelIds, Boolean all, List<PriceInput> prices,
		Boolean onlyMissing) {

	/** One repair issue (by id or by name) and its price. */
	public record PriceInput(Long issueId, String issue, BigDecimal price) {
	}
}
