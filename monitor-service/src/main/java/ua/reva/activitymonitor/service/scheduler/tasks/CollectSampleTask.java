package ua.reva.activitymonitor.service.scheduler.tasks;

import java.time.Clock;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.ResourceUsage;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;
import ua.reva.activitymonitor.service.storage.SampleRepository;

/**
 * Команда: знімок ресурсів і лічильників вводу із записом у базу. Виконується з інтервалом збору.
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

    private InputCounts pendingCounts;
    private ResourceUsage lastUsage;

    public CollectSampleTask(ResourceCollector resources, InputCollector input,
                             SampleRepository samples, Clock clock) {
        this.resources = resources;
        this.input = input;
        this.samples = samples;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "collect-sample";
    }

    @Override
    public void execute() {
        if (pendingCounts == null) {
            pendingCounts = input.drainCounts();
            lastUsage = resources.sample();
        }
        samples.save(clock.instant(), lastUsage, pendingCounts);
        pendingCounts = null; // успішно записано
    }

    /** Останній знімок ресурсів (для показу поточного стану в клієнті). */
    public ResourceUsage lastUsage() {
        return lastUsage;
    }
}
