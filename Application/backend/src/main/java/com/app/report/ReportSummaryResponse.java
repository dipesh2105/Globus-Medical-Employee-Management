package com.app.report;

import java.util.Map;

/**
 * Report summary for a date range.
 *
 * @param byMonth records created per month, keyed "yyyy-MM" in chronological order
 */
public record ReportSummaryResponse(
        long total, Map<String, Long> byStatus, Map<String, Long> byDepartment, Map<String, Long> byMonth) {
}
