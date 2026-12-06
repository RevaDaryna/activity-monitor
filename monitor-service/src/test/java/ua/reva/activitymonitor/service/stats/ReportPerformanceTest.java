package ua.reva.activitymonitor.service.stats;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.storage.ActivityRepository;
import ua.reva.activitymonitor.service.storage.Database;
import ua.reva.activitymonitor.service.storage.EventReader;

/**
 * Вимірювання для НФВ-4 (звіт за 30 днів не довше 2 с) і НФВ-5 (база росте не більше 10 МБ за добу).
 *
 * Генерує базу, яка відповідає 30 дням безперервної роботи сервісу з інтервалом 5 с:
 * 518 400 знімків ресурсів, стільки ж знімків вводу, сесії вікон і періоди простою.
 * Потім будує кожен із чотирьох звітів за весь період і вимірює час.
 * Результати виводяться в консоль і записуються у target/performance-report.txt (для записки).
 */
class ReportPerformanceTest {

    private static final int DAYS = 30;
    private static final int SAMPLE_SECONDS = 5;
    private static final long MAX_REPORT_MILLIS = 2000;
    private static final double MAX_MB_PER_DAY = 10.0;
    private static final ZoneId ZONE = ZoneOffset.UTC;
    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 11, 1);
    private static final String[] APPS = {
            "chrome.exe", "code.exe", "winword.exe", "telegram.exe", "explorer.exe", "msedge.exe"};

    @TempDir
    Path tempDir;

    @Test
    void reportsForThirtyDaysAreFastAndDatabaseIsCompact() throws Exception {
        Path file = tempDir.resolve("perf.db");
        List<String> lines = new ArrayList<>();

        try (Database db = new Database(file)) {
            long generationStart = System.nanoTime();
            long samples = generateSamples(db);
            int sessions = generateSessionsAndIdle(db);
            checkpoint(db);
            lines.add(String.format("Згенеровано за %d днів: %,d знімків ресурсів, %,d знімків вводу, %,d сесій вікон"
                    + " (за %.1f с)", DAYS, samples, samples, sessions, seconds(generationStart)));

            double sizeMb = Files.size(file) / (1024.0 * 1024.0);
            double perDay = sizeMb / DAYS;
            lines.add(String.format("Розмір бази: %.1f МБ, тобто %.2f МБ на добу (вимога НФВ-5: не більше %.0f МБ)",
                    sizeMb, perDay, MAX_MB_PER_DAY));

            Instant now = FIRST_DAY.plusDays(DAYS).atStartOfDay(ZONE).toInstant();
            StatisticsService statistics = new StatisticsService(new EventReader(db), Clock.fixed(now, ZONE), ZONE);
            LocalDate lastDay = FIRST_DAY.plusDays(DAYS - 1);

            statistics.build(ReportType.CPU_BY_HOUR, FIRST_DAY, lastDay); // "прогрів": перший запуск JVM повільніший

            long worst = 0;
            for (ReportType type : ReportType.values()) {
                long start = System.nanoTime();
                int rows = statistics.build(type, FIRST_DAY, lastDay).rows().size();
                long millis = (System.nanoTime() - start) / 1_000_000;
                worst = Math.max(worst, millis);
                lines.add(String.format("Звіт \"%s\" за %d днів: %d мс, рядків у звіті: %d (вимога НФВ-4: не більше %d мс)",
                        type.title(), DAYS, millis, rows, MAX_REPORT_MILLIS));
            }

            write(lines);
            assertTrue(worst <= MAX_REPORT_MILLIS, "Найповільніший звіт: " + worst + " мс");
            assertTrue(perDay <= MAX_MB_PER_DAY, "База на добу: " + perDay + " МБ");
        }
    }

    /** Знімки кожні 5 секунд протягом 30 діб. Вставка пакетами в одній транзакції - так швидко. */
    private long generateSamples(Database db) throws SQLException {
        Connection c = db.connection();
        Random random = new Random(42);
        long start = FIRST_DAY.atStartOfDay(ZONE).toInstant().toEpochMilli();
        long count = DAYS * 24L * 3600 / SAMPLE_SECONDS;
        c.setAutoCommit(false);
        try (PreparedStatement res = c.prepareStatement(
                "INSERT INTO resource_sample (ts, cpu_percent, ram_used_mb, ram_percent) VALUES (?, ?, ?, ?)");
             PreparedStatement inp = c.prepareStatement(
                     "INSERT INTO input_sample (ts, key_presses, mouse_clicks, mouse_distance_px) VALUES (?, ?, ?, ?)")) {
            for (long i = 0; i < count; i++) {
                long ts = start + i * SAMPLE_SECONDS * 1000L;
                res.setLong(1, ts);
                res.setDouble(2, Math.round(random.nextDouble() * 600) / 10.0);
                res.setLong(3, 8000 + random.nextInt(4000));
                res.setDouble(4, 50 + random.nextInt(30));
                res.addBatch();
                inp.setLong(1, ts);
                inp.setLong(2, random.nextInt(40));
                inp.setLong(3, random.nextInt(8));
                inp.setLong(4, random.nextInt(3000));
                inp.addBatch();
                if (i % 10_000 == 0) {
                    res.executeBatch();
                    inp.executeBatch();
                }
            }
            res.executeBatch();
            inp.executeBatch();
            c.commit();
        } finally {
            c.setAutoCommit(true);
        }
        return count;
    }

    /** Робочий день 09:00-18:00: сесії по 10 хв у різних застосунках і два періоди простою. */
    private int generateSessionsAndIdle(Database db) {
        ActivityRepository activity = new ActivityRepository(db);
        int sessions = 0;
        for (int day = 0; day < DAYS; day++) {
            Instant cursor = FIRST_DAY.plusDays(day).atTime(9, 0).atZone(ZONE).toInstant();
            Instant endOfDay = FIRST_DAY.plusDays(day).atTime(18, 0).atZone(ZONE).toInstant();
            int n = 0;
            while (cursor.isBefore(endOfDay)) {
                if (n == 18 || n == 40) { // обідня перерва і ще одна пауза
                    long idle = activity.openIdlePeriod(cursor);
                    cursor = cursor.plus(Duration.ofMinutes(30));
                    activity.closeIdlePeriod(idle, cursor);
                }
                long id = activity.openWindowSession(APPS[n % APPS.length], "title " + n, cursor);
                cursor = cursor.plus(Duration.ofMinutes(10));
                activity.closeWindowSession(id, cursor);
                sessions++;
                n++;
            }
        }
        return sessions;
    }

    /** Переносить дані з журналу WAL в основний файл, щоб розмір файлу відповідав реальному обсягу. */
    private static void checkpoint(Database db) throws SQLException {
        try (Statement st = db.connection().createStatement()) {
            st.execute("PRAGMA wal_checkpoint(TRUNCATE)");
        }
    }

    private static double seconds(long startNanos) {
        return (System.nanoTime() - startNanos) / 1e9;
    }

    private static void write(List<String> lines) throws IOException {
        lines.forEach(line -> System.out.println("[performance] " + line));
        Path report = Path.of("target", "performance-report.txt");
        Files.createDirectories(report.getParent());
        Files.write(report, lines, StandardCharsets.UTF_8);
    }
}
