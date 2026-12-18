package com.relieflink.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TrendReportDTO {

	private String grouping;
	private String metric;
	private List<TrendPoint> series;
	private long totalCount;
	private ReportFilterDTO appliedFilters;
	private LocalDateTime generatedAt;

	@Getter
	@Setter
	@NoArgsConstructor
	@AllArgsConstructor
	public static class TrendPoint {
		private LocalDate periodStart;
		private LocalDate periodEnd;
		private String label;
		private long needsRegistered;
		private long needsVerified;
		private long offersPublished;
		private long allocationsCreated;
		private long deliveriesCompleted;
		private long deliveriesVerified;
	}
}
