package ua.reva.activitymonitor.service.storage;

/**
 * Помилка роботи з базою даних.
 * Неперевіряючий виняток, щоб не оголошувати SQLException у кожному методі вище за шаром збереження.
 */
public class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
