package ua.reva.activitymonitor.ui;

/**
 * Точка входу для зібраного exe.
 *
 * Якщо головний клас програми сам успадковує javafx.application.Application, а JavaFX лежить
 * у звичайному classpath (а не в module path), Java відмовляється його запускати
 * з помилкою "JavaFX runtime components are missing". Проміжний клас без JavaFX обходить цю перевірку.
 */
public final class Launcher {

    public static void main(String[] args) {
        UiApp.main(args);
    }
}
