package ua.reva.activitymonitor.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import ua.reva.activitymonitor.common.ApiDefaults;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.ResourceUsage;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedCollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedEnvironment;
import ua.reva.activitymonitor.service.collector.windows.WindowsCollectorFactory;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;
import ua.reva.activitymonitor.service.scheduler.TaskJournal;
import ua.reva.activitymonitor.service.scheduler.TaskScheduler;
import ua.reva.activitymonitor.service.scheduler.tasks.CleanupOldDataTask;
import ua.reva.activitymonitor.service.scheduler.tasks.CollectSampleTask;
import ua.reva.activitymonitor.service.scheduler.tasks.TrackActivityTask;
import ua.reva.activitymonitor.service.stats.StatisticsService;
import ua.reva.activitymonitor.service.storage.ActivityRepository;
import ua.reva.activitymonitor.service.storage.Database;
import ua.reva.activitymonitor.service.storage.EventReader;
import ua.reva.activitymonitor.service.storage.MaintenanceRepository;
import ua.reva.activitymonitor.service.storage.SampleRepository;

/**
 * Точка входу сервісу збору даних. Тут лише "збирання" системи з частин:
 *  1) обираємо фабрику збирачів (Abstract Factory);
 *  2) відкриваємо базу;
 *  3) створюємо команди і передаємо їх планувальнику (Command).
 *
 * Параметри запуску:
 *   --simulated          вигадані дані замість Windows
 *   --idle-seconds=N     поріг простою в секундах (за замовчуванням 300 = 5 хв)
 */
public final class ServiceApp {

    private static final Duration TRACK_PERIOD = Duration.ofSeconds(1);
    private static final Duration SAMPLE_PERIOD = Duration.ofSeconds(5);
    private static final Duration CLEANUP_PERIOD = Duration.ofDays(1);
    private static final Duration RETENTION = Duration.ofDays(90);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void main(String[] args) {
        boolean simulated = Arrays.asList(args).contains("--simulated");
        Duration idleThreshold = Duration.ofSeconds(intArg(args, "--idle-seconds=", 300));

        CollectorFactory factory = simulated
                ? new SimulatedCollectorFactory(new SimulatedEnvironment())
                : new WindowsCollectorFactory();
        Clock clock = factory.createClock();
        InputCollector input = factory.createInputCollector();

        Database database = new Database(Database.defaultPath());
        ActivityRepository activity = new ActivityRepository(database);
        activity.closeDanglingRecords();

        ActivityTracker tracker = new ActivityTracker(factory.createWindowCollector(),
                factory.createIdleSource(), clock, activity, idleThreshold);
        CollectSampleTask collectSample = new CollectSampleTask(factory.createResourceCollector(),
                input, new SampleRepository(database), clock);

        TaskJournal journal = new TaskJournal();
        TaskScheduler scheduler = new TaskScheduler(journal, clock);

        System.out.println("Activity Monitor service (" + (simulated ? "simulated" : "Windows")
                + "), API will listen on " + ApiDefaults.HOST + ":" + ApiDefaults.PORT);
        System.out.println("Database: " + database.file());
        System.out.println("Idle threshold: " + idleThreshold.toSeconds() + " s");

        // Тимчасово, до появи клієнта: на старті виводимо в консоль усі звіти за останні 7 днів.
        StatisticsService statistics = new StatisticsService(new EventReader(database), clock, ZoneId.systemDefault());
        printReports(statistics);

        input.start();

        scheduler.schedule(new TrackActivityTask(tracker), Duration.ZERO, TRACK_PERIOD);
        scheduler.schedule(collectSample, SAMPLE_PERIOD, SAMPLE_PERIOD);
        scheduler.schedule(new CleanupOldDataTask(new MaintenanceRepository(database), clock, () -> RETENTION),
                Duration.ofSeconds(10), CLEANUP_PERIOD);
        scheduler.schedule(printStatusTask(collectSample, tracker), SAMPLE_PERIOD.plusMillis(500), SAMPLE_PERIOD);

        // Порядок зупинки важливий: спочатку планувальник (щоб жодна команда більше не писала в базу),
        // потім закриваємо сесію/простій і саму базу.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            scheduler.stop();
            input.stop();
            tracker.stop();
            database.close();
            System.out.println("Service stopped");
        }));
    }

    /** Тимчасова команда для консолі: показує поточний стан. Зникне, коли з'явиться клієнт. */
    private static MonitorTask printStatusTask(CollectSampleTask collectSample, ActivityTracker tracker) {
        return new MonitorTask() {
            @Override
            public String name() {
                return "print-status";
            }

            @Override
            public void execute() {
                ResourceUsage usage = collectSample.lastUsage();
                if (usage == null) {
                    return;
                }
                String state = tracker.isIdle()
                        ? "IDLE"
                        : tracker.currentWindow().map(w -> w.processName()).orElse("(no window)");
                System.out.printf("%s | CPU %5.1f%% | RAM %d MB | %s%n",
                        LocalTime.now().format(TIME), usage.cpuPercent(), usage.ramUsedMb(), state);
            }
        };
    }

    private static void printReports(StatisticsService statistics) {
        LocalDate today = LocalDate.now();
        for (ReportType type : ReportType.values()) {
            ReportData report = statistics.build(type, today.minusDays(6), today);
            System.out.println("== " + report.title() + " (" + report.period() + ") ==");
            System.out.println("   " + String.join(" | ", report.columns()));
            report.rows().forEach(row -> System.out.println("   " + row.label() + " | " + row.values()));
            if (report.isEmpty()) {
                System.out.println("   (немає даних)");
            }
        }
    }

    private static int intArg(String[] args, String prefix, int defaultValue) {
        return Arrays.stream(args)
                .filter(a -> a.startsWith(prefix))
                .map(a -> Integer.parseInt(a.substring(prefix.length())))
                .findFirst()
                .orElse(defaultValue);
    }
}
