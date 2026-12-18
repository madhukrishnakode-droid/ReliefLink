package com.relieflink.services;

import com.relieflink.dto.ReportFilterDTO;

public interface ReportExportService {

	ExportedCsv exportReport(
		String reportType,
		String requesterEmail,
		ReportFilterDTO filter,
		String sort
	);

	record ExportedCsv(byte[] bytes, String filename, int rowCount) {
	}
}
