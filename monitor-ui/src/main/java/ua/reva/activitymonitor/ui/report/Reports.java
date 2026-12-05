package ua.reva.activitymonitor.ui.report;

import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.ui.report.render.ReportRenderer;

/** Створює звіт потрібного типу з потрібним способом виведення: будь-яка з 4 × 3 комбінацій. */
public final class Reports {

    private Reports() {
    }

    public static <R> Report<R> create(ReportType type, ReportRenderer<R> renderer) {
        return switch (type) {
            case BROWSER_SHARE -> new BrowserShareReport<>(renderer);
            case CPU_BY_HOUR -> new CpuByHourReport<>(renderer);
            case ACTIVE_BY_DAY -> new ActiveTimeByDayReport<>(renderer);
            case APPS -> new AppsReport<>(renderer);
        };
    }
}
