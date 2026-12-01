package ua.reva.activitymonitor.service;

import ua.reva.activitymonitor.common.ApiDefaults;

/**
 * Точка входу сервісу збору даних.
 * Поки що це заготовка: перевіряє, що модуль збирається і бачить спільний модуль.
 */
public final class ServiceApp {

    public static void main(String[] args) {
        System.out.println("Activity Monitor service: skeleton started, API will listen on "
                + ApiDefaults.HOST + ":" + ApiDefaults.PORT);
    }
}
