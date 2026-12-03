package ua.reva.activitymonitor.service.stats;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.stats.visitor.ActiveTimeByDayVisitor;
import ua.reva.activitymonitor.service.stats.visitor.AppUsageVisitor;
import ua.reva.activitymonitor.service.stats.visitor.BrowserShareVisitor;
import ua.reva.activitymonitor.service.stats.visitor.CpuByHourVisitor;
import ua.reva.activitymonitor.service.stats.visitor.StatisticVisitor;
import ua.reva.activitymonitor.service.storage.EventReader;

/**
 * Будує звіти: обирає відвідувача для типу звіту, проводить його по всіх подіях періоду
 * і повертає результат. Сам нічого не рахує: уся логіка обчислень у відвідувачах.
 */
public class StatisticsService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final EventReader reader;
    private final Clock clock;
    private final ZoneId zone;

    public StatisticsService(EventReader reader, Clock clock, ZoneId zone) {
        this.reader = reader;
        this.clock = clock;
        this.zone = zone;
    }

    /** Звіт за дні з fromDay по toDay включно (місцевий час). */
    public ReportData build(ReportType type, LocalDate fromDay, LocalDate toDay) {
        if (toDay.isBefore(fromDay)) {
            throw new IllegalArgumentException("End date is before start date");
        }
        Instant from = fromDay.atStartOfDay(zone).toInstant();
        Instant to = toDay.plusDays(1).atStartOfDay(zone).toInstant();

        StatisticVisitor visitor = createVisitor(type);
        reader.forEachEvent(from, to, clock.instant(), visitor.requiredKinds(), event -> event.accept(visitor));

        String period = fromDay.format(DAY) + " – " + toDay.format(DAY);
        return visitor.toReport(period);
    }

    private StatisticVisitor createVisitor(ReportType type) {
        return switch (type) {
            case BROWSER_SHARE -> new BrowserShareVisitor();
            case CPU_BY_HOUR -> new CpuByHourVisitor(zone);
            case ACTIVE_BY_DAY -> new ActiveTimeByDayVisitor(zone);
            case APPS -> new AppUsageVisitor();
        };
    }
}
