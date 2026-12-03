package ua.reva.activitymonitor.service.stats.event;

import java.time.Instant;

/** Знімок ресурсів у момент ts. */
public record ResourceSampleEvent(Instant ts, double cpuPercent, long ramUsedMb, double ramPercent)
        implements ActivityEvent {

    @Override
    public void accept(EventVisitor visitor) {
        visitor.visit(this);
    }
}
