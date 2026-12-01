package com.example.mobile_shop_repair.repository;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.WhatsAppMessage;

@Repository
public class WhatsAppMessageRepository {

	private final JdbcClient jdbc;

	public WhatsAppMessageRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void insert(WhatsAppMessage m) {
		jdbc.sql("""
				INSERT INTO whatsapp_message (provider, template, source, phone, status, attempts, http_status, response, error)
				VALUES (:provider, :template, :source, :phone, :status, :attempts, :httpStatus, :response, :error)
				""")
				.param("provider", m.provider()).param("template", m.template()).param("source", m.source())
				.param("phone", m.phone()).param("status", m.status()).param("attempts", m.attempts())
				.param("httpStatus", m.httpStatus()).param("response", m.response()).param("error", m.error())
				.update();
	}

	public List<WhatsAppMessage> findRecent(int limit) {
		return jdbc.sql("""
				SELECT id, provider, template, source, phone, status, attempts, http_status, response, error, created_at
				FROM whatsapp_message ORDER BY id DESC LIMIT :n
				""").param("n", limit).query(WhatsAppMessage.class).list();
	}
}
