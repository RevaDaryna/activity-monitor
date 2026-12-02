package ua.reva.activitymonitor.service.collector;

/** Збирач метрик процесора і пам'яті. */
public interface ResourceCollector {

    /** Повертає поточне використання ресурсів. */
    ResourceUsage sample();
}
