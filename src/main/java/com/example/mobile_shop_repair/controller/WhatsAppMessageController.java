package com.example.mobile_shop_repair.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.model.WhatsAppMessage;
import com.example.mobile_shop_repair.repository.WhatsAppMessageRepository;

/** Admin view of the WhatsApp messages the app has sent (or failed to send). */
@RestController
@RequestMapping("/api/whatsapp-messages")
public class WhatsAppMessageController {

	private final WhatsAppMessageRepository messages;

	public WhatsAppMessageController(WhatsAppMessageRepository messages) {
		this.messages = messages;
	}

	@GetMapping
	public List<WhatsAppMessage> recent(@RequestParam(defaultValue = "100") int limit) {
		return messages.findRecent(Math.max(1, Math.min(limit, 500)));
	}
}
