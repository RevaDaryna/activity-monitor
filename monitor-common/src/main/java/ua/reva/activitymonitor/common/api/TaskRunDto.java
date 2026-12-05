package ua.reva.activitymonitor.common.api;

/** Запис журналу команд планувальника для клієнта. */
public record TaskRunDto(String task, String startedAt, long tookMillis, int attempts,
                         boolean success, String error) {
}
