package ua.reva.activitymonitor.ui.report;

import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.ui.report.render.ChartKind;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/** ФВ-9. Лінійний графік: середнє завантаження CPU для кожної години доби. */
public class CpuByHourReport<R> extends Report<R> {

    public CpuByHourReport(ReportRenderer<R> renderer) {
        super(renderer);
    }

    @Override
    protected void describeChart(ReportData data) {
        series("Середнє завантаження CPU, %", ChartKind.LINE, data.rows(), 0);
    }
}
