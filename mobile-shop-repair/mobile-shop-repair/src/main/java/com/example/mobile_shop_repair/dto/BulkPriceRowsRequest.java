package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Set many different prices in one go, one row per price (like a spreadsheet). A row names its phone
 * model by modelId or by brand and model, and its repair issue by issueId or by name. All rows are
 * checked first: if any row is wrong, nothing is saved. With onlyMissing=true, prices a model already
 * has are left alone.
 */
public record BulkPriceRowsRequest(List<Row> rows, Boolean onlyMissing) {

	public record Row(Long modelId, String brand, String model, Long issueId, String issue, BigDecimal price) {
	}
}
