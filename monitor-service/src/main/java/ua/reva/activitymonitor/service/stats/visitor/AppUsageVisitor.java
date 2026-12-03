package ua.reva.activitymonitor.service.stats.visitor;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.WindowSessionEvent;

/** ФВ-11: застосунки, відсортовані за активним часом (перші 15). */
public class AppUsageVisitor implements StatisticVisitor {

    private static final int TOP = 15;

    private final Map<String, Duration> byApp = new HashMap<>();
    private Duration total = Duration.ZERO;

    @Override
    public Set<EventKind> requiredKinds() {
        return Set.of(EventKind.WINDOW_SESSION);
    }

    @Override
    public void visit(WindowSessionEvent event) {
        byApp.merge(event.processName(), event.duration(), Duration::plus);
        total = total.plus(event.duration());
    }

    @Override
    public ReportData toReport(String period) {
        List<ReportRow> rows = byApp.entrySet().stream()
                .sorted(Map.Entry.<String, Duration>comparingByValue().reversed())
                .limit(TOP)
                .map(e -> new ReportRow(e.getKey(), List.of(
                        Durations.hours(e.getValue()), Durations.percent(e.getValue(), total))))
                .toList();
        return new ReportData(ReportType.APPS, ReportType.APPS.title(), period,
                List.of("Застосунок", "Години", "Частка активного часу, %"), rows);
    }
}
