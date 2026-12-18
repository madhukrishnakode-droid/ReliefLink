package com.relieflink.controllers;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.PagedReportResponseDTO;
import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.dto.ResourceUtilizationDTO;
import com.relieflink.services.ReportExportService;
import com.relieflink.services.ReportService;

@RestController
@RequestMapping("/api/partner/reports")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerReportController {

	private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

	@Autowired
	private ReportService reportService;

	@Autowired
	private ReportExportService reportExportService;

	@GetMapping("/contributions")
	public ResponseEntity<PagedReportResponseDTO<ContributionDTO>> getOwnContributionsReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "confirmedAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getPartnerOwnContributionsReport(
				authentication.getName(),
				buildPartnerFilter(from, to, category, area, null, unit),
				page, size, sort
			)
		);
	}

	@GetMapping("/resources")
	public ResponseEntity<PagedReportResponseDTO<ResourceUtilizationDTO>> getOwnResourcesReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getPartnerOwnResourcesReport(
				authentication.getName(),
				buildPartnerFilter(from, to, category, area, status, unit),
				page, size, sort
			)
		);
	}

	@GetMapping("/contributions/export")
	public ResponseEntity<byte[]> exportOwnContributions(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit,
			@RequestParam(required = false) String sort) {
		return toCsvResponse(
			reportExportService.exportReport(
				"partner-contributions",
				authentication.getName(),
				buildPartnerFilter(from, to, category, area, null, unit),
				sort
			)
		);
	}

	@GetMapping("/resources/export")
	public ResponseEntity<byte[]> exportOwnResources(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String unit,
			@RequestParam(required = false) String sort) {
		return toCsvResponse(
			reportExportService.exportReport(
				"partner-resources",
				authentication.getName(),
				buildPartnerFilter(from, to, category, area, status, unit),
				sort
			)
		);
	}

	private ResponseEntity<byte[]> toCsvResponse(ReportExportService.ExportedCsv exported) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(TEXT_CSV_UTF8);
		headers.setContentDisposition(ContentDisposition.attachment().filename(exported.filename(), StandardCharsets.UTF_8).build());
		headers.set("X-Content-Type-Options", "nosniff");
		headers.set("Cache-Control", "no-store");
		return ResponseEntity.ok().headers(headers).body(exported.bytes());
	}

	private ReportFilterDTO buildPartnerFilter(
			String from,
			String to,
			String category,
			String area,
			String status,
			String unit) {
		ReportFilterDTO dto = new ReportFilterDTO();
		dto.setFrom(from);
		dto.setTo(to);
		dto.setCategory(category);
		dto.setArea(area);
		dto.setStatus(status);
		dto.setUnit(unit);
		return dto;
	}
}
