package ua.reva.activitymonitor.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import ua.reva.activitymonitor.common.ApiDefaults;
import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.IdleSource;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.ResourceUsage;
import ua.reva.activitymonitor.service.collector.WindowCollector;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedCollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedEnvironment;
import ua.reva.activitymonitor.service.collector.windows.WindowsCollectorFactory;
import ua.reva.activitymonitor.service.storage.ActivityRepository;
import ua.reva.activitymonitor.service.storage.Database;
import ua.reva.activitymonitor.service.storage.SampleRepository;

/**
 * Точка входу сервісу збору даних.
 *
 * Фабрика збирачів обирається ОДИН раз, далі код працює лише з інтерфейсами (Abstract Factory).
 *
 * Поки що цикл простий: щосекунди облік активності (вікна, простій), кожні 5 секунд знімок
 * ресурсів і вводу. У наступному кроці цей цикл замінить планувальник задач.
 *
 * Параметри запуску:
 *   --simulated          вигадані дані замість Windows
 *   --idle-seconds=N     поріг простою в секундах (за замовчуванням 300 = 5 хв)
 */
public final class ServiceApp {

    private static final int SAMPLE_EVERY_TICKS = 5;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void main(String[] args) throws InterruptedException {
        boolean simulated = Arrays.asList(args).contains("--simulated");
        Duration idleThreshold = Duration.ofSeconds(intArg(args, "--idle-seconds=", 300));

        CollectorFactory factory = simulated
                ? new SimulatedCollectorFactory(new SimulatedEnvironment())
                : new WindowsCollectorFactory();

        ResourceCollector resources = factory.createResourceCollector();
        InputCollector input = factory.createInputCollector();
        WindowCollector windows = factory.createWindowCollector();
        IdleSource idle = factory.createIdleSource();
        Clock clock = factory.createClock();

        Database database = new Database(Database.defaultPath());
        SampleRepository samples = new SampleRepository(database);
        ActivityRepository activity = new ActivityRepository(database);
        activity.closeDanglingRecords();
        ActivityTracker tracker = new ActivityTracker(windows, idle, clock, activity, idleThreshold);

        System.out.println("Activity Monitor service (" + (simulated ? "simulated" : "Windows")
                + "), API will listen on " + ApiDefaults.HOST + ":" + ApiDefaults.PORT);
        System.out.println("Database: " + database.file());
        System.out.println("Idle threshold: " + idleThreshold.toSeconds() + " s");

        input.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            input.stop();
            tracker.stop();
            database.close();
        }));

        long tick = 0;
        while (true) {
            Thread.sleep(1000);
            tracker.tick();
            if (++tick % SAMPLE_EVERY_TICKS == 0) {
                ResourceUsage usage = resources.sample();
                InputCounts counts = input.drainCounts();
                samples.save(clock.instant(), usage, counts);
                printSample(usage, counts, tracker);
            }
        }
    }

    private static void printSample(ResourceUsage usage, InputCounts counts, ActivityTracker tracker) {
        String state = tracker.isIdle()
                ? "IDLE"
                : tracker.currentWindow().map(w -> w.processName()).orElse("(no window)");
        System.out.printf("%s | CPU %5.1f%% | RAM %d MB | keys %d, clicks %d, mouse %d px | %s%n",
                LocalTime.now().format(TIME),
                usage.cpuPercent(), usage.ramUsedMb(),
                counts.keyPresses(), counts.mouseClicks(), counts.mouseDistancePx(),
                state);
    }

    private static int intArg(String[] args, String prefix, int defaultValue) {
        return Arrays.stream(args)
                .filter(a -> a.startsWith(prefix))
                .map(a -> Integer.parseInt(a.substring(prefix.length())))
                .findFirst()
                .orElse(defaultValue);
    }
}
