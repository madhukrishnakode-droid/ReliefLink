package com.relieflink.services;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AllocationReportDTO;
import com.relieflink.dto.AreaReportDTO;
import com.relieflink.dto.CategoryReportDTO;
import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.DeliveryPerformanceDTO;
import com.relieflink.dto.FulfilmentReportDTO;
import com.relieflink.dto.ImpactReportDTO;
import com.relieflink.dto.NeedReportDTO;
import com.relieflink.dto.PagedReportResponseDTO;
import com.relieflink.dto.PartnerContributionReportDTO;
import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.dto.ResourceUtilizationDTO;
import com.relieflink.dto.UnitQuantitySummaryDTO;
import com.relieflink.dto.VolunteerActivityReportDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.PayloadTooLargeException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;

@Service
public class ReportExportServiceImpl implements ReportExportService {

	private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
	private static final DateTimeFormatter CELL_DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	@Value("${app.reports.max-export-rows:5000}")
	private int maxExportRows;

	@Autowired
	private ReportService reportService;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private AuditService auditService;

	@Override
	@Transactional
	public ExportedCsv exportReport(
			String rawReportType,
			String requesterEmail,
			ReportFilterDTO filter,
			String sort) {
		if (rawReportType == null || rawReportType.isBlank()) {
			throw new BadRequestException("Report type is required for CSV export.");
		}
		String reportType = rawReportType.trim().toLowerCase(Locale.ROOT);
		User actor = userRepo.findByEmail(DispatchSupport.normalizeEmail(requesterEmail))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));

		boolean partnerReport = "partner-contributions".equals(reportType) || "partner-resources".equals(reportType);
		if (partnerReport) {
			if (actor.getRole() != Role.PARTNER) {
				throw new AccessDeniedException("Only partner users can export partner contribution/resource reports.");
			}
		} else {
			if (actor.getRole() != Role.COORDINATOR) {
				throw new AccessDeniedException("Only field coordinators can export system-wide analytical reports.");
			}
		}

		StringBuilder csv = new StringBuilder();
		int rowCount;
		String fileSlug;

		switch (reportType) {
			case "needs" -> {
				List<NeedReportDTO> rows = fetchAllPages(
					p -> reportService.getNeedsReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "community-needs-report";
				appendRow(csv,
					"Need ID", "Category", "Required Qty", "Unit", "Urgency", "Service Area",
					"Household Size Band", "Status", "Active Reserved Qty", "Verified Delivered Qty",
					"Remaining Unfulfilled Qty", "Verified Fulfilment (%)", "Created At", "Verified At", "Valid Until");
				for (NeedReportDTO r : rows) {
					appendRow(csv,
						r.getNeedId(), r.getCategory(), r.getRequiredQuantity(), r.getUnit(), r.getUrgency(),
						r.getArea(), r.getHouseholdSizeBand(), r.getStatus(), r.getActiveReservedQuantity(),
						r.getVerifiedDeliveredQuantity(), r.getRemainingUnfulfilledQuantity(),
						r.getVerifiedFulfilmentPercentage(), r.getCreatedAt(), r.getVerifiedAt(), r.getValidUntil());
				}
			}
			case "categories" -> {
				PagedReportResponseDTO<CategoryReportDTO> res = reportService.getCategoryReport(requesterEmail, filter);
				enforceRowLimit(res.getTotalElements(), "categories");
				List<CategoryReportDTO> rows = res.getContent();
				rowCount = rows.size();
				fileSlug = "category-fulfilment-report";
				appendRow(csv,
					"Category", "Total Needs", "Eligible Verified Needs", "Active Open Needs",
					"Partially Fulfilled Needs", "Fully Fulfilled Needs", "Expired Verified Needs",
					"Average Verified Fulfilment (%)", "Fully Fulfilled Rate (%)", "Verified Deliveries",
					"Unit Quantity Breakdown");
				for (CategoryReportDTO r : rows) {
					appendRow(csv,
						r.getCategory(), r.getTotalRegisteredNeeds(), r.getEligibleVerifiedNeeds(),
						r.getActiveOpenNeeds(), r.getPartiallyFulfilledNeeds(), r.getFullyFulfilledNeeds(),
						r.getExpiredVerifiedNeeds(), r.getAverageVerifiedFulfilmentPercentage(),
						r.getFullyFulfilledNeedRate(), r.getVerifiedDeliveryCount(),
						formatUnitSummaries(r.getUnitSummaries()));
				}
			}
			case "areas" -> {
				PagedReportResponseDTO<AreaReportDTO> res = reportService.getAreaReport(requesterEmail, filter, sort);
				enforceRowLimit(res.getTotalElements(), "areas");
				List<AreaReportDTO> rows = res.getContent();
				rowCount = rows.size();
				fileSlug = "area-fulfilment-report";
				appendRow(csv,
					"Service Area", "Total Needs", "Eligible Verified Needs", "Active Open Needs",
					"Urgent Active Needs", "Partially Fulfilled Needs", "Fully Fulfilled Needs",
					"Remaining Unmet Needs", "Average Verified Fulfilment (%)", "Fully Fulfilled Rate (%)",
					"Verified Deliveries");
				for (AreaReportDTO r : rows) {
					appendRow(csv,
						r.getArea(), r.getTotalRegisteredNeeds(), r.getEligibleVerifiedNeeds(),
						r.getActiveOpenNeeds(), r.getUrgentActiveNeeds(), r.getPartiallyFulfilledNeeds(),
						r.getFullyFulfilledNeeds(), r.getRemainingUnmetNeeds(),
						r.getAverageVerifiedFulfilmentPercentage(), r.getFullyFulfilledNeedRate(),
						r.getVerifiedDeliveryCount());
				}
			}
			case "resources", "partner-resources" -> {
				List<ResourceUtilizationDTO> rows = "partner-resources".equals(reportType)
					? fetchAllPages(p -> reportService.getPartnerOwnResourcesReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort))
					: fetchAllPages(p -> reportService.getResourceUtilizationReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort));
				rowCount = rows.size();
				fileSlug = "resource-utilization";
				appendRow(csv,
					"Offer ID", "Partner Organization", "Resource Name", "Category", "Service Area",
					"Unit", "Original Offered Qty", "Active Reserved Qty", "Verified Delivered Qty",
					"Remaining Uncommitted Qty", "Currently Allocatable Qty", "Offer Status",
					"Reservation Utilization (%)", "Verified Utilization (%)", "Total Committed Utilization (%)",
					"Available From", "Available Until", "Created At");
				for (ResourceUtilizationDTO r : rows) {
					appendRow(csv,
						r.getOfferId(), r.getPartnerName(), r.getResourceName(), r.getCategory(),
						r.getArea(), r.getUnit(), r.getOriginalOfferedQuantity(), r.getActiveReservedQuantity(),
						r.getVerifiedDeliveredQuantity(), r.getRemainingUncommittedQuantity(),
						r.getCurrentlyAllocatableQuantity(), r.getStatus(),
						r.getReservationUtilizationPercentage(), r.getVerifiedUtilizationPercentage(),
						r.getTotalCommittedUtilizationPercentage(), r.getAvailableFrom(), r.getAvailableUntil(),
						r.getCreatedAt());
				}
			}
			case "allocations" -> {
				List<AllocationReportDTO> rows = fetchAllPages(
					p -> reportService.getAllocationReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "allocation-report";
				appendRow(csv,
					"Allocation ID", "Need ID", "Offer ID", "Partner Organization", "Category",
					"Resource Name", "Allocated Qty", "Unit", "Delivery Area", "Allocation Status",
					"Dispatch Status", "Verification Status", "Verified At", "Created At");
				for (AllocationReportDTO r : rows) {
					appendRow(csv,
						r.getAllocationId(), r.getNeedId(), r.getOfferId(), r.getPartnerName(), r.getCategory(),
						r.getResourceName(), r.getAllocatedQuantity(), r.getUnit(), r.getDeliveryArea(),
						r.getStatus(), r.getDispatchStatus(), r.getVerificationStatus(), r.getVerifiedAt(), r.getCreatedAt());
				}
			}
			case "deliveries" -> {
				List<DeliveryPerformanceDTO> rows = fetchAllPages(
					p -> reportService.getDeliveryPerformanceReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "delivery-performance-report";
				appendRow(csv,
					"Dispatch ID", "Allocation ID", "Resource Name", "Category", "Partner Organization",
					"Assigned Volunteer", "Allocated Qty", "Reported Delivered Qty", "Verified Delivered Qty",
					"Unit", "Delivery Area", "Dispatch Status", "Verification Status", "Verification Method",
					"On Time", "Overdue", "Delivery Delay (Hours)", "Verification Delay (Hours)",
					"Has Discrepancy", "Planned Pickup", "Actual Pickup", "Planned Delivery",
					"Actual Delivery", "Verification Timestamp");
				for (DeliveryPerformanceDTO r : rows) {
					appendRow(csv,
						r.getDispatchId(), r.getAllocationId(), r.getResourceName(), r.getCategory(),
						r.getPartnerName(), r.getVolunteerName(), r.getAllocatedQuantity(),
						r.getReportedDeliveredQuantity(), r.getVerifiedDeliveredQuantity(), r.getUnit(),
						r.getDeliveryArea(), r.getDispatchStatus(), r.getVerificationStatus(),
						r.getVerificationMethod(), r.getOnTime(), r.isOverdue(), r.getDeliveryDelayHours(),
						r.getVerificationDelayHours(), r.isHasDiscrepancy(), r.getPlannedPickupAt(),
						r.getActualPickupAt(), r.getPlannedDeliveryAt(), r.getActualDeliveryAt(),
						r.getVerificationTimestamp());
				}
			}
			case "fulfilment" -> {
				List<FulfilmentReportDTO> rows = fetchAllPages(
					p -> reportService.getVerifiedFulfilmentReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "fulfilment-report";
				appendRow(csv,
					"Need ID", "Category", "Service Area", "Required Qty", "Unit",
					"Active Reserved Qty", "Verified Delivered Qty", "Remaining Unfulfilled Qty",
					"Remaining Allocatable Qty", "Verified Fulfilment (%)", "Status",
					"Created At", "Need Verified At", "Most Recent Delivery Verified At");
				for (FulfilmentReportDTO r : rows) {
					appendRow(csv,
						r.getNeedId(), r.getCategory(), r.getArea(), r.getRequiredQuantity(), r.getUnit(),
						r.getActiveReservedQuantity(), r.getVerifiedDeliveredQuantity(),
						r.getRemainingUnfulfilledQuantity(), r.getRemainingAllocatableQuantity(),
						r.getVerifiedFulfilmentPercentage(), r.getStatus(), r.getCreatedAt(),
						r.getVerificationDate(), r.getMostRecentDeliveryVerificationDate());
				}
			}
			case "partners" -> {
				List<PartnerContributionReportDTO> rows = fetchAllPages(
					p -> reportService.getPartnerContributionReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "partner-contribution-report";
				appendRow(csv,
					"Organization ID", "Organization Name", "Organization Type", "Service Area",
					"Verification Status", "Published Offers", "Active Allocations", "Verified Deliveries",
					"Verified Utilization (%)", "Verified Quantity Breakdown");
				for (PartnerContributionReportDTO r : rows) {
					appendRow(csv,
						r.getOrganizationId(), r.getOrganizationName(), r.getOrganizationType(),
						r.getServiceArea(), r.getVerificationStatus(), r.getPublishedOfferCount(),
						r.getActiveAllocationCount(), r.getVerifiedDeliveryCount(),
						r.getVerifiedUtilizationPercentage(), formatUnitSummaries(r.getCompatibleQuantities()));
				}
			}
			case "partner-contributions" -> {
				List<ContributionDTO> rows = fetchAllPages(
					p -> reportService.getPartnerOwnContributionsReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "partner-contributions";
				appendRow(csv,
					"Allocation ID", "Offer ID", "Need ID", "Dispatch ID", "Resource Name",
					"Category", "Verified Delivered Qty", "Unit", "Delivery Area",
					"Delivered At", "Verified At", "Verification Method");
				for (ContributionDTO r : rows) {
					appendRow(csv,
						r.getAllocationId(), r.getOfferId(), r.getNeedId(), r.getDispatchId(),
						r.getResourceName(), r.getCategory(), r.getVerifiedDeliveredQty(), r.getUnit(),
						r.getArea(), r.getDeliveredAt(), r.getConfirmedAt(), r.getVerificationMethod());
				}
			}
			case "volunteers" -> {
				List<VolunteerActivityReportDTO> rows = fetchAllPages(
					p -> reportService.getVolunteerActivityReport(requesterEmail, filter, p, ReportValidationSupport.MAX_PAGE_SIZE, sort)
				);
				rowCount = rows.size();
				fileSlug = "volunteer-activity-report";
				appendRow(csv,
					"Volunteer ID", "Volunteer Name", "Assigned Tasks", "Accepted Tasks",
					"Declined Tasks", "Picked-Up Tasks", "Physically Delivered Tasks",
					"Verified Deliveries", "Pending Verification", "Currently Overdue Tasks",
					"On-Time Deliveries", "Late Deliveries", "On-Time Rate (%)",
					"Historical Accepted Events", "Historical Declined Events");
				for (VolunteerActivityReportDTO r : rows) {
					appendRow(csv,
						r.getVolunteerId(), r.getVolunteerName(), r.getAssignedTaskCount(),
						r.getAcceptedTaskCount(), r.getDeclinedTaskCount(), r.getPickedUpTaskCount(),
						r.getPhysicallyDeliveredTaskCount(), r.getVerifiedDeliveryCount(),
						r.getPendingVerificationCount(), r.getCurrentlyOverdueTaskCount(),
						r.getOnTimeDeliveryCount(), r.getLateDeliveryCount(), r.getOnTimeDeliveryRate(),
						r.getHistoricalAcceptedEvents(), r.getHistoricalDeclinedEvents());
				}
			}
			case "impact" -> {
				ImpactReportDTO impact = reportService.getImpactReport(requesterEmail, filter);
				List<ImpactReportDTO.SdgSection> sections = impact.getSdgSections();
				enforceRowLimit(sections.size(), "impact");
				rowCount = sections.size();
				fileSlug = "sdg-impact-report";
				appendRow(csv,
					"SDG Code", "SDG Title", "Operational Description", "Needs/Entities Supported",
					"Fully Fulfilled / Active Count", "Verified Deliveries", "Fulfilment/Utilization Rate (%)",
					"Compatible Quantities", "Reporting Disclaimer");
				for (ImpactReportDTO.SdgSection s : sections) {
					appendRow(csv,
						s.getSdgCode(), s.getSdgTitle(), s.getDescription(), s.getNeedsSupportedCount(),
						s.getFullyFulfilledCount(), s.getVerifiedDeliveriesCount(),
						s.getFulfilmentRatePercentage(), formatUnitSummaries(s.getCompatibleQuantities()),
						impact.getDisclaimerLabel());
				}
			}
			default -> throw new BadRequestException("Unsupported CSV export report type: '" + rawReportType + "'.");
		}

		byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
		String filename = "relieflink-" + fileSlug + "-" + LocalDate.now().format(FILE_DATE_FMT) + ".csv";

		auditService.recordEvent(
			actor,
			"ReportExport",
			actor.getId(),
			"REPORT_EXPORTED",
			"Exported CSV report '" + reportType + "' (" + rowCount + " rows) with filters: " + summarizeNonSensitiveFilters(filter) + "."
		);

		return new ExportedCsv(bytes, filename, rowCount);
	}

	private <T> List<T> fetchAllPages(Function<Integer, PagedReportResponseDTO<T>> pageLoader) {
		PagedReportResponseDTO<T> first = pageLoader.apply(0);
		enforceRowLimit(first.getTotalElements(), "export");
		List<T> all = new ArrayList<>(first.getContent());
		for (int p = 1; p < first.getTotalPages(); p++) {
			all.addAll(pageLoader.apply(p).getContent());
		}
		return all;
	}

	private void enforceRowLimit(long totalElements, String context) {
		if (totalElements > maxExportRows) {
			throw new PayloadTooLargeException(
				"CSV export for '" + context + "' contains " + totalElements
				+ " matching records, exceeding the maximum limit of " + maxExportRows
				+ ". Apply narrower date or attribute filters and try again."
			);
		}
	}

	private void appendRow(StringBuilder sb, Object... cells) {
		for (int i = 0; i < cells.length; i++) {
			if (i > 0) {
				sb.append(',');
			}
			sb.append(formatCsvCell(cells[i]));
		}
		sb.append("\r\n");
	}

	private String formatCsvCell(Object value) {
		if (value == null) {
			return "";
		}
		// Keep legitimate numbers strictly unquoted numeric values
		if (value instanceof Number) {
			return value.toString();
		}
		if (value instanceof LocalDateTime ldt) {
			return ldt.format(CELL_DT_FMT);
		}

		String text = String.valueOf(value);
		// Prevent CSV formula injection on both raw and left-trimmed untrusted strings
		String trimmedLeading = text.stripLeading();
		boolean dangerousFormulaPrefix = isFormulaStart(text) || isFormulaStart(trimmedLeading);
		if (dangerousFormulaPrefix) {
			text = "'" + text;
		}

		boolean needsQuotes = dangerousFormulaPrefix
			|| text.contains(",")
			|| text.contains("\"")
			|| text.contains("\n")
			|| text.contains("\r");
		if (needsQuotes) {
			return "\"" + text.replace("\"", "\"\"") + "\"";
		}
		return text;
	}

	private boolean isFormulaStart(String text) {
		if (text == null || text.isEmpty()) {
			return false;
		}
		char first = text.charAt(0);
		return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
	}

	private String formatUnitSummaries(List<UnitQuantitySummaryDTO> summaries) {
		if (summaries == null || summaries.isEmpty()) {
			return "";
		}
		List<String> parts = new ArrayList<>();
		for (UnitQuantitySummaryDTO u : summaries) {
			if (u.getVerifiedDeliveredQuantity() != null) {
				parts.add(u.getCategory() + ": " + u.getVerifiedDeliveredQuantity() + " " + u.getUnit());
			}
		}
		return String.join("; ", parts);
	}

	private String summarizeNonSensitiveFilters(ReportFilterDTO f) {
		if (f == null) {
			return "none";
		}
		List<String> parts = new ArrayList<>();
		if (f.getFrom() != null) {
			parts.add("from=" + f.getFrom());
		}
		if (f.getTo() != null) {
			parts.add("to=" + f.getTo());
		}
		if (f.getCategory() != null) {
			parts.add("category=" + f.getCategory());
		}
		if (f.getArea() != null) {
			parts.add("area=" + f.getArea());
		}
		if (f.getStatus() != null) {
			parts.add("status=" + f.getStatus());
		}
		if (f.getUnit() != null) {
			parts.add("unit=" + f.getUnit());
		}
		if (f.getMode() != null) {
			parts.add("mode=" + f.getMode());
		}
		return parts.isEmpty() ? "none" : String.join(", ", parts);
	}
}
