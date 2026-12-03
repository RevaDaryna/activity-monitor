package ua.reva.activitymonitor.service.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedCollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedEnvironment;
import ua.reva.activitymonitor.service.storage.ActivityRepository;
import ua.reva.activitymonitor.service.storage.Database;

/**
 * Перевіряє логіку простою і сесій вікон на симульованому середовищі (НФВ-9):
 * час "перемотується" тестом, жодних звернень до Windows немає.
 * Симульований годинник стартує о 2026-12-01T09:00:00Z.
 */
class ActivityTrackerTest {

    private static final Duration THRESHOLD = Duration.ofMinutes(5);

    @TempDir
    Path tempDir;

    private SimulatedEnvironment env;
    private Database db;
    private ActivityTracker tracker;

    @BeforeEach
    void setUp() {
        env = new SimulatedEnvironment();
        CollectorFactory factory = new SimulatedCollectorFactory(env);
        db = new Database(tempDir.resolve("test.db"));
        tracker = new ActivityTracker(factory.createWindowCollector(), factory.createIdleSource(),
                factory.createClock(), new ActivityRepository(db), THRESHOLD);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void switchingWindowsClosesPreviousSession() throws SQLException {
        env.openWindow("chrome.exe", "Google");
        env.pressKey();
        tracker.tick();                                   // 09:00:00 - сесія chrome

        env.advance(Duration.ofSeconds(10));
        env.openWindow("Code.exe", "ServiceApp.java");    // нове вікно стає активним
        env.pressKey();
        tracker.tick();                                   // 09:00:10 - chrome закрито, сесія Code
        tracker.stop();

        assertEquals(List.of(
                "chrome.exe 09:00:00 09:00:10",
                "code.exe 09:00:10 09:00:10"), sessions());
    }

    @Test
    void idleStartsAtLastInputAndIsExcludedFromSessions() throws SQLException {
        env.openWindow("Code.exe", "ServiceApp.java");
        env.pressKey();
        tracker.tick();                                   // 09:00:00 - сесія Code

        env.advance(Duration.ofMinutes(1));
        env.pressKey();                                   // останній ввід о 09:01:00
        tracker.tick();

        env.advance(Duration.ofMinutes(6));               // користувач пішов
        tracker.tick();                                   // 09:07:00 - поріг перевищено
        assertTrue(tracker.isIdle());

        env.advance(Duration.ofMinutes(2));
        env.pressKey();                                   // повернувся о 09:09:00
        env.advance(Duration.ofSeconds(1));
        tracker.tick();                                   // 09:09:01
        assertFalse(tracker.isIdle());
        tracker.stop();

        // Сесія закрита моментом ОСТАННЬОГО ВВОДУ (09:01), а не моментом виявлення простою (09:07).
        // Нова сесія починається з моменту повернення (09:09:00), а не з виклику tick (09:09:01).
        assertEquals(List.of(
                "code.exe 09:00:00 09:01:00",
                "code.exe 09:09:00 09:09:01"), sessions());
        assertEquals(List.of("09:01:00 09:09:00"), idlePeriods());
    }

    @Test
    void shortPauseBelowThresholdIsNotIdle() throws SQLException {
        env.openWindow("Code.exe", "ServiceApp.java");
        env.pressKey();
        tracker.tick();

        env.advance(Duration.ofMinutes(4));               // пауза менша за поріг
        tracker.tick();
        assertFalse(tracker.isIdle());
        tracker.stop();

        assertEquals(List.of(), idlePeriods());
        assertEquals(List.of("code.exe 09:00:00 09:04:00"), sessions());
    }

    @Test
    void newWindowsAreRecordedButInitialOnesAreNot() throws SQLException {
        env.openWindow("explorer.exe", "Робочий стіл");
        tracker.tick();                                   // вікна, відкриті до старту, не записуються

        env.advance(Duration.ofSeconds(5));
        env.openWindow("chrome.exe", "Google");
        tracker.tick();

        assertEquals(List.of("chrome.exe Google"), openedWindows());
    }

    @Test
    void browsersAreMarked() throws SQLException {
        env.openWindow("chrome.exe", "Google");
        tracker.tick();
        env.openWindow("Code.exe", "ServiceApp.java");
        tracker.tick();

        assertEquals(List.of("chrome.exe 1", "code.exe 0"), query(
                "SELECT process_name || ' ' || is_browser FROM application ORDER BY process_name"));
    }

    // ---------- Допоміжні запити ----------

    private List<String> sessions() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT a.process_name, s.start_ts, s.end_ts FROM window_session s"
                     + " JOIN application a ON a.id = s.app_id ORDER BY s.id")) {
            while (rs.next()) {
                rows.add(rs.getString(1) + " " + time(rs.getLong(2)) + " " + time(rs.getLong(3)));
            }
        }
        return rows;
    }

    private List<String> idlePeriods() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT start_ts, end_ts FROM idle_period ORDER BY id")) {
            while (rs.next()) {
                rows.add(time(rs.getLong(1)) + " " + time(rs.getLong(2)));
            }
        }
        return rows;
    }

    private List<String> openedWindows() throws SQLException {
        return query("SELECT a.process_name || ' ' || o.title FROM window_opened o"
                + " JOIN application a ON a.id = o.app_id ORDER BY o.id");
    }

    private List<String> query(String sql) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement st = db.connection().createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                rows.add(rs.getString(1));
            }
        }
        return rows;
    }

    /** Мілісекунди -> "HH:mm:ss" (UTC), щоб очікувані значення в тестах читалися легко. */
    private static String time(long epochMillis) {
        return Instant.ofEpochMilli(epochMillis).toString().substring(11, 19);
    }
}
