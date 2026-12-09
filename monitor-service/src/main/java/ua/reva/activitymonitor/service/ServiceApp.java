package ua.reva.activitymonitor.service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.Arrays;
import ua.reva.activitymonitor.common.AppConfig;
import ua.reva.activitymonitor.common.ApiDefaults;
import ua.reva.activitymonitor.common.api.SettingsDto;
import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.api.ApiServer;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedCollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedEnvironment;
import ua.reva.activitymonitor.service.collector.windows.WindowsCollectorFactory;
import ua.reva.activitymonitor.service.config.ServiceSettings;
import ua.reva.activitymonitor.service.scheduler.TaskJournal;
import ua.reva.activitymonitor.service.scheduler.TaskScheduler;
import ua.reva.activitymonitor.service.scheduler.tasks.CleanupOldDataTask;
import ua.reva.activitymonitor.service.scheduler.tasks.CollectSampleTask;
import ua.reva.activitymonitor.service.scheduler.tasks.TrackActivityTask;
import ua.reva.activitymonitor.service.scheduler.tasks.UpdateSettingsTask;
import ua.reva.activitymonitor.service.stats.StatisticsService;
import ua.reva.activitymonitor.service.storage.ActivityRepository;
import ua.reva.activitymonitor.service.storage.Database;
import ua.reva.activitymonitor.service.storage.EventReader;
import ua.reva.activitymonitor.service.storage.MaintenanceRepository;
import ua.reva.activitymonitor.service.storage.SampleRepository;
import ua.reva.activitymonitor.service.storage.SettingsRepository;

/**
 * Точка входу сервісу збору даних. Тут лише "збирання" системи з частин:
 *  1) обираємо фабрику збирачів (Abstract Factory);
 *  2) відкриваємо базу і читаємо налаштування;
 *  3) створюємо команди і передаємо їх планувальнику (Command);
 *  4) запускаємо локальний API для клієнта (SOA).
 *
 * Параметри запуску:
 *   --simulated          вигадані дані замість Windows
 *   --idle-seconds=N     тимчасово задати поріг простою в секундах (для демонстрації)
 */
public final class ServiceApp {

    private static final Duration TICK = Duration.ofSeconds(1);
    private static final Duration CLEANUP_PERIOD = Duration.ofDays(1);
    private static final long MAX_LOG_BYTES = 5L * 1024 * 1024;

    public static void main(String[] args) throws IOException {
        // Встановлений сервіс працює без вікна консолі, тож усе, що він виводить, пишемо в журнал.
        if (System.getProperty("jpackage.app-path") != null) {
            redirectOutputToLog();
        }
        // Другий екземпляр сервісу (наприклад, з автозавантаження і з клієнта одночасно) не повинен
        // нічого відкривати: він би закрив незавершені записи першого і дублював підрахунок.
        AppConfig config = AppConfig.load();
        if (!portIsFree(config.apiPort())) {
            alreadyRunning(config.apiPort());
        }
        boolean simulated = Arrays.asList(args).contains("--simulated");

        CollectorFactory factory = simulated
                ? new SimulatedCollectorFactory(new SimulatedEnvironment())
                : new WindowsCollectorFactory();
        Clock clock = factory.createClock();
        ZoneId zone = ZoneId.systemDefault();
        InputCollector input = factory.createInputCollector();

        Database database = new Database(Database.defaultPath());
        SettingsRepository settingsRepository = new SettingsRepository(database);
        ServiceSettings settings = new ServiceSettings(settingsRepository.load());
        ActivityRepository activity = new ActivityRepository(database);
        activity.closeDanglingRecords();

        Duration idleThreshold = idleOverride(args) != null ? idleOverride(args) : settings.idleThreshold();
        ActivityTracker tracker = new ActivityTracker(factory.createWindowCollector(),
                factory.createIdleSource(), clock, activity, idleThreshold);
        CollectSampleTask collectSample = new CollectSampleTask(factory.createResourceCollector(),
                input, new SampleRepository(database), clock, settings::sampleInterval);

        TaskJournal journal = new TaskJournal();
        TaskScheduler scheduler = new TaskScheduler(journal, clock);

        ApiServer api;
        try {
            api = new ApiServer(config.apiPort(), new ApiServer.Dependencies(
                    tracker, collectSample, new EventReader(database),
                    new StatisticsService(new EventReader(database), clock, zone),
                    settings, scheduler, journal,
                    newSettings -> new UpdateSettingsTask(newSettings, settings, settingsRepository, tracker),
                    clock, zone));
        } catch (BindException e) {
            // Порт зайнятий: найімовірніше, сервіс уже запущено (наприклад, з автозавантаження).
            database.close();
            scheduler.stop();
            alreadyRunning(config.apiPort());
            return;
        }

        System.out.println("Activity Monitor service (" + (simulated ? "simulated" : "Windows") + ")");
        System.out.println("API: http://" + ApiDefaults.HOST + ":" + api.port() + "/api/status");
        System.out.println("Database: " + database.file());
        System.out.println("Settings: " + settings.get() + ", idle threshold now " + idleThreshold.toSeconds() + " s");

        input.start();
        scheduler.schedule(new TrackActivityTask(tracker), Duration.ZERO, TICK);
        scheduler.schedule(collectSample, TICK, TICK);
        scheduler.schedule(new CleanupOldDataTask(new MaintenanceRepository(database), clock, settings::retention),
                Duration.ofSeconds(10), CLEANUP_PERIOD);
        api.start();

        // Порядок зупинки важливий: спочатку API і планувальник (щоб ніхто більше не писав у базу),
        // потім закриваємо сесію/простій і саму базу.
        ApiServer startedApi = api;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            startedApi.stop();
            scheduler.stop();
            input.stop();
            tracker.stop();
            database.close();
            System.out.println("Service stopped");
        }));
    }

    private static boolean portIsFree(int port) {
        try (ServerSocket socket = new ServerSocket(port, 1, InetAddress.getLoopbackAddress())) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Завершує процес повністю: інакше фонові потоки бібліотек могли б тримати його в пам'яті. */
    private static void alreadyRunning(int port) {
        System.err.println("Port " + port + " is busy: the service is probably already running.");
        System.exit(0);
    }

    /**
     * Перенаправляє System.out і System.err у файл service.log у папці даних програми.
     * Якщо журнал перевищив 5 МБ, він починається заново, щоб не займати місце безкінечно.
     */
    private static void redirectOutputToLog() throws IOException {
        Path log = AppConfig.dataDirectory().resolve("service.log");
        Files.createDirectories(log.getParent());
        boolean append = !Files.exists(log) || Files.size(log) < MAX_LOG_BYTES;
        PrintStream stream = new PrintStream(new FileOutputStream(log.toFile(), append), true, StandardCharsets.UTF_8);
        System.setOut(stream);
        System.setErr(stream);
        System.out.println("---- service started at " + java.time.LocalDateTime.now() + " ----");
    }

    private static Duration idleOverride(String[] args) {
        return Arrays.stream(args)
                .filter(a -> a.startsWith("--idle-seconds="))
                .map(a -> Duration.ofSeconds(Integer.parseInt(a.substring("--idle-seconds=".length()))))
                .findFirst()
                .orElse(null);
    }
}
