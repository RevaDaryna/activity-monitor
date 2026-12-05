package ua.reva.activitymonitor.common.api;

/**
 * Налаштування системи, які користувач змінює в клієнті (ФВ-7, ФВ-15).
 *
 * @param idleThresholdMinutes   через скільки хвилин без вводу починається простій
 * @param sampleIntervalSeconds  як часто робиться знімок ресурсів і вводу
 * @param retentionDays          скільки днів зберігати дані
 */
public record SettingsDto(int idleThresholdMinutes, int sampleIntervalSeconds, int retentionDays) {

    public static final SettingsDto DEFAULTS = new SettingsDto(5, 5, 90);

    public static final int MIN_IDLE_MINUTES = 1;
    public static final int MAX_IDLE_MINUTES = 60;
    public static final int MIN_INTERVAL_SECONDS = 1;
    public static final int MAX_INTERVAL_SECONDS = 60;
    public static final int MIN_RETENTION_DAYS = 1;
    public static final int MAX_RETENTION_DAYS = 365;

    /** Повертає опис першої помилки або null, якщо всі значення в допустимих межах. */
    public String validate() {
        if (idleThresholdMinutes < MIN_IDLE_MINUTES || idleThresholdMinutes > MAX_IDLE_MINUTES) {
            return "Поріг простою має бути від " + MIN_IDLE_MINUTES + " до " + MAX_IDLE_MINUTES + " хв";
        }
        if (sampleIntervalSeconds < MIN_INTERVAL_SECONDS || sampleIntervalSeconds > MAX_INTERVAL_SECONDS) {
            return "Інтервал збору має бути від " + MIN_INTERVAL_SECONDS + " до " + MAX_INTERVAL_SECONDS + " с";
        }
        if (retentionDays < MIN_RETENTION_DAYS || retentionDays > MAX_RETENTION_DAYS) {
            return "Термін зберігання має бути від " + MIN_RETENTION_DAYS + " до " + MAX_RETENTION_DAYS + " днів";
        }
        return null;
    }
}
