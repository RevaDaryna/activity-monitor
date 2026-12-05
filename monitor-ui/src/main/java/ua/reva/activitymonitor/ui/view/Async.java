package ua.reva.activitymonitor.ui.view;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;

/**
 * Виконання запитів до сервісу у фоновому потоці.
 *
 * Правило JavaFX: довгі операції (мережа, диск) не можна виконувати в потоці інтерфейсу,
 * інакше вікно "зависає". А змінювати елементи інтерфейсу можна ТІЛЬКИ в потоці інтерфейсу.
 * Тому: запит робимо у фоні, а результат передаємо назад через Platform.runLater.
 */
final class Async {

    private static final ExecutorService BACKGROUND = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "ui-background");
        thread.setDaemon(true); // не заважає програмі завершитися після закриття вікна
        return thread;
    });

    private Async() {
    }

    static <T> void run(Supplier<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        BACKGROUND.execute(() -> {
            try {
                T result = work.get();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (RuntimeException e) {
                Platform.runLater(() -> onError.accept(e));
            }
        });
    }
}
