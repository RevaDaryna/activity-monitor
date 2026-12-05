package ua.reva.activitymonitor.ui.client;

/** Сервіс відповів помилкою (наприклад, недопустиме значення налаштування). */
public class ApiException extends RuntimeException {

    public ApiException(String message) {
        super(message);
    }
}
