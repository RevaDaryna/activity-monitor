package ua.reva.activitymonitor.common.api;

/** Адреси (шляхи) локального API. Спільні для сервісу і клієнта. */
public final class ApiPaths {

    public static final String HEALTH = "/api/health";
    public static final String STATUS = "/api/status";
    public static final String SETTINGS = "/api/settings";
    /** Далі йде тип звіту: /api/reports/cpu-by-hour?from=2026-12-01&to=2026-12-05 */
    public static final String REPORTS = "/api/reports/";
    public static final String TASKS = "/api/tasks";

    private ApiPaths() {
    }
}
