package ua.reva.activitymonitor.service.stats.visitor;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.IdlePeriodEvent;
import ua.reva.activitymonitor.service.stats.event.WindowSessionEvent;

/**
 * ФВ-10: активний час і час простою для кожного дня.
 * Сесії, що переходять через північ, діляться між двома днями.
 */
public class ActiveTimeByDayVisitor implements StatisticVisitor {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ZoneId zone;
    private final Map<LocalDate, Duration> active = new TreeMap<>();
    private final Map<LocalDate, Duration> idle = new TreeMap<>();

    public ActiveTimeByDayVisitor(ZoneId zone) {
        this.zone = zone;
    }

    @Override
    public Set<EventKind> requiredKinds() {
        return Set.of(EventKind.WINDOW_SESSION, EventKind.IDLE_PERIOD);
    }

    @Override
    public void visit(WindowSessionEvent event) {
        Durations.splitByDay(event.start(), event.end(), zone)
                .forEach((day, duration) -> active.merge(day, duration, Duration::plus));
    }

    @Override
    public void visit(IdlePeriodEvent event) {
        Durations.splitByDay(event.start(), event.end(), zone)
                .forEach((day, duration) -> idle.merge(day, duration, Duration::plus));
    }

    @Override
    public ReportData toReport(String period) {
        TreeMap<LocalDate, Boolean> days = new TreeMap<>();
        active.keySet().forEach(day -> days.put(day, true));
        idle.keySet().forEach(day -> days.put(day, true));

        List<ReportRow> rows = new ArrayList<>();
        for (LocalDate day : days.keySet()) {
            rows.add(new ReportRow(day.format(DAY), List.of(
                    Durations.hours(active.getOrDefault(day, Duration.ZERO)),
                    Durations.hours(idle.getOrDefault(day, Duration.ZERO)))));
        }
        return new ReportData(ReportType.ACTIVE_BY_DAY, ReportType.ACTIVE_BY_DAY.title(), period,
                List.of("День", "Активний час, год", "Простій, год"), rows);
    }
}
