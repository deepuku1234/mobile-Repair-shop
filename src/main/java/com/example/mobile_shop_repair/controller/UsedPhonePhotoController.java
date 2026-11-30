package com.example.mobile_shop_repair.controller;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.mobile_shop_repair.model.PhotoData;
import com.example.mobile_shop_repair.service.UsedPhonePhotoService;

/** Photos of second-hand phones: upload and delete for staff, viewing for staff and the public. */
@RestController
public class UsedPhonePhotoController {

	private final UsedPhonePhotoService service;

	public UsedPhonePhotoController(UsedPhonePhotoService service) {
		this.service = service;
	}

	/* ---------- staff (login required) ---------- */

	@GetMapping("/api/used-phones/{id}/photos")
	public List<Long> list(@PathVariable long id) {
		return service.list(id);
	}

	@PostMapping("/api/used-phones/{id}/photos")
	public ResponseEntity<Map<String, Long>> upload(@PathVariable long id, @RequestParam("file") MultipartFile file) {
		return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", service.add(id, file)));
	}

	@GetMapping("/api/used-phone-photos/{photoId}")
	public ResponseEntity<byte[]> staffView(@PathVariable long photoId) {
		return image(service.staffPhoto(photoId), CacheControl.noCache().cachePrivate());
	}

	@DeleteMapping("/api/used-phone-photos/{photoId}")
	public ResponseEntity<Void> delete(@PathVariable long photoId) {
		service.delete(photoId);
		return ResponseEntity.noContent().build();
	}

	/* ---------- public ---------- */

	@GetMapping("/api/public/photos/{photoId}")
	public ResponseEntity<byte[]> publicView(@PathVariable long photoId) {
		return image(service.publicPhoto(photoId), CacheControl.maxAge(Duration.ofHours(1)).cachePublic());
	}

	private ResponseEntity<byte[]> image(PhotoData photo, CacheControl cache) {
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(photo.contentType()))
				.cacheControl(cache)
				// Never let a browser guess a different type for the stored bytes.
				.header("X-Content-Type-Options", "nosniff")
				.body(photo.data());
	}
}
