package com.relieflink.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.relieflink.dto.*;
import com.relieflink.repos.AidNeedRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final AidNeedRepo needRepo;

    public List<CategoryStatsDTO> getCategoryStats() {

        return needRepo.getCategoryStats();
    }

    public List<AreaStatsDTO> getAreaStats() {

        return needRepo.getAreaStats();
    }

    public FulfilmentReportDTO getFulfilmentReport(
            String area,
            String category,
            LocalDate from,
            LocalDate to) {

        if (from != null && to != null
                && from.isAfter(to)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid date range"
            );
        }

        LocalDateTime start = from == null
            ? null : from.atStartOfDay();

        LocalDateTime end = to == null
            ? null : to.plusDays(1).atStartOfDay();

        long open = needRepo.countFilteredNeeds(
            "OPEN", area, category, start, end
        );

        long partial = needRepo.countFilteredNeeds(
            "PARTIALLY_FULFILLED",
            area, category, start, end
        );

        long fulfilled = needRepo.countFilteredNeeds(
            "FULFILLED",
            area, category, start, end
        );

        long expired = needRepo.countFilteredNeeds(
            "EXPIRED",
            area, category, start, end
        );

        long total = open + partial + fulfilled + expired;

        double rate = total == 0
            ? 0
            : Math.round(
                fulfilled * 10000.0 / total
              ) / 100.0;

        return new FulfilmentReportDTO(
            total,
            open,
            partial,
            fulfilled,
            expired,
            rate
        );
    }

    public String exportReport(
            String area,
            String category,
            LocalDate from,
            LocalDate to) {

        FulfilmentReportDTO report =
            getFulfilmentReport(
                area, category, from, to
            );

        StringBuilder csv = new StringBuilder();

        csv.append("Metric,Value\n");

        csv.append("Total Needs,")
           .append(report.getTotalNeeds())
           .append("\n");

        csv.append("Open Needs,")
           .append(report.getOpenNeeds())
           .append("\n");

        csv.append("Partially Fulfilled,")
           .append(report.getPartiallyFulfilledNeeds())
           .append("\n");

        csv.append("Fulfilled Needs,")
           .append(report.getFulfilledNeeds())
           .append("\n");

        csv.append("Expired Needs,")
           .append(report.getExpiredNeeds())
           .append("\n");

        csv.append("Fulfilment Rate (%),")
           .append(report.getFulfilmentRate())
           .append("\n");

        return csv.toString();
    }
}