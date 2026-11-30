package com.example.mobile_shop_repair.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.CustomerUpdateRequest;
import com.example.mobile_shop_repair.model.Customer;
import com.example.mobile_shop_repair.service.CustomerService;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

	private final CustomerService service;

	public CustomerController(CustomerService service) {
		this.service = service;
	}

	@GetMapping
	public List<Customer> list(@RequestParam(required = false) String q) {
		return service.list(q);
	}

	@GetMapping("/{id}")
	public Customer get(@PathVariable long id) {
		return service.get(id);
	}

	@PutMapping("/{id}")
	public Customer update(@PathVariable long id, @RequestBody CustomerUpdateRequest body) {
		return service.update(id, body.name(), body.email());
	}
}
