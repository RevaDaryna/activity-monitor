package ua.reva.activitymonitor.service.stats.event;

import java.time.Duration;
import java.time.Instant;

/** Період простою (уже обрізаний межами періоду звіту). */
public record IdlePeriodEvent(Instant start, Instant end) implements ActivityEvent {

    public Duration duration() {
        return Duration.between(start, end);
    }

    @Override
    public void accept(EventVisitor visitor) {
        visitor.visit(this);
    }
}
