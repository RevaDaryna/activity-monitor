package ua.reva.activitymonitor.ui.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.ui.report.render.ChartKind;
import ua.reva.activitymonitor.ui.report.render.CsvRenderer;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/**
 * Перевірка Bridge без JavaFX: той самий звіт із різними способами виведення.
 */
class ReportBridgeTest {

    private static final ReportData BROWSER = new ReportData(ReportType.BROWSER_SHARE, "Частка", "01.12.2026 – 05.12.2026",
            List.of("Категорія", "Години", "Частка активного часу, %"),
            List.of(new ReportRow("Веб-браузери", List.of(1.5, 25.0)),
                    new ReportRow("Інші застосунки", List.of(4.5, 75.0)),
                    new ReportRow("Простій (не входить у частку)", Arrays.asList(0.75, null))));

    /** Renderer, що просто записує, які операції викликав звіт. */
    private static final class RecordingRenderer implements ReportRenderer<List<String>> {
        private final List<String> calls = new ArrayList<>();

        @Override
        public void begin(String title, String period, List<String> columns) {
            calls.add("begin " + columns.size());
        }

        @Override
        public void row(String label, List<Double> values) {
            calls.add("row " + label);
        }

        @Override
        public void series(String name, ChartKind kind, List<String> labels, List<Double> values) {
            calls.add("series " + kind + " " + labels + " " + values);
        }

        @Override
        public List<String> end() {
            return calls;
        }
    }

    @Test
    void browserReportPutsAllRowsInTableButOnlyActiveTimeOnPieChart() {
        List<String> calls = Reports.create(ReportType.BROWSER_SHARE, new RecordingRenderer()).render(BROWSER);

        assertEquals(List.of(
                "begin 3",
                "row Веб-браузери",
                "row Інші застосунки",
                "row Простій (не входить у частку)",
                "series PIE [Веб-браузери, Інші застосунки] [1.5, 4.5]"), calls);
    }

    @Test
    void sameReportCanBeExportedToCsv() {
        String csv = Reports.create(ReportType.BROWSER_SHARE, new CsvRenderer()).render(BROWSER);

        assertEquals("Категорія;Години;Частка активного часу, %\r\n"
                + "Веб-браузери;1,5;25\r\n"
                + "Інші застосунки;4,5;75\r\n"
                + "Простій (не входить у частку);0,75;\r\n", csv);
    }

    @Test
    void activeByDayReportHasTwoStackedSeries() {
        ReportData data = new ReportData(ReportType.ACTIVE_BY_DAY, "Дні", "-",
                List.of("День", "Активний час, год", "Простій, год"),
                List.of(new ReportRow("01.12.2026", List.of(6.0, 1.0))));

        List<String> calls = Reports.create(ReportType.ACTIVE_BY_DAY, new RecordingRenderer()).render(data);

        assertEquals("series STACKED_BAR [01.12.2026] [6.0]", calls.get(2));
        assertEquals("series STACKED_BAR [01.12.2026] [1.0]", calls.get(3));
    }

    @Test
    void csvFormatsNumbersAndQuotesTextWithSeparator() {
        assertEquals("2,99", CsvRenderer.format(2.99));
        assertEquals("3", CsvRenderer.format(3.0));

        ReportData data = new ReportData(ReportType.APPS, "t", "p", List.of("Застосунок", "Години"),
                List.of(new ReportRow("a;b", List.of(1.0))));
        String csv = Reports.create(ReportType.APPS, new CsvRenderer()).render(data);
        assertEquals("Застосунок;Години\r\n\"a;b\";1\r\n", csv);
    }
}
