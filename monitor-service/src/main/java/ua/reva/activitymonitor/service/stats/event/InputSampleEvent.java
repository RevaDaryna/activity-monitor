package ua.reva.activitymonitor.service.stats.event;

import java.time.Instant;

/** Лічильники вводу за інтервал, що закінчився в момент ts. */
public record InputSampleEvent(Instant ts, long keyPresses, long mouseClicks, long mouseDistancePx)
        implements ActivityEvent {

    @Override
    public void accept(EventVisitor visitor) {
        visitor.visit(this);
    }
}
