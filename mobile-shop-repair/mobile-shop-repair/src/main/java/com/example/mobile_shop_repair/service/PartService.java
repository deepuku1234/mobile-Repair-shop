package com.example.mobile_shop_repair.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.Part;
import com.example.mobile_shop_repair.repository.PartRepository;
import com.example.mobile_shop_repair.util.Validation;

@Service
public class PartService {

	private final PartRepository parts;

	public PartService(PartRepository parts) {
		this.parts = parts;
	}

	public List<Part> list() {
		return parts.findAll();
	}

	public Part get(long id) {
		return parts.findById(id).orElseThrow(() -> new NotFoundException("Part", id));
	}

	public Part create(Part request) {
		return get(parts.insert(normalize(request)));
	}

	public Part update(long id, Part request) {
		if (parts.update(id, normalize(request)) == 0) {
			throw new NotFoundException("Part", id);
		}
		return get(id);
	}

	/** Fails with a data-integrity error (HTTP 409) if the part was used on a job. */
	public void delete(long id) {
		if (parts.delete(id) == 0) {
			throw new NotFoundException("Part", id);
		}
	}

	private Part normalize(Part b) {
		if (b == null) {
			throw new BadRequestException("Request body is required");
		}
		if (b.quantity() < 0 || b.minQuantity() < 0) {
			throw new BadRequestException("quantity and minQuantity cannot be negative");
		}
		if (b.unitPrice() == null) {
			throw new BadRequestException("unitPrice is required");
		}
		return new Part(null,
				Validation.required(b.name(), "name", 100),
				Validation.required(b.sku(), "sku", 50),
				b.quantity(), b.minQuantity(),
				Validation.money(b.unitPrice(), "unitPrice"));
	}
}
