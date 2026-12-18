package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.HealthResponse;
import com.relieflink.services.HealthService;

@RestController
@RequestMapping("/api/health")
public class HealthController {

	@Autowired
	private HealthService healthService;

	@GetMapping
	public ResponseEntity<HealthResponse> checkHealth() {
		return ResponseEntity.ok(healthService.getHealthStatus());
	}
}
