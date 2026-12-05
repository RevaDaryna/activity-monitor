package ua.reva.activitymonitor.service.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.service.stats.event.ActivityEvent;
import ua.reva.activitymonitor.service.stats.event.IdlePeriodEvent;
import ua.reva.activitymonitor.service.stats.event.InputSampleEvent;
import ua.reva.activitymonitor.service.stats.event.ResourceSampleEvent;
import ua.reva.activitymonitor.service.stats.event.WindowSessionEvent;
import ua.reva.activitymonitor.service.stats.visitor.ActiveTimeByDayVisitor;
import ua.reva.activitymonitor.service.stats.visitor.AppUsageVisitor;
import ua.reva.activitymonitor.service.stats.visitor.BrowserShareVisitor;
import ua.reva.activitymonitor.service.stats.visitor.CpuByHourVisitor;
import ua.reva.activitymonitor.service.stats.visitor.StatisticVisitor;

/**
 * Перевірка статистик на заздалегідь підготовлених подіях, без бази даних.
 * Час у UTC, тому зона для статистик теж UTC.
 */
class StatisticVisitorsTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    /** Один і той самий набір подій для всіх статистик: різні типи вперемішку. */
    private static final List<ActivityEvent> EVENTS = List.of(
            session("chrome.exe", true, "2026-12-01T09:00:00Z", "2026-12-01T10:00:00Z"),   // 1 год браузер
            session("code.exe", false, "2026-12-01T10:00:00Z", "2026-12-01T13:00:00Z"),    // 3 год редактор
            new IdlePeriodEvent(at("2026-12-01T13:00:00Z"), at("2026-12-01T13:30:00Z")),  // 0,5 год простій
            session("code.exe", false, "2026-12-01T23:30:00Z", "2026-12-02T00:30:00Z"),    // через північ
            new ResourceSampleEvent(at("2026-12-01T09:00:05Z"), 10, 4000, 25),
            new ResourceSampleEvent(at("2026-12-01T09:30:00Z"), 30, 4000, 25),
            new ResourceSampleEvent(at("2026-12-02T09:10:00Z"), 50, 4000, 25),
            new ResourceSampleEvent(at("2026-12-01T14:00:00Z"), 80, 4000, 25),
            new InputSampleEvent(at("2026-12-01T09:00:05Z"), 12, 3, 500));

    @Test
    void browserShareIsCalculatedFromActiveTimeOnly() {
        ReportData report = run(new BrowserShareVisitor());

        // активний час = 1 + 3 + 1 = 5 год, з них браузер 1 год = 20 %
        assertEquals(List.of(1.0, 20.0), row(report, "Веб-браузери").values());
        assertEquals(List.of(4.0, 80.0), row(report, "Інші застосунки").values());
        assertEquals(0.5, row(report, "Простій (не входить у частку)").values().get(0));
    }

    @Test
    void cpuIsAveragedPerHourOfDay() {
        ReportData report = run(new CpuByHourVisitor(UTC));

        // о 9-й годині три знімки з двох різних днів: (10 + 30 + 50) / 3 = 30
        assertEquals(List.of(30.0, 3.0), row(report, "09:00").values());
        assertEquals(List.of(80.0, 1.0), row(report, "14:00").values());
        assertEquals(2, report.rows().size()); // години без знімків не показуються
    }

    @Test
    void sessionCrossingMidnightIsSplitBetweenDays() {
        ReportData report = run(new ActiveTimeByDayVisitor(UTC));

        // 01.12: 1 + 3 + 0,5 (до півночі) = 4,5 год активно, 0,5 год простою
        assertEquals(List.of(4.5, 0.5), row(report, "01.12.2026").values());
        // 02.12: 0,5 год після півночі
        assertEquals(List.of(0.5, 0.0), row(report, "02.12.2026").values());
    }

    @Test
    void appsAreSortedByActiveTime() {
        ReportData report = run(new AppUsageVisitor());

        assertEquals("code.exe", report.rows().get(0).label());
        assertEquals(List.of(4.0, 80.0), report.rows().get(0).values());
        assertEquals("chrome.exe", report.rows().get(1).label());
    }

    @Test
    void emptyPeriodGivesEmptyReport() {
        assertTrue(new BrowserShareVisitor().toReport("-").rows().isEmpty());
        assertTrue(new CpuByHourVisitor(UTC).toReport("-").rows().isEmpty());
    }

    // ---------- Допоміжні методи ----------

    /** Проводить відвідувача по всіх подіях: саме так це робить StatisticsService. */
    private static ReportData run(StatisticVisitor visitor) {
        EVENTS.forEach(event -> event.accept(visitor));
        return visitor.toReport("test");
    }

    private static ReportRow row(ReportData report, String label) {
        return report.rows().stream().filter(r -> r.label().equals(label)).findFirst().orElseThrow();
    }

    private static WindowSessionEvent session(String app, boolean browser, String start, String end) {
        return new WindowSessionEvent(app, browser, app, at(start), at(end));
    }

    private static Instant at(String iso) {
        return Instant.parse(iso);
    }
}
