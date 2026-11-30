package com.example.mobile_shop_repair.model;

/** The bytes of one stored phone photo plus the type to serve it as. */
public record PhotoData(String contentType, byte[] data) {
}
