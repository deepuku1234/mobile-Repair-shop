package com.example.mobile_shop_repair.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.OtpSendRequest;
import com.example.mobile_shop_repair.dto.OtpVerifyRequest;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.model.OtpSent;
import com.example.mobile_shop_repair.model.OtpVerified;
import com.example.mobile_shop_repair.service.OtpService;

import jakarta.servlet.http.HttpServletRequest;

/** Public (no login): WhatsApp verification codes for booking and cancelling appointments. */
@RestController
@RequestMapping("/api/public/otp")
public class PublicOtpController {

	private final OtpService otp;

	public PublicOtpController(OtpService otp) {
		this.otp = otp;
	}

	/** Sends a 6-digit code to the number on WhatsApp. */
	@PostMapping("/send")
	public OtpSent send(@RequestBody OtpSendRequest body, HttpServletRequest request) {
		if (body == null) {
			throw new BadRequestException("Request body is required");
		}
		return otp.send(body.phone(), body.purpose(), body.name(), request.getRemoteAddr());
	}

	/** Checks the code and returns a token to send with the booking or cancellation. */
	@PostMapping("/verify")
	public OtpVerified verify(@RequestBody OtpVerifyRequest body) {
		if (body == null) {
			throw new BadRequestException("Request body is required");
		}
		return otp.verify(body.phone(), body.purpose(), body.code());
	}
}
