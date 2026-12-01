package com.app.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.app.employee.EmployeeResponse;
import com.app.employee.EmployeeStatus;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ReportExportServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-01T14:30:00Z");
    private final ReportExportService exportService = new ReportExportService(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void exportsXlsxWithHeadersAndRows() throws Exception {
        byte[] excel = exportService.toExcel(List.of(employee(1)));

        assertThat(excel).startsWith((byte) 'P', (byte) 'K');
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            Row header = workbook.getSheetAt(0).getRow(0);
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("ID");
            assertThat(header.getCell(6).getStringCellValue()).isEqualTo("Created");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(1).getStringCellValue()).isEqualTo("Employee 1");
        }
    }

    @Test
    void pdfContainsTitleGenerationDateFiltersAndRows() throws Exception {
        byte[] pdf = exportService.toPdf(List.of(employee(1)), "Status: Active");

        String text = pdfText(pdf);
        assertThat(new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        assertThat(text).contains("Employee Report", "GLOBUS MEDICAL", "Generated 2026-12-01 14:30 UTC",
                "Filters: Status: Active", "Employee 1", "2026-11-15", "Page 1 of 1");
    }

    @Test
    void pdfPaginatesLargeReportsAndRepeatsHeaders() throws Exception {
        List<EmployeeResponse> employees = IntStream.rangeClosed(1, 30).mapToObj(ReportExportServiceTest::employee).toList();

        byte[] pdf = exportService.toPdf(employees, null);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(2);
        }
        assertThat(pdfText(pdf)).contains("Page 2 of 2", "Employee 30");
    }

    @Test
    void pdfForEmptyReportExplainsNoRecords() throws Exception {
        assertThat(pdfText(exportService.toPdf(List.of(), null))).contains("No records match");
    }

    private static String pdfText(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static EmployeeResponse employee(int id) {
        return new EmployeeResponse((long) id, "Employee " + id, "Engineering", "employee" + id + "@example.com",
                "5550100101", EmployeeStatus.ACTIVE, Instant.parse("2026-11-15T09:00:00Z"));
    }
}
