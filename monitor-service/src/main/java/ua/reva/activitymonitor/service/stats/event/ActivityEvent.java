package ua.reva.activitymonitor.service.stats.event;

/**
 * Подія з історії активності (елемент у патерні Visitor).
 */
public sealed interface ActivityEvent
        permits ResourceSampleEvent, InputSampleEvent, WindowSessionEvent, IdlePeriodEvent {

    void accept(EventVisitor visitor);
}
