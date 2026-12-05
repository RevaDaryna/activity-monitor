package ua.reva.activitymonitor.ui.client;

/** До сервісу збору не вдалося під'єднатися: він не запущений або ще стартує. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(Throwable cause) {
        super("Сервіс збору недоступний", cause);
    }
}
