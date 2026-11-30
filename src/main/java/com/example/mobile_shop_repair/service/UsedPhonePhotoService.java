package com.example.mobile_shop_repair.service;

import java.io.IOException;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.PhotoData;
import com.example.mobile_shop_repair.repository.UsedPhonePhotoRepository;
import com.example.mobile_shop_repair.repository.UsedPhoneRepository;

/** Photos of phones for sale. Files are checked by their real content, not the name or declared type. */
@Service
public class UsedPhonePhotoService {

	public static final int MAX_PHOTOS_PER_PHONE = 4;
	public static final long MAX_BYTES = 2L * 1024 * 1024;

	private final UsedPhonePhotoRepository photos;
	private final UsedPhoneRepository phones;

	public UsedPhonePhotoService(UsedPhonePhotoRepository photos, UsedPhoneRepository phones) {
		this.photos = photos;
		this.phones = phones;
	}

	public List<Long> list(long usedPhoneId) {
		requirePhone(usedPhoneId);
		return photos.idsFor(usedPhoneId);
	}

	public long add(long usedPhoneId, MultipartFile file) {
		requirePhone(usedPhoneId);
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("Choose a photo to upload");
		}
		if (file.getSize() > MAX_BYTES) {
			throw new BadRequestException("Photo is too large. The limit is 2 MB");
		}
		byte[] data;
		try {
			data = file.getBytes();
		}
		catch (IOException e) {
			throw new BadRequestException("The photo could not be read");
		}
		String type = detectType(data);
		if (type == null) {
			throw new BadRequestException("Only JPEG, PNG or WebP photos are allowed");
		}
		return photos.insert(usedPhoneId, type, data, MAX_PHOTOS_PER_PHONE)
				.orElseThrow(() -> new ConflictException(
						"A phone can have at most " + MAX_PHOTOS_PER_PHONE + " photos"));
	}

	public PhotoData staffPhoto(long photoId) {
		return photos.findData(photoId).orElseThrow(() -> new NotFoundException("Photo", photoId));
	}

	/** Public viewing: only photos of phones that are currently for sale. */
	public PhotoData publicPhoto(long photoId) {
		return photos.findPublicData(photoId).orElseThrow(() -> new NotFoundException("Photo", photoId));
	}

	public void delete(long photoId) {
		if (photos.delete(photoId) == 0) {
			throw new NotFoundException("Photo", photoId);
		}
	}

	private void requirePhone(long usedPhoneId) {
		if (phones.findById(usedPhoneId).isEmpty()) {
			throw new NotFoundException("Phone", usedPhoneId);
		}
	}

	/** Recognises JPEG, PNG and WebP from the first bytes. Returns null for anything else. */
	static String detectType(byte[] d) {
		if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
			return "image/jpeg";
		}
		if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
				&& d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) {
			return "image/png";
		}
		if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
				&& d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
			return "image/webp";
		}
		return null;
	}
}
