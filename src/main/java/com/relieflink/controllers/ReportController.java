package com.relieflink.controllers;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.*;
import com.relieflink.services.ReportService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('COORDINATOR')")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService service;

    @GetMapping("/categories")
    public List<CategoryStatsDTO> getCategoryStats() {

        return service.getCategoryStats();
    }

    @GetMapping("/areas")
    public List<AreaStatsDTO> getAreaStats() {

        return service.getAreaStats();
    }

    @GetMapping("/fulfilment")
    public FulfilmentReportDTO getFulfilmentReport(

        @RequestParam(required = false) String area,

        @RequestParam(required = false) String category,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate from,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate to) {

        return service.getFulfilmentReport(
            area, category, from, to
        );
    }

    @GetMapping("/fulfilment/export")
    public ResponseEntity<String> exportReport(

        @RequestParam(required = false) String area,

        @RequestParam(required = false) String category,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate from,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate to) {

        String csv = service.exportReport(
            area, category, from, to
        );

        return ResponseEntity.ok()

            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=fulfilment-report.csv"
            )

            .contentType(
                MediaType.parseMediaType("text/csv")
            )

            .body(csv);
    }
}