package com.example.mobile_shop_repair.model;

import java.time.LocalTime;

/** One bookable time slot and whether it is still free. */
public record SlotInfo(LocalTime time, boolean available) {
}
