package com.app.report;

import com.app.employee.EmployeeResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ReportExportService {
    static final String COMPANY = "Globus Medical";
    static final String TITLE = "Employee Report";
    private static final String[] HEADERS = {"ID", "Name", "Department", "Email", "Phone", "Status", "Created"};
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    // PDF layout (US Letter landscape, points).
    private static final float PAGE_WIDTH = PDRectangle.LETTER.getHeight();
    private static final float PAGE_HEIGHT = PDRectangle.LETTER.getWidth();
    private static final float MARGIN = 36;
    private static final float[] COLUMN_WIDTHS = {36, 140, 110, 200, 90, 64, 80};
    private static final float ROW_HEIGHT = 18;
    private static final float TABLE_TOP = 492;
    private static final int ROWS_PER_PAGE = 23;
    private static final float CELL_PADDING = 4;

    private final Clock clock;

    public ReportExportService() {
        this(Clock.systemUTC());
    }

    ReportExportService(Clock clock) {
        this.clock = clock;
    }

    public byte[] toExcel(List<EmployeeResponse> employees) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Employees");

            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(boldFont);
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("yyyy-mm-dd"));

            Row header = sheet.createRow(0);
            for (int column = 0; column < HEADERS.length; column++) {
                header.createCell(column).setCellValue(HEADERS[column]);
                header.getCell(column).setCellStyle(headerStyle);
            }
            int rowIndex = 1;
            for (EmployeeResponse employee : employees) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(employee.id());
                row.createCell(1).setCellValue(employee.name());
                row.createCell(2).setCellValue(employee.department());
                row.createCell(3).setCellValue(employee.email());
                row.createCell(4).setCellValue(employee.phone() == null ? "" : employee.phone());
                row.createCell(5).setCellValue(employee.status().label());
                if (employee.createdAt() != null) {
                    row.createCell(6).setCellValue(Date.from(employee.createdAt()));
                    row.getCell(6).setCellStyle(dateStyle);
                }
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new CellRangeAddress(0, Math.max(0, rowIndex - 1), 0, HEADERS.length - 1));
            for (int column = 0; column < HEADERS.length; column++) {
                sheet.autoSizeColumn(column);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public byte[] toPdf(List<EmployeeResponse> employees) throws IOException {
        return toPdf(employees, null);
    }

    /**
     * Renders the report as a gridded table with a company header, title, generation timestamp,
     * an optional filter description, and "Page x of y" footers.
     */
    public byte[] toPdf(List<EmployeeResponse> employees, String filterSummary) throws IOException {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            String generated = "Generated " + TIMESTAMP.format(clock.instant())
                    + "  |  " + employees.size() + (employees.size() == 1 ? " record" : " records");
            int totalPages = Math.max(1, (employees.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);

            for (int pageIndex = 0; pageIndex < totalPages; pageIndex++) {
                PDPage page = new PDPage(new PDRectangle(PAGE_WIDTH, PAGE_HEIGHT));
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    drawHeader(content, regular, bold, generated, filterSummary);
                    drawRow(content, bold, TABLE_TOP, HEADERS, true);

                    float rowTop = TABLE_TOP - ROW_HEIGHT;
                    int first = pageIndex * ROWS_PER_PAGE;
                    int last = Math.min(employees.size(), first + ROWS_PER_PAGE);
                    for (int index = first; index < last; index++) {
                        drawRow(content, regular, rowTop, cells(employees.get(index)), false);
                        rowTop -= ROW_HEIGHT;
                    }
                    if (employees.isEmpty()) {
                        text(content, regular, 9, MARGIN + CELL_PADDING, rowTop - 12.5f,
                                "No records match the selected filters.");
                    }
                    drawFooter(content, regular, pageIndex + 1, totalPages);
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private void drawHeader(PDPageContentStream content, PDType1Font regular, PDType1Font bold,
            String generated, String filterSummary) throws IOException {
        float top = PAGE_HEIGHT - MARGIN;
        content.setNonStrokingColor(0.09f, 0.435f, 0.514f);
        text(content, bold, 10, MARGIN, top - 10, COMPANY.toUpperCase());
        content.setNonStrokingColor(0.11f, 0.15f, 0.2f);
        text(content, bold, 18, MARGIN, top - 32, TITLE);
        content.setNonStrokingColor(0.4f, 0.45f, 0.5f);
        text(content, regular, 9, MARGIN, top - 48, generated);
        if (filterSummary != null && !filterSummary.isBlank()) {
            text(content, regular, 9, MARGIN, top - 61, "Filters: " + filterSummary);
        }
        content.setStrokingColor(0.09f, 0.435f, 0.514f);
        content.setLineWidth(1.2f);
        content.moveTo(MARGIN, top - 70);
        content.lineTo(PAGE_WIDTH - MARGIN, top - 70);
        content.stroke();
        content.setNonStrokingColor(0f, 0f, 0f);
    }

    private void drawRow(PDPageContentStream content, PDType1Font font, float top, String[] values, boolean header)
            throws IOException {
        float x = MARGIN;
        if (header) {
            content.setNonStrokingColor(0.91f, 0.953f, 0.957f);
            content.addRect(MARGIN, top - ROW_HEIGHT, tableWidth(), ROW_HEIGHT);
            content.fill();
        }
        content.setStrokingColor(0.8f, 0.83f, 0.85f);
        content.setLineWidth(0.5f);
        content.setNonStrokingColor(0.11f, 0.15f, 0.2f);
        for (int column = 0; column < COLUMN_WIDTHS.length; column++) {
            float width = COLUMN_WIDTHS[column];
            content.addRect(x, top - ROW_HEIGHT, width, ROW_HEIGHT);
            content.stroke();
            float size = header ? 8 : 8.5f;
            text(content, font, size, x + CELL_PADDING, top - 12.5f,
                    fit(values[column], font, size, width - 2 * CELL_PADDING));
            x += width;
        }
    }

    private void drawFooter(PDPageContentStream content, PDType1Font font, int page, int totalPages)
            throws IOException {
        content.setNonStrokingColor(0.4f, 0.45f, 0.5f);
        text(content, font, 8, MARGIN, MARGIN - 12, COMPANY + "  |  Confidential - internal use only");
        String pageLabel = "Page " + page + " of " + totalPages;
        float width = font.getStringWidth(pageLabel) / 1000 * 8;
        text(content, font, 8, PAGE_WIDTH - MARGIN - width, MARGIN - 12, pageLabel);
    }

    private static String[] cells(EmployeeResponse employee) {
        return new String[] {
            String.valueOf(employee.id()),
            employee.name(),
            employee.department(),
            employee.email(),
            employee.phone() == null ? "" : employee.phone(),
            employee.status().label(),
            employee.createdAt() == null ? "" : DATE.format(employee.createdAt())
        };
    }

    private static void text(PDPageContentStream content, PDType1Font font, float size, float x, float y, String value)
            throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(asPdfText(value));
        content.endText();
    }

    /** Truncates with an ellipsis so text never overflows its cell. */
    private static String fit(String value, PDType1Font font, float size, float maxWidth) throws IOException {
        String text = asPdfText(value);
        if (width(text, font, size) <= maxWidth) {
            return text;
        }
        while (!text.isEmpty() && width(text + "...", font, size) > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return text + "...";
    }

    private static float width(String text, PDType1Font font, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }

    private static float tableWidth() {
        float total = 0;
        for (float width : COLUMN_WIDTHS) {
            total += width;
        }
        return total;
    }

    /** The standard Helvetica font only covers printable ASCII safely. */
    private static String asPdfText(String value) {
        return value == null ? "" : value.replaceAll("[^\\x20-\\x7E]", "?");
    }
}
