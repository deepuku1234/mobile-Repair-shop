package com.example.mobile_shop_repair.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.model.Part;
import com.example.mobile_shop_repair.service.PartService;

@RestController
@RequestMapping("/api/parts")
public class PartController {

	private final PartService service;

	public PartController(PartService service) {
		this.service = service;
	}

	@GetMapping
	public List<Part> list() {
		return service.list();
	}

	@PostMapping
	public ResponseEntity<Part> create(@RequestBody Part body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
	}

	@PutMapping("/{id}")
	public Part update(@PathVariable long id, @RequestBody Part body) {
		return service.update(id, body);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}
}
