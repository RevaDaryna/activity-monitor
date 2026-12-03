package ua.reva.activitymonitor.service.scheduler.tasks;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;
import ua.reva.activitymonitor.service.storage.MaintenanceRepository;

/** Команда: видалення даних, старших за термін зберігання (ФВ-15). Виконується раз на добу. */
public class CleanupOldDataTask implements MonitorTask {

    private final MaintenanceRepository maintenance;
    private final Clock clock;
    private final Supplier<Duration> retention;

    /**
     * @param retention термін зберігання. Supplier, а не значення: якщо користувач змінить
     *                  налаштування, наступне очищення візьме вже нове значення.
     */
    public CleanupOldDataTask(MaintenanceRepository maintenance, Clock clock, Supplier<Duration> retention) {
        this.maintenance = maintenance;
        this.clock = clock;
        this.retention = retention;
    }

    @Override
    public String name() {
        return "cleanup-old-data";
    }

    @Override
    public void execute() {
        Instant cutoff = clock.instant().minus(retention.get());
        int deleted = maintenance.deleteOlderThan(cutoff);
        System.out.println("[cleanup] deleted " + deleted + " row(s) older than " + cutoff);
    }
}
