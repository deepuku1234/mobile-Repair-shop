package com.example.mobile_shop_repair.exception;

/** Thrown when something the request depends on is not available, such as WhatsApp (HTTP 503). */
public class ServiceUnavailableException extends RuntimeException {

	public ServiceUnavailableException(String message) {
		super(message);
	}
}
