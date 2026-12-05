package ua.reva.activitymonitor.ui.report;

import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.ui.report.render.ChartKind;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/** ФВ-11. Стовпчики: години активної роботи в кожному застосунку. */
public class AppsReport<R> extends Report<R> {

    public AppsReport(ReportRenderer<R> renderer) {
        super(renderer);
    }

    @Override
    protected void describeChart(ReportData data) {
        series("Активний час, год", ChartKind.BAR, data.rows(), 0);
    }
}
