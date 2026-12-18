package com.relieflink.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AcknowledgementCodeResponse {

	private Long dispatchId;
	private String acknowledgementCode;
	private LocalDateTime issuedAt;
	private LocalDateTime expiresAt;
	private int generationCount;
	private int maxGenerationsPerTask;
}
