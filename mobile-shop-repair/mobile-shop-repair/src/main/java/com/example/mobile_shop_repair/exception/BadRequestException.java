package com.example.mobile_shop_repair.exception;

/** Thrown when a request fails validation (HTTP 400). */
public class BadRequestException extends RuntimeException {

	public BadRequestException(String message) {
		super(message);
	}
}
