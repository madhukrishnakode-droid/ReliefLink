package com.relieflink.dto;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PeriodActivityDTO {

	private LocalDate periodStart;
	private LocalDate periodEnd;
	private String label;
	private long count;
}
