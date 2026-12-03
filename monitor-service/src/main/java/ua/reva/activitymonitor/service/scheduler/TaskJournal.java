package ua.reva.activitymonitor.service.scheduler;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Журнал виконання команд. Зберігає останні записи в пам'яті,
 * щоб їх можна було переглянути (наприклад, через API), і виводить помилки в консоль.
 */
public class TaskJournal {

    private static final int CAPACITY = 200;

    private final Deque<TaskRun> runs = new ArrayDeque<>();

    public synchronized void record(TaskRun run) {
        if (runs.size() == CAPACITY) {
            runs.removeFirst();
        }
        runs.addLast(run);
        if (!run.success()) {
            System.err.println("[scheduler] task " + run.task() + " failed after "
                    + run.attempts() + " attempt(s): " + run.error());
        } else if (run.attempts() > 1) {
            System.out.println("[scheduler] task " + run.task() + " succeeded on attempt " + run.attempts());
        }
    }

    /** Останні записи, від найстаріших до найновіших. */
    public synchronized List<TaskRun> recent() {
        return List.copyOf(runs);
    }
}
