package ua.reva.activitymonitor.service.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.reva.activitymonitor.service.stats.event.ActivityEvent;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.WindowSessionEvent;

class EventReaderTest {

    @TempDir
    Path tempDir;

    @Test
    void sessionsAreClippedToPeriodAndOpenSessionLastsUntilNow() {
        try (Database db = new Database(tempDir.resolve("test.db"))) {
            ActivityRepository activity = new ActivityRepository(db);
            // Сесія почалася до періоду і закінчилась усередині нього.
            long s1 = activity.openWindowSession("chrome.exe", "a", Instant.parse("2026-12-01T23:00:00Z"));
            activity.closeWindowSession(s1, Instant.parse("2026-12-02T01:00:00Z"));
            // Незакрита сесія, яка триває зараз.
            activity.openWindowSession("code.exe", "b", Instant.parse("2026-12-02T10:00:00Z"));

            Instant from = Instant.parse("2026-12-02T00:00:00Z");
            Instant to = Instant.parse("2026-12-03T00:00:00Z");
            Instant now = Instant.parse("2026-12-02T10:30:00Z");

            List<ActivityEvent> events = new ArrayList<>();
            new EventReader(db).forEachEvent(from, to, now, Set.of(EventKind.WINDOW_SESSION), events::add);

            assertEquals(2, events.size());
            WindowSessionEvent first = (WindowSessionEvent) events.get(0);
            assertEquals(from, first.start());                                   // обрізано початком періоду
            assertEquals(Instant.parse("2026-12-02T01:00:00Z"), first.end());
            assertEquals(true, first.browser());
            WindowSessionEvent second = (WindowSessionEvent) events.get(1);
            assertEquals(now, second.end());                                     // триває до "зараз"
        }
    }
}
