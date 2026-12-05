package ua.reva.activitymonitor.service.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Set;
import java.util.function.Consumer;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.stats.event.ActivityEvent;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.IdlePeriodEvent;
import ua.reva.activitymonitor.service.stats.event.InputSampleEvent;
import ua.reva.activitymonitor.service.stats.event.ResourceSampleEvent;
import ua.reva.activitymonitor.service.stats.event.WindowSessionEvent;

/**
 * Читає з бази події за період і передає їх по одній споживачу.
 *
 * Події НЕ збираються у список: рядок прочитали, перетворили на подію, віддали відвідувачу,
 * забули. Тому пам'ять, потрібна для звіту, не залежить від довжини періоду.
 *
 * Сесії й періоди простою, які лише частково потрапляють у період, обрізаються його межами.
 * Незакриті записи (end_ts IS NULL, тобто ті, що тривають зараз) вважаються такими,
 * що тривають до моменту now.
 */
public class EventReader {

    private final Database database;

    public EventReader(Database database) {
        this.database = database;
    }

    public void forEachEvent(Instant from, Instant to, Instant now, Set<EventKind> kinds,
                             Consumer<ActivityEvent> consumer) {
        try (Connection connection = database.openReadConnection()) {
            if (kinds.contains(EventKind.RESOURCE_SAMPLE)) {
                readResourceSamples(connection, from, to, consumer);
            }
            if (kinds.contains(EventKind.INPUT_SAMPLE)) {
                readInputSamples(connection, from, to, consumer);
            }
            if (kinds.contains(EventKind.WINDOW_SESSION)) {
                readWindowSessions(connection, from, to, now, consumer);
            }
            if (kinds.contains(EventKind.IDLE_PERIOD)) {
                readIdlePeriods(connection, from, to, now, consumer);
            }
        } catch (SQLException e) {
            throw new StorageException("Cannot read events from " + from + " to " + to, e);
        }
    }

    /** Сума лічильників вводу за період (для показу "за сьогодні" у головному вікні). */
    public InputCounts sumInput(Instant from, Instant to) {
        String sql = "SELECT COALESCE(SUM(key_presses), 0), COALESCE(SUM(mouse_clicks), 0),"
                + " COALESCE(SUM(mouse_distance_px), 0) FROM input_sample WHERE ts >= ? AND ts < ?";
        try (Connection connection = database.openReadConnection();
             PreparedStatement st = connection.prepareStatement(sql)) {
            st.setLong(1, from.toEpochMilli());
            st.setLong(2, to.toEpochMilli());
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return new InputCounts(rs.getLong(1), rs.getLong(2), rs.getLong(3));
            }
        } catch (SQLException e) {
            throw new StorageException("Cannot sum input from " + from + " to " + to, e);
        }
    }

    private void readResourceSamples(Connection c, Instant from, Instant to,
                                     Consumer<ActivityEvent> consumer) throws SQLException {
        String sql = "SELECT ts, cpu_percent, ram_used_mb, ram_percent FROM resource_sample"
                + " WHERE ts >= ? AND ts < ? ORDER BY ts";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, from.toEpochMilli());
            st.setLong(2, to.toEpochMilli());
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    consumer.accept(new ResourceSampleEvent(Instant.ofEpochMilli(rs.getLong(1)),
                            rs.getDouble(2), rs.getLong(3), rs.getDouble(4)));
                }
            }
        }
    }

    private void readInputSamples(Connection c, Instant from, Instant to,
                                  Consumer<ActivityEvent> consumer) throws SQLException {
        String sql = "SELECT ts, key_presses, mouse_clicks, mouse_distance_px FROM input_sample"
                + " WHERE ts >= ? AND ts < ? ORDER BY ts";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, from.toEpochMilli());
            st.setLong(2, to.toEpochMilli());
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    consumer.accept(new InputSampleEvent(Instant.ofEpochMilli(rs.getLong(1)),
                            rs.getLong(2), rs.getLong(3), rs.getLong(4)));
                }
            }
        }
    }

    private void readWindowSessions(Connection c, Instant from, Instant to, Instant now,
                                    Consumer<ActivityEvent> consumer) throws SQLException {
        String sql = "SELECT a.process_name, a.is_browser, s.title, s.start_ts, s.end_ts"
                + " FROM window_session s JOIN application a ON a.id = s.app_id"
                + " WHERE s.start_ts < ? AND (s.end_ts IS NULL OR s.end_ts > ?) ORDER BY s.start_ts";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, to.toEpochMilli());
            st.setLong(2, from.toEpochMilli());
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    Instant start = clipStart(rs.getLong(4), from);
                    Instant end = clipEnd(rs.getLong(5), rs.wasNull(), to, now);
                    if (end.isAfter(start)) {
                        consumer.accept(new WindowSessionEvent(rs.getString(1), rs.getInt(2) == 1,
                                rs.getString(3), start, end));
                    }
                }
            }
        }
    }

    private void readIdlePeriods(Connection c, Instant from, Instant to, Instant now,
                                 Consumer<ActivityEvent> consumer) throws SQLException {
        String sql = "SELECT start_ts, end_ts FROM idle_period"
                + " WHERE start_ts < ? AND (end_ts IS NULL OR end_ts > ?) ORDER BY start_ts";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, to.toEpochMilli());
            st.setLong(2, from.toEpochMilli());
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    Instant start = clipStart(rs.getLong(1), from);
                    Instant end = clipEnd(rs.getLong(2), rs.wasNull(), to, now);
                    if (end.isAfter(start)) {
                        consumer.accept(new IdlePeriodEvent(start, end));
                    }
                }
            }
        }
    }

    private static Instant clipStart(long startMillis, Instant from) {
        Instant start = Instant.ofEpochMilli(startMillis);
        return start.isBefore(from) ? from : start;
    }

    /** Кінець запису, обрізаний межею періоду; незакритий запис триває до now. */
    private static Instant clipEnd(long endMillis, boolean isOpen, Instant to, Instant now) {
        Instant end = isOpen ? now : Instant.ofEpochMilli(endMillis);
        return end.isAfter(to) ? to : end;
    }
}
