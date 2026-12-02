package com.example.mobile_shop_repair.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the React app (built from the hello-world folder) for every page route, so reloading or
 * opening a link such as /shop or /staff/jobs directly still works. React Router takes over in the
 * browser. Data never comes from here: it all comes from /api/**.
 */
@Controller
public class SpaController {

	@GetMapping({ "/login", "/book", "/cancel", "/shop", "/staff", "/staff/{tab}", "/invoice/{id}" })
	public String app() {
		return "forward:/index.html";
	}
}
