package ua.reva.activitymonitor.service.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Підключення до локальної бази SQLite.
 *
 * Під час відкриття:
 *  1) створює папку для файлу бази, якщо її ще немає;
 *  2) вмикає режим WAL: читання (запити звітів) не блокує запис і навпаки;
 *  3) створює таблиці зі скрипта db/schema.sql, якщо їх ще немає.
 *
 * Сервіс тримає одне з'єднання і пише в базу з одного потоку, тому
 * обмеження SQLite "одночасно пише лише одне з'єднання" нам не заважає.
 */
public class Database implements AutoCloseable {

    private static final String SCHEMA_RESOURCE = "/db/schema.sql";

    private final Path file;
    private final Connection connection;

    public Database(Path file) {
        this.file = file;
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode = WAL");
                // NORMAL у режимі WAL: дані не втрачаються після збою програми,
                // а запис швидший, ніж у режимі FULL.
                statement.execute("PRAGMA synchronous = NORMAL");
                statement.execute("PRAGMA foreign_keys = ON");
            }
            createSchema();
        } catch (SQLException e) {
            throw new StorageException("Cannot open database " + file, e);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create folder for database " + file, e);
        }
    }

    /** Шлях до бази за замовчуванням: %LOCALAPPDATA%\ActivityMonitor\activity.db. */
    public static Path defaultPath() {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path base = localAppData != null
                ? Path.of(localAppData)
                : Path.of(System.getProperty("user.home"));
        return base.resolve("ActivityMonitor").resolve("activity.db");
    }

    /** З'єднання для запису. Використовується лише з потоку планувальника. */
    public Connection connection() {
        return connection;
    }

    /**
     * Окреме з'єднання лише для читання (запити звітів). Завдяки режиму WAL звіт можна
     * будувати паралельно із записом нових даних, не блокуючи планувальник.
     * Хто відкрив з'єднання, той і закриває його (try-with-resources).
     */
    public Connection openReadConnection() {
        try {
            // Режим "лише читання" у драйвері SQLite задається лише під час відкриття, а не після,
            // тому просто відкриваємо звичайне з'єднання і використовуємо його тільки для SELECT.
            return DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        } catch (SQLException e) {
            throw new StorageException("Cannot open read connection to " + file, e);
        }
    }

    public Path file() {
        return file;
    }

    /** Виконує скрипт схеми по одній команді (JDBC виконує лише одну команду за раз). */
    private void createSchema() throws SQLException {
        String script = readSchema();
        try (Statement statement = connection.createStatement()) {
            for (String sql : script.split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }
        }
    }

    /** Читає schema.sql із ресурсів і прибирає рядки-коментарі, що починаються з "--". */
    private static String readSchema() {
        try (InputStream in = Database.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Resource not found: " + SCHEMA_RESOURCE);
            }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Arrays.stream(text.split("\\R"))
                    .filter(line -> !line.strip().startsWith("--"))
                    .collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new StorageException("Cannot close database", e);
        }
    }
}
