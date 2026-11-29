package com.example.mobile_shop_repair.model;

/** A user account as exposed through the API (never includes the password). */
public record AppUser(Long id, String username, String role) {
}
