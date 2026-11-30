package com.example.mobile_shop_repair.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.Customer;
import com.example.mobile_shop_repair.repository.CustomerRepository;
import com.example.mobile_shop_repair.util.Validation;

@Service
public class CustomerService {

	private final CustomerRepository customers;

	public CustomerService(CustomerRepository customers) {
		this.customers = customers;
	}

	public List<Customer> list(String search) {
		return customers.findAll(search);
	}

	public Customer get(long id) {
		return customers.findById(id).orElseThrow(() -> new NotFoundException("Customer", id));
	}

	public Customer update(long id, String name, String email) {
		String validName = Validation.required(name, "name", 100);
		String validEmail = Validation.optional(email, "email", 120);
		if (customers.update(id, validName, validEmail) == 0) {
			throw new NotFoundException("Customer", id);
		}
		return get(id);
	}

	/** Returns the id of the customer with this phone number, creating one if needed. */
	public long findOrCreate(String name, String phone) {
		return customers.findIdByPhone(phone).orElseGet(() -> customers.insert(name, phone));
	}
}
