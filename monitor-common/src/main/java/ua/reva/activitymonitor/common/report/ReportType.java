package ua.reva.activitymonitor.common.report;

/**
 * Типи звітів системи (ФВ-8 ... ФВ-11).
 * Спільні для сервісу і клієнта: клієнт запитує звіт за ідентифікатором, сервіс його будує.
 */
public enum ReportType {

    BROWSER_SHARE("browser-share", "Частка активного часу у веб-браузерах"),
    CPU_BY_HOUR("cpu-by-hour", "Середнє завантаження процесора по годинах доби"),
    ACTIVE_BY_DAY("active-by-day", "Активний час і простій по днях"),
    APPS("apps", "Застосунки за активним часом");

    private final String id;
    private final String title;

    ReportType(String id, String title) {
        this.id = id;
        this.title = title;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public static ReportType fromId(String id) {
        for (ReportType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown report type: " + id);
    }
}
