package ua.reva.activitymonitor.service.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceUsage;

/**
 * Запис періодичних знімків: ресурсів (CPU, RAM) і лічильників вводу.
 *
 * Обидва записи одного моменту часу вставляються в одній транзакції:
 * або зберігаються обидва, або жоден. Кожен знімок фіксується одразу,
 * тому після аварійного завершення втрачається щонайбільше один інтервал (НФВ-6).
 */
public class SampleRepository {

    private static final String INSERT_RESOURCE =
            "INSERT INTO resource_sample (ts, cpu_percent, ram_used_mb, ram_percent) VALUES (?, ?, ?, ?)";
    private static final String INSERT_INPUT =
            "INSERT INTO input_sample (ts, key_presses, mouse_clicks, mouse_distance_px) VALUES (?, ?, ?, ?)";

    private final Connection connection;

    public SampleRepository(Database database) {
        this.connection = database.connection();
    }

    public void save(Instant timestamp, ResourceUsage usage, InputCounts counts) {
        long ts = timestamp.toEpochMilli();
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement resource = connection.prepareStatement(INSERT_RESOURCE);
                 PreparedStatement input = connection.prepareStatement(INSERT_INPUT)) {
                resource.setLong(1, ts);
                resource.setDouble(2, usage.cpuPercent());
                resource.setLong(3, usage.ramUsedMb());
                resource.setDouble(4, usage.ramPercent());
                resource.executeUpdate();

                input.setLong(1, ts);
                input.setLong(2, counts.keyPresses());
                input.setLong(3, counts.mouseClicks());
                input.setLong(4, counts.mouseDistancePx());
                input.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            rollbackQuietly();
            throw new StorageException("Cannot save sample at " + timestamp, e);
        } finally {
            restoreAutoCommit();
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // Початкова помилка важливіша; її буде передано вище.
        }
    }

    private void restoreAutoCommit() {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            throw new StorageException("Cannot restore auto-commit", e);
        }
    }
}
