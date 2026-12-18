package com.relieflink.services;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.relieflink.dto.HealthResponse;

@Service
public class HealthServiceImpl implements HealthService {

	@Value("${spring.application.name:ReliefLink}")
	private String applicationName;

	@Override
	public HealthResponse getHealthStatus() {
		return new HealthResponse("UP", applicationName, LocalDateTime.now());
	}
}
