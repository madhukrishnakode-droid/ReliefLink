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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.AllocationReportDTO;
import com.relieflink.dto.AreaReportDTO;
import com.relieflink.dto.CategoryReportDTO;
import com.relieflink.dto.DeliveryPerformanceDTO;
import com.relieflink.dto.FulfilmentReportDTO;
import com.relieflink.dto.ImpactReportDTO;
import com.relieflink.dto.NeedReportDTO;
import com.relieflink.dto.PagedReportResponseDTO;
import com.relieflink.dto.PartnerContributionReportDTO;
import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.dto.ReportOverviewDTO;
import com.relieflink.dto.ResourceUtilizationDTO;
import com.relieflink.dto.TrendReportDTO;
import com.relieflink.dto.VolunteerActivityReportDTO;
import com.relieflink.services.ReportExportService;
import com.relieflink.services.ReportService;

@RestController
@RequestMapping({ "/api/reports", "/api/coordinator/reports" })
@PreAuthorize("hasRole('COORDINATOR')")
public class ReportController {

	private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

	@Autowired
	private ReportService reportService;

	@Autowired
	private ReportExportService reportExportService;

	@GetMapping("/overview")
	public ResponseEntity<ReportOverviewDTO> getOverview(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) Long volunteerId) {
		return ResponseEntity.ok(
			reportService.getOverview(
				authentication.getName(),
				buildFilter(from, to, category, area, null, null, null, partnerId, volunteerId, null, unit, null)
			)
		);
	}

	@GetMapping("/needs")
	public ResponseEntity<PagedReportResponseDTO<NeedReportDTO>> getNeedsReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String urgency,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getNeedsReport(
				authentication.getName(),
				buildFilter(from, to, category, area, status, null, null, null, null, urgency, unit, null),
				page, size, sort
			)
		);
	}

	@GetMapping("/categories")
	public ResponseEntity<PagedReportResponseDTO<CategoryReportDTO>> getCategoryReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit) {
		return ResponseEntity.ok(
			reportService.getCategoryReport(
				authentication.getName(),
				buildFilter(from, to, category, area, null, null, null, null, null, null, unit, null)
			)
		);
	}

	@GetMapping("/areas")
	public ResponseEntity<PagedReportResponseDTO<AreaReportDTO>> getAreaReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "unmetNeeds,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getAreaReport(
				authentication.getName(),
				buildFilter(from, to, category, area, null, null, null, null, null, null, unit, null),
				sort
			)
		);
	}

	@GetMapping("/resources")
	public ResponseEntity<PagedReportResponseDTO<ResourceUtilizationDTO>> getResourceReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getResourceUtilizationReport(
				authentication.getName(),
				buildFilter(from, to, category, area, status, null, null, partnerId, null, null, unit, null),
				page, size, sort
			)
		);
	}

	@GetMapping("/allocations")
	public ResponseEntity<PagedReportResponseDTO<AllocationReportDTO>> getAllocationReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String verificationStatus,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getAllocationReport(
				authentication.getName(),
				buildFilter(from, to, category, area, status, verificationStatus, null, partnerId, null, null, unit, null),
				page, size, sort
			)
		);
	}

	@GetMapping("/deliveries")
	public ResponseEntity<PagedReportResponseDTO<DeliveryPerformanceDTO>> getDeliveryReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String verificationStatus,
			@RequestParam(required = false) String verificationMethod,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) Long volunteerId,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "deliveredAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getDeliveryPerformanceReport(
				authentication.getName(),
				buildFilter(from, to, category, area, status, verificationStatus, verificationMethod, partnerId, volunteerId, null, unit, null),
				page, size, sort
			)
		);
	}

	@GetMapping("/fulfilment")
	public ResponseEntity<PagedReportResponseDTO<FulfilmentReportDTO>> getFulfilmentReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "COHORT") String mode,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getVerifiedFulfilmentReport(
				authentication.getName(),
				buildFilter(from, to, category, area, status, null, null, null, null, null, unit, mode),
				page, size, sort
			)
		);
	}

	@GetMapping("/partners")
	public ResponseEntity<PagedReportResponseDTO<PartnerContributionReportDTO>> getPartnerReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "verifiedDeliveryCount,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getPartnerContributionReport(
				authentication.getName(),
				buildFilter(from, to, category, area, status, null, null, partnerId, null, null, unit, null),
				page, size, sort
			)
		);
	}

	@GetMapping("/volunteers")
	public ResponseEntity<PagedReportResponseDTO<VolunteerActivityReportDTO>> getVolunteerReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) Long volunteerId,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "verifiedDeliveryCount,desc") String sort) {
		return ResponseEntity.ok(
			reportService.getVolunteerActivityReport(
				authentication.getName(),
				buildFilter(from, to, category, area, null, null, null, null, volunteerId, null, unit, null),
				page, size, sort
			)
		);
	}

	@GetMapping("/trends")
	public ResponseEntity<TrendReportDTO> getTrendReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "DAILY") String grouping,
			@RequestParam(defaultValue = "ALL") String metric) {
		return ResponseEntity.ok(
			reportService.getTrendReport(
				authentication.getName(),
				buildFilter(from, to, category, area, null, null, null, null, null, null, unit, null),
				grouping,
				metric
			)
		);
	}

	@GetMapping("/impact")
	public ResponseEntity<ImpactReportDTO> getImpactReport(
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String unit) {
		return ResponseEntity.ok(
			reportService.getImpactReport(
				authentication.getName(),
				buildFilter(from, to, category, area, null, null, null, null, null, null, unit, null)
			)
		);
	}

	@GetMapping("/{reportType}/export")
	public ResponseEntity<byte[]> exportReportCsv(
			@PathVariable String reportType,
			Authentication authentication,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String verificationStatus,
			@RequestParam(required = false) String verificationMethod,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) Long volunteerId,
			@RequestParam(required = false) String urgency,
			@RequestParam(required = false) String unit,
			@RequestParam(required = false) String mode,
			@RequestParam(required = false) String sort) {
		ReportExportService.ExportedCsv exported = reportExportService.exportReport(
			reportType,
			authentication.getName(),
			buildFilter(from, to, category, area, status, verificationStatus, verificationMethod, partnerId, volunteerId, urgency, unit, mode),
			sort
		);
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(TEXT_CSV_UTF8);
		headers.setContentDisposition(ContentDisposition.attachment().filename(exported.filename(), StandardCharsets.UTF_8).build());
		headers.set("X-Content-Type-Options", "nosniff");
		headers.set("Cache-Control", "no-store");
		return ResponseEntity.ok().headers(headers).body(exported.bytes());
	}

	private ReportFilterDTO buildFilter(
			String from,
			String to,
			String category,
			String area,
			String status,
			String verificationStatus,
			String verificationMethod,
			Long partnerId,
			Long volunteerId,
			String urgency,
			String unit,
			String mode) {
		ReportFilterDTO dto = new ReportFilterDTO();
		dto.setFrom(from);
		dto.setTo(to);
		dto.setCategory(category);
		dto.setArea(area);
		dto.setStatus(status);
		dto.setVerificationStatus(verificationStatus);
		dto.setVerificationMethod(verificationMethod);
		dto.setPartnerId(partnerId);
		dto.setVolunteerId(volunteerId);
		dto.setUrgency(urgency);
		dto.setUnit(unit);
		dto.setMode(mode);
		return dto;
	}
}
