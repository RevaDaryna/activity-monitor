package ua.reva.activitymonitor.service.scheduler;

import java.time.Duration;
import java.time.Instant;

/**
 * Запис журналу про одне виконання команди.
 *
 * @param task      назва команди
 * @param startedAt коли почалося виконання
 * @param took      скільки тривало (з урахуванням повторів)
 * @param attempts  скільки спроб знадобилося
 * @param success   чи вдалося виконати
 * @param error     текст помилки останньої спроби або null
 */
public record TaskRun(String task, Instant startedAt, Duration took, int attempts,
                      boolean success, String error) {
}
