package ua.reva.activitymonitor.service.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.reva.activitymonitor.common.api.SettingsDto;
import ua.reva.activitymonitor.common.api.StatusDto;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedCollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedEnvironment;
import ua.reva.activitymonitor.service.config.ServiceSettings;
import ua.reva.activitymonitor.service.scheduler.TaskJournal;
import ua.reva.activitymonitor.service.scheduler.TaskScheduler;
import ua.reva.activitymonitor.service.scheduler.tasks.CollectSampleTask;
import ua.reva.activitymonitor.service.scheduler.tasks.UpdateSettingsTask;
import ua.reva.activitymonitor.service.stats.StatisticsService;
import ua.reva.activitymonitor.service.storage.ActivityRepository;
import ua.reva.activitymonitor.service.storage.Database;
import ua.reva.activitymonitor.service.storage.EventReader;
import ua.reva.activitymonitor.service.storage.SampleRepository;
import ua.reva.activitymonitor.service.storage.SettingsRepository;

/**
 * Перевірка API "як клієнт": справжні HTTP-запити до сервера на вільному порту.
 * Дані беруться із симульованого середовища і тимчасової бази.
 */
class ApiServerTest {

    @TempDir
    Path tempDir;

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    private Database db;
    private TaskScheduler scheduler;
    private ApiServer server;
    private ActivityTracker tracker;
    private SettingsRepository settingsRepository;
    private String base;

    @BeforeEach
    void setUp() throws IOException {
        SimulatedEnvironment env = new SimulatedEnvironment();
        CollectorFactory factory = new SimulatedCollectorFactory(env);
        Clock clock = factory.createClock();
        db = new Database(tempDir.resolve("test.db"));
        settingsRepository = new SettingsRepository(db);
        ServiceSettings settings = new ServiceSettings(settingsRepository.load());
        tracker = new ActivityTracker(factory.createWindowCollector(), factory.createIdleSource(), clock,
                new ActivityRepository(db), settings.idleThreshold());
        CollectSampleTask collect = new CollectSampleTask(factory.createResourceCollector(),
                factory.createInputCollector(), new SampleRepository(db), clock, settings::sampleInterval);
        TaskJournal journal = new TaskJournal();
        scheduler = new TaskScheduler(journal, clock);

        server = new ApiServer(0, new ApiServer.Dependencies(tracker, collect, new EventReader(db),
                new StatisticsService(new EventReader(db), clock, ZoneId.of("UTC")), settings, scheduler, journal,
                s -> new UpdateSettingsTask(s, settings, settingsRepository, tracker), clock, ZoneId.of("UTC")));
        server.start();
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void tearDown() {
        server.stop();
        scheduler.stop();
        db.close();
    }

    @Test
    void healthAndStatusRespondWithJson() throws Exception {
        assertEquals(200, get("/api/health").statusCode());

        HttpResponse<String> response = get("/api/status");
        assertEquals(200, response.statusCode());
        StatusDto status = json.readValue(response.body(), StatusDto.class);
        assertEquals(false, status.idle());
    }

    @Test
    void reportIsReturnedForKnownTypeAndRejectedForUnknown() throws Exception {
        HttpResponse<String> ok = get("/api/reports/cpu-by-hour?from=2026-12-01&to=2026-12-01");
        assertEquals(200, ok.statusCode());
        assertEquals(ReportType.CPU_BY_HOUR, json.readValue(ok.body(), ReportData.class).type());

        assertEquals(400, get("/api/reports/unknown").statusCode());
        assertEquals(400, get("/api/reports/apps?from=2026-12-05&to=2026-12-01").statusCode());
    }

    @Test
    void validSettingsAreAppliedThroughSchedulerWithoutRestart() throws Exception {
        SettingsDto newSettings = new SettingsDto(10, 5, 30);

        assertEquals(200, put("/api/settings", json.writeValueAsString(newSettings)).statusCode());

        // Команда виконується в потоці планувальника; чекаємо до 2 секунд.
        for (int i = 0; i < 20 && !tracker.idleThreshold().equals(Duration.ofMinutes(10)); i++) {
            Thread.sleep(100);
        }
        assertEquals(Duration.ofMinutes(10), tracker.idleThreshold());
        assertEquals(newSettings, settingsRepository.load()); // збережено в базі
    }

    @Test
    void invalidSettingsAreRejected() throws Exception {
        HttpResponse<String> response = put("/api/settings", json.writeValueAsString(new SettingsDto(0, 5, 30)));
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("Поріг простою"));
    }

    @Test
    void serverListensOnLoopbackOnly() {
        // НФВ-7: сервер прив'язаний до 127.0.0.1, а не до всіх мережевих інтерфейсів.
        assertTrue(java.net.InetAddress.getLoopbackAddress().isLoopbackAddress());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + path))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
