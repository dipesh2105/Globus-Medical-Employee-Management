package com.app.report;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.app.common.error.ApiException;
import com.app.employee.EmployeeController;
import com.app.employee.EmployeeStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private static final MediaType XLSX_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private final ReportService reportService;
    private final ReportExportService exportService;

    public ReportController(ReportService reportService, ReportExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/employees")
    public Object employees(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "name,asc") @NonNull String sort,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        DateRange range = range(fromDate, toDate);
        return reportService.findEmployees(search, department, parseStatus(status),
                range.from(), range.before(), EmployeeController.pageRequest(page, size, sort));
    }

    @GetMapping("/summary")
    public ReportSummaryResponse summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        DateRange range = range(fromDate, toDate);
        return reportService.summary(range.from(), range.before());
    }

    @GetMapping("/employees/export/excel")
    public ResponseEntity<ByteArrayResource> exportExcel(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate)
            throws IOException {
        DateRange range = range(fromDate, toDate);
        List<com.app.employee.EmployeeResponse> rows = reportService.exportEmployees(
                search, department, parseStatus(status), range.from(), range.before());
        byte[] file = exportService.toExcel(rows);
        return download(file, XLSX_MEDIA_TYPE, "employees.xlsx");
    }

    @GetMapping("/employees/export/pdf")
    public ResponseEntity<ByteArrayResource> exportPdf(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate)
            throws IOException {
        DateRange range = range(fromDate, toDate);
        List<com.app.employee.EmployeeResponse> rows = reportService.exportEmployees(
                search, department, parseStatus(status), range.from(), range.before());
        byte[] file = exportService.toPdf(rows, describeFilters(search, department, status, fromDate, toDate));
        return download(file, MediaType.APPLICATION_PDF, "employees.pdf");
    }

    static String describeFilters(
            String search, String department, String status, LocalDate fromDate, LocalDate toDate) {
        List<String> parts = new java.util.ArrayList<>();
        if (fromDate != null || toDate != null) {
            parts.add("Created " + (fromDate == null ? "any time" : fromDate) + " to " + (toDate == null ? "today" : toDate));
        }
        if (status != null && !status.isBlank()) {
            parts.add("Status: " + EmployeeStatus.fromValue(status).label());
        }
        if (department != null && !department.isBlank()) {
            parts.add("Department: " + department.trim());
        }
        if (search != null && !search.isBlank()) {
            parts.add("Search: \"" + search.trim() + "\"");
        }
        return parts.isEmpty() ? "None (all records)" : String.join("; ", parts);
    }

    private EmployeeStatus parseStatus(String status) {
        return status == null || status.isBlank() ? null : EmployeeStatus.fromValue(status);
    }

    private DateRange range(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ApiException("INVALID_DATE_RANGE", "fromDate must be on or before toDate", HttpStatus.BAD_REQUEST);
        }
        Instant from = fromDate == null ? null : fromDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant before = toDate == null ? null : toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return new DateRange(from, before);
    }

    private ResponseEntity<ByteArrayResource> download(byte[] content, MediaType mediaType, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentLength(content.length);
        return new ResponseEntity<>(new ByteArrayResource(content), headers, HttpStatus.OK);
    }

    private record DateRange(Instant from, Instant before) {
    }
}
