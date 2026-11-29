package com.example.mobile_shop_repair.exception;

/** Thrown when the request conflicts with current state, e.g. a slot was just taken (HTTP 409). */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}
}
