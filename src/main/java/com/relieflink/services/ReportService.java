package com.relieflink.services;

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
import com.relieflink.dto.ReportOverviewDTO;
import com.relieflink.dto.ResourceUtilizationDTO;
import com.relieflink.dto.TrendReportDTO;
import com.relieflink.dto.VolunteerActivityReportDTO;

public interface ReportService {

	ReportOverviewDTO getOverview(String coordinatorEmail, ReportFilterDTO filter);

	PagedReportResponseDTO<NeedReportDTO> getNeedsReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<CategoryReportDTO> getCategoryReport(
		String coordinatorEmail,
		ReportFilterDTO filter
	);

	PagedReportResponseDTO<AreaReportDTO> getAreaReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		String sort
	);

	PagedReportResponseDTO<ResourceUtilizationDTO> getResourceUtilizationReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<AllocationReportDTO> getAllocationReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<DeliveryPerformanceDTO> getDeliveryPerformanceReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<FulfilmentReportDTO> getVerifiedFulfilmentReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<PartnerContributionReportDTO> getPartnerContributionReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<VolunteerActivityReportDTO> getVolunteerActivityReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	TrendReportDTO getTrendReport(
		String coordinatorEmail,
		ReportFilterDTO filter,
		String grouping,
		String metric
	);

	ImpactReportDTO getImpactReport(String coordinatorEmail, ReportFilterDTO filter);

	PagedReportResponseDTO<ContributionDTO> getPartnerOwnContributionsReport(
		String partnerEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);

	PagedReportResponseDTO<ResourceUtilizationDTO> getPartnerOwnResourcesReport(
		String partnerEmail,
		ReportFilterDTO filter,
		int page,
		int size,
		String sort
	);
}
