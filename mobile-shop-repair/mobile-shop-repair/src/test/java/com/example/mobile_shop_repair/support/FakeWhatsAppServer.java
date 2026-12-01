package com.example.mobile_shop_repair.support;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpServer;

/** A local stand-in for the AiSensy API. Replies come from a queue; when it is empty it answers 200 OK. */
public final class FakeWhatsAppServer {

	public static final String OK_BODY = "{\"success\":\"true\",\"submitted_message_id\":\"test-1\"}";

	private record Reply(int status, String body) {
	}

	private final HttpServer server;
	private final ConcurrentLinkedDeque<Reply> replies = new ConcurrentLinkedDeque<>();
	private final List<String> requests = new CopyOnWriteArrayList<>();

	public FakeWhatsAppServer() {
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
		server.createContext("/", exchange -> {
			requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			Reply reply = replies.pollFirst();
			if (reply == null) {
				reply = new Reply(200, OK_BODY);
			}
			byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(reply.status(), body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
	}

	public String baseUrl() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	/** The next request gets this answer (queue several to script a sequence). */
	public void enqueue(int status, String body) {
		replies.addLast(new Reply(status, body));
	}

	public List<String> requests() {
		return requests;
	}

	public void reset() {
		replies.clear();
		requests.clear();
	}
}
