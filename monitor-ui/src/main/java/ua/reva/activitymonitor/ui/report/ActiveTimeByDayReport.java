package ua.reva.activitymonitor.ui.report;

import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.ui.report.render.ChartKind;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/** ФВ-10. Складені стовпчики: активний час і простій для кожного дня (простій показано окремо). */
public class ActiveTimeByDayReport<R> extends Report<R> {

    public ActiveTimeByDayReport(ReportRenderer<R> renderer) {
        super(renderer);
    }

    @Override
    protected void describeChart(ReportData data) {
        series("Активний час, год", ChartKind.STACKED_BAR, data.rows(), 0);
        series("Простій, год", ChartKind.STACKED_BAR, data.rows(), 1);
    }
}
