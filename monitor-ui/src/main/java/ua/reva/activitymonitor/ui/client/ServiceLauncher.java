package ua.reva.activitymonitor.ui.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Запуск сервісу збору, якщо він не працює (сценарій 1, виняток № 1).
 *
 * Після встановлення обидві програми лежать в одній папці. jpackage передає шлях
 * до запущеного exe у властивості "jpackage.app-path", тож сервіс шукаємо поруч.
 * Під час розробки (запуск через Maven) цієї властивості немає, і кнопка запуску недоступна.
 */
public class ServiceLauncher {

    private static final String SERVICE_EXE = "ActivityMonitorService.exe";

    public Optional<Path> serviceExecutable() {
        String appPath = System.getProperty("jpackage.app-path");
        if (appPath == null) {
            return Optional.empty();
        }
        Path candidate = Path.of(appPath).getParent().resolve(SERVICE_EXE);
        return Files.exists(candidate) ? Optional.of(candidate) : Optional.empty();
    }

    public boolean canLaunch() {
        return serviceExecutable().isPresent();
    }

    /** Запускає сервіс окремим процесом. Клієнт не чекає його завершення. */
    public void launch() throws IOException {
        Path exe = serviceExecutable().orElseThrow(() -> new IOException(SERVICE_EXE + " not found"));
        new ProcessBuilder(exe.toString()).directory(exe.getParent().toFile()).start();
    }
}
