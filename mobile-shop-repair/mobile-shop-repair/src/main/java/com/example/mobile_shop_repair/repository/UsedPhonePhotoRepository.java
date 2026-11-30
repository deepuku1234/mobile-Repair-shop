package com.example.mobile_shop_repair.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.PhotoData;

@Repository
public class UsedPhonePhotoRepository {

	private final JdbcClient jdbc;

	public UsedPhonePhotoRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Photo ids for one phone, in display order. */
	public List<Long> idsFor(long usedPhoneId) {
		return jdbc.sql("SELECT id FROM used_phone_photo WHERE used_phone_id = :p ORDER BY position, id")
				.param("p", usedPhoneId).query(Long.class).list();
	}

	/** Photo ids for many phones in one query, keyed by phone id (avoids one query per phone). */
	public Map<Long, List<Long>> idsFor(Collection<Long> usedPhoneIds) {
		Map<Long, List<Long>> out = new HashMap<>();
		if (usedPhoneIds.isEmpty()) {
			return out;
		}
		jdbc.sql("SELECT used_phone_id, id FROM used_phone_photo WHERE used_phone_id IN (:ids) ORDER BY position, id")
				.param("ids", usedPhoneIds)
				.query((rs, n) -> {
					out.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(2));
					return null;
				}).list();
		return out;
	}

	/**
	 * Adds a photo unless the phone already has {@code max}. Returns the new id, or empty when full.
	 * The limit is checked inside the INSERT so two simultaneous uploads cannot both slip past it.
	 */
	public Optional<Long> insert(long usedPhoneId, String contentType, byte[] data, int max) {
		KeyHolder keys = new GeneratedKeyHolder();
		int rows = jdbc.sql("""
				INSERT INTO used_phone_photo (used_phone_id, content_type, data, position)
				SELECT :p, :ct, :data, COALESCE(MAX(position), 0) + 1
				FROM used_phone_photo WHERE used_phone_id = :p
				HAVING COUNT(*) < :max
				""")
				.param("p", usedPhoneId).param("ct", contentType).param("data", data).param("max", max)
				.update(keys, "id");
		return rows == 0 ? Optional.empty() : Optional.of(keys.getKey().longValue());
	}

	public Optional<PhotoData> findData(long photoId) {
		return jdbc.sql("SELECT content_type, data FROM used_phone_photo WHERE id = :id")
				.param("id", photoId)
				.query((rs, n) -> new PhotoData(rs.getString(1), rs.getBytes(2))).optional();
	}

	/** Same as {@link #findData} but only when the phone is still for sale (used for public viewing). */
	public Optional<PhotoData> findPublicData(long photoId) {
		return jdbc.sql("""
				SELECT ph.content_type, ph.data FROM used_phone_photo ph
				JOIN used_phone p ON p.id = ph.used_phone_id
				WHERE ph.id = :id AND p.status = 'AVAILABLE'
				""").param("id", photoId)
				.query((rs, n) -> new PhotoData(rs.getString(1), rs.getBytes(2))).optional();
	}

	public int delete(long photoId) {
		return jdbc.sql("DELETE FROM used_phone_photo WHERE id = :id").param("id", photoId).update();
	}
}
