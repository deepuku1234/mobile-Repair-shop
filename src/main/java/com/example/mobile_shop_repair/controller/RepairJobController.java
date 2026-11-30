package com.example.mobile_shop_repair.controller;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.StatusUpdateRequest;
import com.example.mobile_shop_repair.model.RepairJob;
import com.example.mobile_shop_repair.service.RepairJobService;

@RestController
@RequestMapping("/api/repairs")
public class RepairJobController {

	private final RepairJobService service;

	public RepairJobController(RepairJobService service) {
		this.service = service;
	}

	@GetMapping
	public List<RepairJob> list(@RequestParam(required = false) String status,
			@RequestParam(required = false) String q,
			@RequestParam(required = false) Long customerId) {
		return service.list(status, q, customerId);
	}

	@GetMapping("/stats")
	public Map<String, Long> stats() {
		return service.statusCounts();
	}

	@GetMapping("/{id}")
	public RepairJob get(@PathVariable long id) {
		return service.get(id);
	}

	@PostMapping
	public ResponseEntity<RepairJob> create(@RequestBody RepairJob body) {
		RepairJob created = service.create(body);
		return ResponseEntity.created(URI.create("/api/repairs/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	public RepairJob update(@PathVariable long id, @RequestBody RepairJob body) {
		return service.update(id, body);
	}

	@PatchMapping("/{id}/status")
	public RepairJob updateStatus(@PathVariable long id, @RequestBody StatusUpdateRequest body) {
		return service.updateStatus(id, body.status());
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}
}
