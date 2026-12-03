package ua.reva.activitymonitor.service.scheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TaskSchedulerTest {

    private final TaskJournal journal = new TaskJournal();
    private final TaskScheduler scheduler = new TaskScheduler(journal, Clock.systemUTC());

    @AfterEach
    void tearDown() {
        scheduler.stop();
    }

    /** Команда, яка падає задану кількість разів, а потім виконується успішно. */
    private static final class FlakyTask implements MonitorTask {
        private final int failures;
        private int calls;

        FlakyTask(int failures) {
            this.failures = failures;
        }

        @Override
        public String name() {
            return "flaky";
        }

        @Override
        public void execute() {
            calls++;
            if (calls <= failures) {
                throw new IllegalStateException("database is locked");
            }
        }
    }

    @Test
    void retriesFailedTaskAndRecordsSuccess() {
        FlakyTask task = new FlakyTask(2);

        scheduler.run(task);

        assertEquals(3, task.calls);
        List<TaskRun> runs = journal.recent();
        assertEquals(1, runs.size());
        assertTrue(runs.get(0).success());
        assertEquals(3, runs.get(0).attempts());
    }

    @Test
    void givesUpAfterMaxAttemptsWithoutThrowing() {
        FlakyTask task = new FlakyTask(Integer.MAX_VALUE);

        scheduler.run(task); // не повинно кинути виняток назовні

        assertEquals(TaskScheduler.MAX_ATTEMPTS, task.calls);
        TaskRun run = journal.recent().get(0);
        assertFalse(run.success());
        assertTrue(run.error().contains("database is locked"));
    }
}
