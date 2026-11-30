package com.example.mobile_shop_repair.exception;

/** Thrown when a client exceeds the allowed request rate (HTTP 429). */
public class TooManyRequestsException extends RuntimeException {

	public TooManyRequestsException(String message) {
		super(message);
	}
}
