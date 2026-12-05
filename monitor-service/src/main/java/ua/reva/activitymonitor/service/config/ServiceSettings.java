package ua.reva.activitymonitor.service.config;

import java.time.Duration;
import ua.reva.activitymonitor.common.api.SettingsDto;

/**
 * Поточні налаштування сервісу в пам'яті.
 * Змінюються лише командою UpdateSettingsTask (у потоці планувальника), а читаються з різних потоків,
 * тому поле volatile: кожен потік бачить останнє записане значення.
 */
public class ServiceSettings {

    private volatile SettingsDto current;

    public ServiceSettings(SettingsDto initial) {
        this.current = initial;
    }

    public SettingsDto get() {
        return current;
    }

    public void set(SettingsDto settings) {
        this.current = settings;
    }

    public Duration idleThreshold() {
        return Duration.ofMinutes(current.idleThresholdMinutes());
    }

    public Duration sampleInterval() {
        return Duration.ofSeconds(current.sampleIntervalSeconds());
    }

    public Duration retention() {
        return Duration.ofDays(current.retentionDays());
    }
}
