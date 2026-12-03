package ua.reva.activitymonitor.service.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceUsage;

class MaintenanceRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void deletesOnlyRecordsOlderThanCutoff() throws SQLException {
        try (Database db = new Database(tempDir.resolve("test.db"))) {
            SampleRepository samples = new SampleRepository(db);
            ActivityRepository activity = new ActivityRepository(db);
            Instant now = Instant.parse("2026-12-03T12:00:00Z");
            Instant old = now.minus(Duration.ofDays(100));

            samples.save(old, new ResourceUsage(1, 1, 1), InputCounts.ZERO);
            samples.save(now, new ResourceUsage(2, 2, 2), InputCounts.ZERO);
            long oldSession = activity.openWindowSession("chrome.exe", "old", old);
            activity.closeWindowSession(oldSession, old.plusSeconds(60));
            activity.openWindowSession("chrome.exe", "open", old); // незакрита - не видаляється

            int deleted = new MaintenanceRepository(db).deleteOlderThan(now.minus(Duration.ofDays(90)));

            assertEquals(3, deleted); // 1 resource_sample + 1 input_sample + 1 закрита сесія
            assertEquals(1, count(db, "resource_sample"));
            assertEquals(1, count(db, "input_sample"));
            assertEquals(1, count(db, "window_session"));
        }
    }

    private static long count(Database db, String table) throws SQLException {
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
