package ua.reva.activitymonitor.service.stats.event;

/** Види подій. Статистика повідомляє, які з них їй потрібні, щоб не читати з бази зайве. */
public enum EventKind {
    RESOURCE_SAMPLE, INPUT_SAMPLE, WINDOW_SESSION, IDLE_PERIOD
}
