package ua.reva.activitymonitor.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import ua.reva.activitymonitor.common.ApiDefaults;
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
import ua.reva.activitymonitor.service.storage.Database;
import ua.reva.activitymonitor.service.storage.SampleRepository;

/**
 * Точка входу сервісу збору даних.
 *
 * Тут видно головну перевагу Abstract Factory: фабрика обирається ОДИН раз,
 * а весь подальший код працює з інтерфейсами і не знає, звідки беруться дані.
 *
 * Поки що сервіс кожні 5 секунд зберігає знімок у базу SQLite і виводить його в консоль.
 * Планувальник, облік сесій вікон, простою та API з'являться в наступних кроках.
 */
public final class ServiceApp {

    private static final Duration SAMPLE_INTERVAL = Duration.ofSeconds(5);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void main(String[] args) throws InterruptedException {
        boolean simulated = Arrays.asList(args).contains("--simulated");
        CollectorFactory factory = simulated
                ? new SimulatedCollectorFactory(new SimulatedEnvironment())
                : new WindowsCollectorFactory();

        System.out.println("Activity Monitor service (" + (simulated ? "simulated" : "Windows")
                + "), API will listen on " + ApiDefaults.HOST + ":" + ApiDefaults.PORT);

        ResourceCollector resources = factory.createResourceCollector();
        InputCollector input = factory.createInputCollector();
        WindowCollector windows = factory.createWindowCollector();
        IdleSource idle = factory.createIdleSource();

        Database database = new Database(Database.defaultPath());
        SampleRepository samples = new SampleRepository(database);
        System.out.println("Database: " + database.file());

        input.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            input.stop();
            database.close();
        }));

        while (true) {
            Thread.sleep(SAMPLE_INTERVAL.toMillis());
            ResourceUsage usage = resources.sample();
            InputCounts counts = input.drainCounts();
            samples.save(Instant.now(), usage, counts);
            printSample(usage, counts, windows, idle);
        }
    }

    private static void printSample(ResourceUsage usage, InputCounts counts,
                                    WindowCollector windows, IdleSource idle) {
        String active = windows.activeWindow()
                .map(w -> w.processName() + " - " + w.title())
                .orElse("(none)");
        System.out.printf("%s | CPU %5.1f%% | RAM %d MB (%.1f%%) | keys %d, clicks %d, mouse %d px"
                        + " | idle %d s | windows %d | %s%n",
                LocalTime.now().format(TIME),
                usage.cpuPercent(), usage.ramUsedMb(), usage.ramPercent(),
                counts.keyPresses(), counts.mouseClicks(), counts.mouseDistancePx(),
                idle.timeSinceLastInput().toSeconds(),
                windows.topLevelWindows().size(),
                active);
    }
}
