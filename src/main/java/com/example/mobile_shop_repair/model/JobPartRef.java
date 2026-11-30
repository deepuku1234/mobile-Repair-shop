package com.example.mobile_shop_repair.model;

/** Reference to the stock a job line consumed, used when returning parts to inventory. */
public record JobPartRef(Long partId, int quantity) {
}
