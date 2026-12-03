package ua.reva.activitymonitor.service.stats.event;

import java.time.Duration;
import java.time.Instant;

/** Сесія роботи з вікном (уже обрізана межами періоду звіту). */
public record WindowSessionEvent(String processName, boolean browser, String title, Instant start, Instant end)
        implements ActivityEvent {

    public Duration duration() {
        return Duration.between(start, end);
    }

    @Override
    public void accept(EventVisitor visitor) {
        visitor.visit(this);
    }
}
