package ua.reva.activitymonitor.service.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.function.Function;
import ua.reva.activitymonitor.common.api.ApiPaths;
import ua.reva.activitymonitor.common.api.ErrorDto;
import ua.reva.activitymonitor.common.api.SettingsDto;
import ua.reva.activitymonitor.common.api.StatusDto;
import ua.reva.activitymonitor.common.api.TaskRunDto;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceUsage;
import ua.reva.activitymonitor.service.collector.WindowInfo;
import ua.reva.activitymonitor.service.config.ServiceSettings;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;
import ua.reva.activitymonitor.service.scheduler.TaskJournal;
import ua.reva.activitymonitor.service.scheduler.TaskScheduler;
import ua.reva.activitymonitor.service.scheduler.tasks.CollectSampleTask;
import ua.reva.activitymonitor.service.stats.StatisticsService;
import ua.reva.activitymonitor.service.storage.EventReader;

/**
 * Локальний програмний інтерфейс сервісу (SOA): HTTP + JSON на адресі 127.0.0.1.
 *
 * Сервер слухає лише петльову адресу (loopback), тому з інших комп'ютерів мережі
 * до нього звернутися неможливо (НФВ-7).
 *
 * Читання (стан, звіти, журнал) виконується прямо в потоці запиту через окреме з'єднання з базою.
 * Зміни (налаштування) не виконуються тут, а передаються планувальнику як команда.
 */
public class ApiServer {

    /** Залежності, потрібні серверу. Зібрані в один record, щоб конструктор не мав десятка параметрів. */
    public record Dependencies(ActivityTracker tracker, CollectSampleTask collectSample, EventReader events,
                               StatisticsService statistics, ServiceSettings settings,
                               TaskScheduler scheduler, TaskJournal journal,
                               Function<SettingsDto, MonitorTask> updateSettingsCommand,
                               Clock clock, ZoneId zone) {
    }

    private final Dependencies deps;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpServer server;

    /**
     * Створює сервер на 127.0.0.1:port. Якщо порт зайнятий (наприклад, сервіс уже запущено),
     * кидає java.net.BindException.
     */
    public ApiServer(int port, Dependencies deps) throws IOException {
        this.deps = deps;
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        this.server.createContext("/api/", this::handle);
        this.server.setExecutor(Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "api-server");
            thread.setDaemon(true);
            return thread;
        }));
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    /** Фактичний порт (корисно в тестах, де порт 0 означає "будь-який вільний"). */
    public int port() {
        return server.getAddress().getPort();
    }

    // ---------- Маршрутизація ----------

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if (path.equals(ApiPaths.HEALTH) && method.equals("GET")) {
                send(exchange, 200, Map.of("status", "ok"));
            } else if (path.equals(ApiPaths.STATUS) && method.equals("GET")) {
                send(exchange, 200, status());
            } else if (path.equals(ApiPaths.SETTINGS) && method.equals("GET")) {
                send(exchange, 200, deps.settings().get());
            } else if (path.equals(ApiPaths.SETTINGS) && method.equals("PUT")) {
                updateSettings(exchange);
            } else if (path.startsWith(ApiPaths.REPORTS) && method.equals("GET")) {
                report(exchange, path.substring(ApiPaths.REPORTS.length()));
            } else if (path.equals(ApiPaths.TASKS) && method.equals("GET")) {
                send(exchange, 200, tasks());
            } else {
                send(exchange, 404, new ErrorDto("Not found: " + method + " " + path));
            }
        } catch (IllegalArgumentException e) {
            send(exchange, 400, new ErrorDto(e.getMessage()));
        } catch (RuntimeException e) {
            send(exchange, 500, new ErrorDto(e.getClass().getSimpleName() + ": " + e.getMessage()));
        } finally {
            exchange.close();
        }
    }

    // ---------- Обробники ----------

    private StatusDto status() {
        ResourceUsage usage = deps.collectSample().lastUsage();
        WindowInfo window = deps.tracker().currentWindow().orElse(null);
        LocalDate today = LocalDate.now(deps.clock().withZone(deps.zone()));
        InputCounts todayInput = deps.events().sumInput(
                today.atStartOfDay(deps.zone()).toInstant(), deps.clock().instant().plusSeconds(1));
        return new StatusDto(
                usage == null ? 0 : usage.cpuPercent(),
                usage == null ? 0 : usage.ramUsedMb(),
                usage == null ? 0 : usage.ramPercent(),
                deps.tracker().isIdle(),
                window == null ? null : window.processName(),
                window == null ? null : window.title(),
                todayInput.keyPresses(), todayInput.mouseClicks(), todayInput.mouseDistancePx());
    }

    private void updateSettings(HttpExchange exchange) throws IOException {
        SettingsDto requested;
        try (InputStream body = exchange.getRequestBody()) {
            requested = json.readValue(body, SettingsDto.class);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid settings JSON");
        }
        String error = requested.validate();
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        deps.scheduler().submit(deps.updateSettingsCommand().apply(requested));
        send(exchange, 200, requested);
    }

    private void report(HttpExchange exchange, String typeId) throws IOException {
        ReportType type = ReportType.fromId(typeId); // невідомий тип -> IllegalArgumentException -> 400
        Map<String, String> query = parseQuery(exchange.getRequestURI());
        LocalDate today = LocalDate.now(deps.clock().withZone(deps.zone()));
        LocalDate from = parseDate(query.get("from"), today);
        LocalDate to = parseDate(query.get("to"), today);
        ReportData report = deps.statistics().build(type, from, to);
        send(exchange, 200, report);
    }

    private List<TaskRunDto> tasks() {
        List<TaskRunDto> all = deps.journal().recent().stream()
                .map(run -> new TaskRunDto(run.task(), run.startedAt().toString(), run.took().toMillis(),
                        run.attempts(), run.success(), run.error()))
                .toList();
        return all.subList(Math.max(0, all.size() - 50), all.size()); // останні 50
    }

    // ---------- Допоміжні методи ----------

    private void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = json.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static Map<String, String> parseQuery(URI uri) {
        Map<String, String> result = new HashMap<>();
        String query = uri.getRawQuery();
        if (query == null) {
            return result;
        }
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                result.put(decode(pair.substring(0, eq)), decode(pair.substring(eq + 1)));
            }
        }
        return result;
    }

    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static LocalDate parseDate(String value, LocalDate defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date: " + value + " (expected YYYY-MM-DD)");
        }
    }
}
