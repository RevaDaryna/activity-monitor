package ua.reva.activitymonitor.ui.report;

import java.util.List;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.ui.report.render.ChartKind;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/**
 * Звіт - "абстракція" в патерні Bridge.
 *
 * Звіт вирішує, ЩО показати: усі рядки даних і які з них іти на графік і в якому вигляді.
 * ЯК це буде показано (графік, таблиця, CSV), вирішує renderer, отриманий у конструкторі.
 * Поле renderer і є "мостом" між двома ієрархіями: їх можна розширювати незалежно.
 *
 * @param <R> тип результату, який повертає renderer
 */
public abstract class Report<R> {

    protected final ReportRenderer<R> renderer;

    protected Report(ReportRenderer<R> renderer) {
        this.renderer = renderer;
    }

    /** Будує представлення звіту: спільна частина для всіх типів звітів. */
    public R render(ReportData data) {
        renderer.begin(data.title(), data.period(), data.columns());
        for (ReportRow row : data.rows()) {
            renderer.row(row.label(), row.values());
        }
        describeChart(data);
        return renderer.end();
    }

    /** Кожен тип звіту сам вирішує, які дані показати на графіку і якого він виду. */
    protected abstract void describeChart(ReportData data);

    // ---------- Допоміжні методи для підкласів ----------

    protected static List<String> labels(List<ReportRow> rows) {
        return rows.stream().map(ReportRow::label).toList();
    }

    /** Значення одного стовпця (0 - перший стовпець після підпису). */
    protected static List<Double> column(List<ReportRow> rows, int index) {
        return rows.stream().map(row -> row.values().get(index)).toList();
    }

    protected void series(String name, ChartKind kind, List<ReportRow> rows, int column) {
        renderer.series(name, kind, labels(rows), column(rows, column));
    }
}
