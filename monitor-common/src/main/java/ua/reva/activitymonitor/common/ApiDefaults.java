package ua.reva.activitymonitor.common;

/**
 * Значення за замовчуванням, які однаково потрібні сервісу і клієнту.
 * Винесені в спільний модуль, щоб сервіс і клієнт не "домовлялися" про порт двічі в різних місцях.
 */
public final class ApiDefaults {

    /** Адреса, на якій слухає API сервісу. Лише локальна машина (НФВ-7). */
    public static final String HOST = "127.0.0.1";

    /** Порт API за замовчуванням. Може бути змінений у config.properties (див. AppConfig). */
    public static final int PORT = 47800;

    private ApiDefaults() {
        // Клас лише з константами: створювати об'єкти не потрібно.
    }
}
