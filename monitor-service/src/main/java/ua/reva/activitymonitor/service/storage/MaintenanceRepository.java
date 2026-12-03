package ua.reva.activitymonitor.service.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

/** Обслуговування бази: видалення застарілих даних. */
public class MaintenanceRepository {

    /**
     * Для кожної таблиці: умова "запис повністю старший за межу".
     * Незакриті сесії та періоди простою (end_ts IS NULL) не видаляються.
     */
    private static final List<String> DELETE_STATEMENTS = List.of(
            "DELETE FROM resource_sample WHERE ts < ?",
            "DELETE FROM input_sample WHERE ts < ?",
            "DELETE FROM window_opened WHERE ts < ?",
            "DELETE FROM window_session WHERE end_ts IS NOT NULL AND end_ts < ?",
            "DELETE FROM idle_period WHERE end_ts IS NOT NULL AND end_ts < ?");

    private final Connection connection;

    public MaintenanceRepository(Database database) {
        this.connection = database.connection();
    }

    /** Видаляє всі записи, що завершилися раніше за cutoff. Повертає кількість видалених рядків. */
    public int deleteOlderThan(Instant cutoff) {
        int total = 0;
        try {
            for (String sql : DELETE_STATEMENTS) {
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, cutoff.toEpochMilli());
                    total += statement.executeUpdate();
                }
            }
            return total;
        } catch (SQLException e) {
            throw new StorageException("Cannot delete data older than " + cutoff, e);
        }
    }
}
