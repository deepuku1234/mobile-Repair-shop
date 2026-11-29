package com.example.mobile_shop_repair.model;

/** Login data read from the database; used only for authentication. */
public record Credentials(String username, String password, String role) {
}
