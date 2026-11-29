package com.example.mobile_shop_repair.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/** Simple in-memory sliding-window limiter, used to slow down abuse of the public booking page. */
@Component
public class RateLimiter {

	private static final int MAX_TRACKED_KEYS = 10_000;

	private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

	/** Returns true and records the attempt if the key is under the limit, false otherwise. */
	public boolean tryAcquire(String key, int maxHits, Duration window) {
		if (hits.size() > MAX_TRACKED_KEYS) {
			hits.clear();
		}
		Instant now = Instant.now();
		Deque<Instant> deque = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
		synchronized (deque) {
			while (!deque.isEmpty() && deque.peekFirst().isBefore(now.minus(window))) {
				deque.pollFirst();
			}
			if (deque.size() >= maxHits) {
				return false;
			}
			deque.addLast(now);
			return true;
		}
	}
}
