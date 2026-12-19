package com.relieflink.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "relieflink.tracking")
public class TrackingProperties {

	private boolean enabled = true;

	@Min(1)
	@Max(300)
	private int updateIntervalSeconds = 5;

	@Min(5)
	@Max(600)
	private int stationaryHeartbeatSeconds = 15;

	@DecimalMin("0.0")
	@DecimalMax("5000.0")
	private double minimumMovementMeters = 10.0;

	@Min(5)
	@Max(600)
	private int delayedThresholdSeconds = 15;

	@Min(15)
	@Max(3600)
	private int signalLostThresholdSeconds = 60;

	@Min(1)
	@Max(3650)
	private int historyRetentionDays = 30;

	@DecimalMin("5.0")
	@DecimalMax("10000.0")
	private double maxAccuracyMeters = 250.0;

	@DecimalMin("5.0")
	@DecimalMax("200.0")
	private double maxPlausibleSpeedMps = 45.0;

	@Min(10)
	@Max(1000)
	private int rateLimitPerMinute = 60;

	@Min(50)
	@Max(5000)
	private int maxHistoryPoints = 1000;
}
