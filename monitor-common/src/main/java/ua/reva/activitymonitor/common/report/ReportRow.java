package ua.reva.activitymonitor.common.report;

import java.util.List;

/**
 * Рядок звіту: підпис (година, день, застосунок) і числові значення для кожного стовпця.
 * Значення може бути null, якщо для цього стовпця воно не має сенсу.
 */
public record ReportRow(String label, List<Double> values) {
}
