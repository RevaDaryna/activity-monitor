package ua.reva.activitymonitor.service.scheduler.tasks;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.ResourceUsage;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;
import ua.reva.activitymonitor.service.storage.SampleRepository;

/**
 * Команда: знімок ресурсів і лічильників вводу із записом у базу.
 *
 * Планувальник викликає команду щосекунди, а вона сама перевіряє, чи минув інтервал збору.
 * Тому новий інтервал із налаштувань діє одразу, без перепланування і без перезапуску (ФВ-7).
 *
 * Лічильники забираються з InputCollector ПЕРЕД записом. Якщо запис не вдасться
 * і планувальник повторить команду, другий drainCounts() поверне вже нулі, тому
 * лічильники зберігаються в полі і перевикористовуються під час повтору.
 */
public class CollectSampleTask implements MonitorTask {

    private final ResourceCollector resources;
    private final InputCollector input;
    private final SampleRepository samples;
    private final Clock clock;
    private final Supplier<Duration> interval;

    private InputCounts pendingCounts;
    private Instant lastSampleAt;
    /** volatile: пишеться в потоці планувальника, читається в потоці API. */
    private volatile ResourceUsage lastUsage;

    public CollectSampleTask(ResourceCollector resources, InputCollector input,
                             SampleRepository samples, Clock clock, Supplier<Duration> interval) {
        this.resources = resources;
        this.input = input;
        this.samples = samples;
        this.clock = clock;
        this.interval = interval;
        this.lastSampleAt = clock.instant();
    }

    @Override
    public String name() {
        return "collect-sample";
    }

    @Override
    public void execute() {
        Instant now = clock.instant();
        if (pendingCounts == null) {
            if (Duration.between(lastSampleAt, now).compareTo(interval.get()) < 0) {
                return; // інтервал ще не минув
            }
            pendingCounts = input.drainCounts();
            lastUsage = resources.sample();
            lastSampleAt = now;
        }
        samples.save(now, lastUsage, pendingCounts);
        pendingCounts = null; // успішно записано
    }

    /** Останній знімок ресурсів (для показу поточного стану в клієнті). */
    public ResourceUsage lastUsage() {
        return lastUsage;
    }
}
