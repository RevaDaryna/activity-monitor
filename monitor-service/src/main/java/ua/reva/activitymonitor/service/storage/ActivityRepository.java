package ua.reva.activitymonitor.service.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Запис подій активності: застосунки, сесії вікон, відкриття вікон, періоди простою.
 */
public class ActivityRepository {

    /** Процеси, які вважаються веб-браузерами (для звіту про частку часу в браузерах). */
    private static final Set<String> BROWSERS = Set.of(
            "chrome.exe", "msedge.exe", "firefox.exe", "opera.exe", "brave.exe", "vivaldi.exe");

    private final Connection connection;

    /** Кеш "ім'я процесу -> id", щоб не шукати застосунок у базі щоразу. */
    private final Map<String, Long> applicationIds = new HashMap<>();

    public ActivityRepository(Database database) {
        this.connection = database.connection();
    }

    /** Повертає id застосунку, створюючи запис, якщо такого ще немає. */
    public long applicationId(String processName) {
        String name = processName.toLowerCase(Locale.ROOT);
        Long cached = applicationIds.get(name);
        if (cached != null) {
            return cached;
        }
        try {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT OR IGNORE INTO application (process_name, is_browser) VALUES (?, ?)")) {
                insert.setString(1, name);
                insert.setInt(2, BROWSERS.contains(name) ? 1 : 0);
                insert.executeUpdate();
            }
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT id FROM application WHERE process_name = ?")) {
                select.setString(1, name);
                try (ResultSet rs = select.executeQuery()) {
                    rs.next();
                    long id = rs.getLong(1);
                    applicationIds.put(name, id);
                    return id;
                }
            }
        } catch (SQLException e) {
            throw new StorageException("Cannot get application " + name, e);
        }
    }

    public long openWindowSession(String processName, String title, Instant start) {
        return insertReturningId(
                "INSERT INTO window_session (app_id, title, start_ts) VALUES (?, ?, ?)",
                applicationId(processName), title, start.toEpochMilli());
    }

    public void closeWindowSession(long sessionId, Instant end) {
        update("UPDATE window_session SET end_ts = ? WHERE id = ?", end.toEpochMilli(), sessionId);
    }

    public void recordWindowOpened(String processName, String title, Instant at) {
        insertReturningId(
                "INSERT INTO window_opened (app_id, title, ts) VALUES (?, ?, ?)",
                applicationId(processName), title, at.toEpochMilli());
    }

    public long openIdlePeriod(Instant start) {
        return insertReturningId("INSERT INTO idle_period (start_ts) VALUES (?)", start.toEpochMilli());
    }

    public void closeIdlePeriod(long idleId, Instant end) {
        update("UPDATE idle_period SET end_ts = ? WHERE id = ?", end.toEpochMilli(), idleId);
    }

    /**
     * Закриває записи, що залишилися відкритими після аварійного завершення сервісу.
     * Кінцем вважаємо час останнього знімка після початку запису (або сам початок, якщо знімків немає).
     */
    public void closeDanglingRecords() {
        String lastSample = "COALESCE((SELECT MAX(ts) FROM resource_sample WHERE ts >= start_ts), start_ts)";
        update("UPDATE window_session SET end_ts = " + lastSample + " WHERE end_ts IS NULL");
        update("UPDATE idle_period SET end_ts = " + lastSample + " WHERE end_ts IS NULL");
    }

    // ---------- Допоміжні методи ----------

    private long insertReturningId(String sql, Object... params) {
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, params);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new StorageException("Cannot execute: " + sql, e);
        }
    }

    private void update(String sql, Object... params) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Cannot execute: " + sql, e);
        }
    }

    private static void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            statement.setObject(i + 1, params[i]);
        }
    }
}
