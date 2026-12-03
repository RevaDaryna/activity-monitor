package ua.reva.activitymonitor.service.stats.visitor;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.IdlePeriodEvent;
import ua.reva.activitymonitor.service.stats.event.WindowSessionEvent;

/**
 * ФВ-8: частка активного часу у веб-браузерах.
 * Частка рахується від АКТИВНОГО часу; простій показано окремим рядком і в частку не входить.
 */
public class BrowserShareVisitor implements StatisticVisitor {

    private Duration browser = Duration.ZERO;
    private Duration other = Duration.ZERO;
    private Duration idle = Duration.ZERO;

    @Override
    public Set<EventKind> requiredKinds() {
        return Set.of(EventKind.WINDOW_SESSION, EventKind.IDLE_PERIOD);
    }

    @Override
    public void visit(WindowSessionEvent event) {
        if (event.browser()) {
            browser = browser.plus(event.duration());
        } else {
            other = other.plus(event.duration());
        }
    }

    @Override
    public void visit(IdlePeriodEvent event) {
        idle = idle.plus(event.duration());
    }

    @Override
    public ReportData toReport(String period) {
        Duration active = browser.plus(other);
        List<ReportRow> rows = active.isZero() && idle.isZero()
                ? List.of()
                : List.of(
                        new ReportRow("Веб-браузери", List.of(
                                Durations.hours(browser), Durations.percent(browser, active))),
                        new ReportRow("Інші застосунки", List.of(
                                Durations.hours(other), Durations.percent(other, active))),
                        new ReportRow("Простій (не входить у частку)", Arrays.asList(
                                Durations.hours(idle), null)));
        return new ReportData(ReportType.BROWSER_SHARE, ReportType.BROWSER_SHARE.title(), period,
                List.of("Категорія", "Години", "Частка активного часу, %"), rows);
    }
}
