package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PagedReportResponseDTO<T> {

	private List<T> content;
	private int page;
	private int size;
	private long totalElements;
	private int totalPages;
	private boolean first;
	private boolean last;
	private Map<String, Object> summary;
	private List<StatusCountDTO> distributions;
	private List<UnitQuantitySummaryDTO> unitSummaries;
	private ReportFilterDTO appliedFilters;
	private LocalDateTime generatedAt;
}
