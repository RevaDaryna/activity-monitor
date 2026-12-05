package ua.reva.activitymonitor.ui.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import ua.reva.activitymonitor.common.ApiDefaults;
import ua.reva.activitymonitor.common.api.ApiPaths;
import ua.reva.activitymonitor.common.api.ErrorDto;
import ua.reva.activitymonitor.common.api.SettingsDto;
import ua.reva.activitymonitor.common.api.StatusDto;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportType;

/**
 * Клієнт локального API сервісу збору (споживач служби в архітектурі SOA).
 *
 * Решта інтерфейсу працює з цим класом і звичайними Java-об'єктами (StatusDto, ReportData),
 * нічого не знаючи про HTTP і JSON. Методи блокуючі, тому викликаються НЕ в потоці JavaFX
 * (див. Async).
 */
public class ApiClient {

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private final ObjectMapper json = new ObjectMapper();

    public ApiClient(int port) {
        this.baseUrl = "http://" + ApiDefaults.HOST + ":" + port;
    }

    public boolean isServiceAvailable() {
        try {
            get(ApiPaths.HEALTH, Object.class);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public StatusDto status() {
        return get(ApiPaths.STATUS, StatusDto.class);
    }

    public SettingsDto settings() {
        return get(ApiPaths.SETTINGS, SettingsDto.class);
    }

    public SettingsDto updateSettings(SettingsDto settings) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + ApiPaths.SETTINGS))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(settings)))
                    .build();
            return send(request, SettingsDto.class);
        } catch (IOException e) {
            throw new ServiceUnavailableException(e);
        }
    }

    public ReportData report(ReportType type, LocalDate from, LocalDate to) {
        return get(ApiPaths.REPORTS + type.id() + "?from=" + from + "&to=" + to, ReportData.class);
    }

    // ---------- Допоміжні методи ----------

    private <T> T get(String path, Class<T> type) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        return send(request, type);
    }

    private <T> T send(HttpRequest request, Class<T> type) {
        HttpResponse<byte[]> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new ServiceUnavailableException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException(e);
        }
        try {
            if (response.statusCode() >= 400) {
                ErrorDto error = json.readValue(response.body(), ErrorDto.class);
                throw new ApiException(error.error());
            }
            return json.readValue(response.body(), type);
        } catch (IOException e) {
            throw new ApiException("Некоректна відповідь сервісу: " + e.getMessage());
        }
    }
}
