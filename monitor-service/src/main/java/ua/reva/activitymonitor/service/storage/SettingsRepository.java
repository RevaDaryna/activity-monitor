package ua.reva.activitymonitor.service.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import ua.reva.activitymonitor.common.api.SettingsDto;

/** Збереження налаштувань у таблиці setting (пари "ключ - значення"). */
public class SettingsRepository {

    private static final String IDLE = "idle_threshold_minutes";
    private static final String INTERVAL = "sample_interval_seconds";
    private static final String RETENTION = "retention_days";

    private final Connection connection;

    public SettingsRepository(Database database) {
        this.connection = database.connection();
    }

    /** Читає налаштування; відсутні значення беруться за замовчуванням. */
    public SettingsDto load() {
        Map<String, String> values = new HashMap<>();
        try (PreparedStatement st = connection.prepareStatement("SELECT key, value FROM setting");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                values.put(rs.getString(1), rs.getString(2));
            }
        } catch (SQLException e) {
            throw new StorageException("Cannot load settings", e);
        }
        SettingsDto defaults = SettingsDto.DEFAULTS;
        return new SettingsDto(
                intOr(values.get(IDLE), defaults.idleThresholdMinutes()),
                intOr(values.get(INTERVAL), defaults.sampleIntervalSeconds()),
                intOr(values.get(RETENTION), defaults.retentionDays()));
    }

    public void save(SettingsDto settings) {
        String sql = "INSERT INTO setting (key, value) VALUES (?, ?)"
                + " ON CONFLICT(key) DO UPDATE SET value = excluded.value";
        try (PreparedStatement st = connection.prepareStatement(sql)) {
            put(st, IDLE, settings.idleThresholdMinutes());
            put(st, INTERVAL, settings.sampleIntervalSeconds());
            put(st, RETENTION, settings.retentionDays());
        } catch (SQLException e) {
            throw new StorageException("Cannot save settings", e);
        }
    }

    private static void put(PreparedStatement st, String key, int value) throws SQLException {
        st.setString(1, key);
        st.setString(2, String.valueOf(value));
        st.executeUpdate();
    }

    private static int intOr(String value, int defaultValue) {
        try {
            return value == null ? defaultValue : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
