package ua.reva.activitymonitor.ui.report.render;

import java.util.List;
import java.util.Locale;

/**
 * Виведення звіту в текст CSV (ФВ-13).
 *
 * Роздільник ";" і десяткова кома - так файл без додаткових налаштувань правильно відкриває
 * Excel з українськими регіональними параметрами. Серії для графіка тут не потрібні: їх ігноруємо.
 */
public class CsvRenderer implements ReportRenderer<String> {

    private static final String SEPARATOR = ";";
    private static final String NEWLINE = "\r\n";

    private final StringBuilder csv = new StringBuilder();

    @Override
    public void begin(String title, String period, List<String> columns) {
        line(columns.stream().map(CsvRenderer::quote).toList());
    }

    @Override
    public void row(String label, List<Double> values) {
        StringBuilder row = new StringBuilder(quote(label));
        for (Double value : values) {
            row.append(SEPARATOR).append(value == null ? "" : format(value));
        }
        csv.append(row).append(NEWLINE);
    }

    @Override
    public void series(String name, ChartKind kind, List<String> labels, List<Double> values) {
        // CSV містить усі дані в рядках; окремі серії для графіка не потрібні.
    }

    @Override
    public String end() {
        return csv.toString();
    }

    private void line(List<String> cells) {
        csv.append(String.join(SEPARATOR, cells)).append(NEWLINE);
    }

    /** Ціле число - без дробової частини, інакше до двох знаків після коми. */
    public static String format(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "").replace('.', ',');
    }

    /** Береже текст у лапках, якщо в ньому є роздільник, лапки чи перенесення рядка. */
    static String quote(String text) {
        if (text.contains(SEPARATOR) || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
