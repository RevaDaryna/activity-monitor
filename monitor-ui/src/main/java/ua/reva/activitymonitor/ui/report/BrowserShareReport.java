package ua.reva.activitymonitor.ui.report;

import java.util.List;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.ui.report.render.ChartKind;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/**
 * ФВ-8. Кругова діаграма: браузери і інші застосунки (частки активного часу).
 * Рядок "Простій" показується в таблиці й CSV, але не на діаграмі: він не входить в активний час.
 */
public class BrowserShareReport<R> extends Report<R> {

    public BrowserShareReport(ReportRenderer<R> renderer) {
        super(renderer);
    }

    @Override
    protected void describeChart(ReportData data) {
        List<ReportRow> activeRows = data.rows().stream()
                .filter(row -> row.values().get(1) != null) // рядок простою має порожню частку
                .toList();
        series("Активний час, год", ChartKind.PIE, activeRows, 0);
    }
}
