package ua.reva.activitymonitor.service.scheduler;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Планувальник команд (Invoker у патерні Command).
 *
 * Усі команди виконуються в одному потоці. Саме тут відбувається весь запис
 * у базу, тож дві команди ніколи не пишуть одночасно, і конфліктів запису SQLite немає.
 * Запити з клієнта (через API) теж не пишуть у базу самі, а ставлять сюди команду.
 *
 * Для кожної команди планувальник:
 *  - повторює виконання до MAX_ATTEMPTS разів, якщо виникла помилка
 *    (наприклад, базу тимчасово заблокувала інша програма);
 *  - записує результат у журнал.
 */
public class TaskScheduler {

    static final int MAX_ATTEMPTS = 3;
    private static final Duration RETRY_DELAY = Duration.ofMillis(200);

    private final ScheduledExecutorService executor;
    private final TaskJournal journal;
    private final Clock clock;

    public TaskScheduler(TaskJournal journal, Clock clock) {
        this.journal = journal;
        this.clock = clock;
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "task-scheduler");
            thread.setDaemon(false); // потік тримає сервіс запущеним
            return thread;
        });
    }

    /** Виконувати команду періодично: вперше через initialDelay, далі кожні period. */
    public void schedule(MonitorTask task, Duration initialDelay, Duration period) {
        executor.scheduleAtFixedRate(() -> run(task),
                initialDelay.toMillis(), period.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Виконати команду один раз, щойно звільниться потік (для запитів з клієнта). */
    public void submit(MonitorTask task) {
        executor.execute(() -> run(task));
    }

    /**
     * Виконує команду з повторами і записом у журнал.
     * Ніколи не кидає виняток назовні: інакше ScheduledExecutorService
     * мовчки скасував би всі наступні запуски цієї задачі.
     */
    void run(MonitorTask task) {
        Instant started = clock.instant();
        long startNanos = System.nanoTime();
        String lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                task.execute();
                journal.record(new TaskRun(task.name(), started, elapsedSince(startNanos), attempt, true, null));
                return;
            } catch (RuntimeException e) {
                lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
                if (attempt < MAX_ATTEMPTS) {
                    sleepQuietly(RETRY_DELAY);
                }
            }
        }
        journal.record(new TaskRun(task.name(), started, elapsedSince(startNanos), MAX_ATTEMPTS, false, lastError));
    }

    /** Зупиняє планувальник і чекає завершення поточної команди. */
    public void stop() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static Duration elapsedSince(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos);
    }

    private static void sleepQuietly(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
