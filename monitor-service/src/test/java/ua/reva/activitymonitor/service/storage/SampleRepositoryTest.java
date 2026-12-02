package ua.reva.activitymonitor.service.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceUsage;

class SampleRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void savesResourceAndInputSampleWithSameTimestamp() throws SQLException {
        try (Database db = new Database(tempDir.resolve("test.db"))) {
            SampleRepository repository = new SampleRepository(db);
            Instant ts = Instant.parse("2026-12-02T10:00:00Z");

            repository.save(ts, new ResourceUsage(12.5, 8000, 50.0), new InputCounts(10, 3, 420));

            try (Statement st = db.connection().createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT r.cpu_percent, r.ram_used_mb, i.key_presses, i.mouse_clicks, i.mouse_distance_px"
                                 + " FROM resource_sample r JOIN input_sample i ON i.ts = r.ts")) {
                rs.next();
                assertEquals(12.5, rs.getDouble(1));
                assertEquals(8000, rs.getLong(2));
                assertEquals(10, rs.getLong(3));
                assertEquals(3, rs.getLong(4));
                assertEquals(420, rs.getLong(5));
                assertFalse(rs.next());
            }
        }
    }

    @Test
    void inputSampleTableHasNoColumnForKeyCodes() throws SQLException {
        // Доказ НФВ-1 на рівні схеми: у таблиці вводу лише лічильники.
        try (Database db = new Database(tempDir.resolve("test.db"));
             Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(input_sample)")) {
            List<String> columns = new ArrayList<>();
            while (rs.next()) {
                columns.add(rs.getString("name"));
            }
            assertEquals(List.of("id", "ts", "key_presses", "mouse_clicks", "mouse_distance_px"), columns);
        }
    }

    @Test
    void schemaCanBeAppliedTwiceWithoutErrors() {
        Path file = tempDir.resolve("test.db");
        new Database(file).close();
        new Database(file).close(); // другий запуск сервісу не повинен падати
    }
}
