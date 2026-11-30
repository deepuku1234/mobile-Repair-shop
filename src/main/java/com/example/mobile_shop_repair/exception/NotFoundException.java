package com.example.mobile_shop_repair.exception;

/** Thrown when a requested record does not exist (HTTP 404). */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String what, long id) {
		super(what + " " + id + " not found");
	}

	public NotFoundException(String message) {
		super(message);
	}
}
