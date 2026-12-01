package com.example.mobile_shop_repair.model;

import java.time.LocalTime;

/** One bookable time slot. Any number of customers may book it; it is unavailable only once its time has passed. */
public record SlotInfo(LocalTime time, boolean available) {
}
