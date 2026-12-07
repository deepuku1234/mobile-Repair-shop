package com.example.mobile_shop_repair.model;

/**
 * What a bulk price update did.
 *
 * @param models    how many phone models were covered
 * @param requested how many prices were asked for (models x repair issues)
 * @param saved     prices that were added or changed
 * @param unchanged prices left as they were: already that price, or already set when only missing ones were wanted
 */
public record BulkPriceResult(int models, int requested, int saved, int unchanged) {
}
