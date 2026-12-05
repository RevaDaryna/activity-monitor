package ua.reva.activitymonitor.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Файл config.properties у папці даних програми (%LOCALAPPDATA%\ActivityMonitor).
 * Його читають і сервіс, і клієнт, тому порт API завжди однаковий в обох.
 * Якщо файлу немає, він створюється зі значеннями за замовчуванням.
 */
public final class AppConfig {

    private static final String PORT_KEY = "api.port";

    private final int apiPort;

    private AppConfig(int apiPort) {
        this.apiPort = apiPort;
    }

    public static Path dataDirectory() {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path base = localAppData != null ? Path.of(localAppData) : Path.of(System.getProperty("user.home"));
        return base.resolve("ActivityMonitor");
    }

    public static AppConfig load() {
        return load(dataDirectory().resolve("config.properties"));
    }

    static AppConfig load(Path file) {
        Properties properties = new Properties();
        try {
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    properties.load(in);
                }
            } else {
                Files.createDirectories(file.getParent());
                properties.setProperty(PORT_KEY, String.valueOf(ApiDefaults.PORT));
                try (OutputStream out = Files.newOutputStream(file)) {
                    properties.store(out, "Activity Monitor settings");
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
        int port = Integer.parseInt(properties.getProperty(PORT_KEY, String.valueOf(ApiDefaults.PORT)).trim());
        return new AppConfig(port);
    }

    public int apiPort() {
        return apiPort;
    }
}
