package ua.reva.activitymonitor.service.scheduler.tasks;

import ua.reva.activitymonitor.common.api.SettingsDto;
import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.config.ServiceSettings;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;
import ua.reva.activitymonitor.service.storage.SettingsRepository;

/**
 * Команда: застосувати нові налаштування, отримані від клієнта через API (ФВ-7).
 *
 * API не змінює налаштування сам, а ставить цю команду в чергу планувальника.
 * Так запис у базу і зміна стану трекера відбуваються в тому самому потоці,
 * що й решта команд, без одночасного доступу.
 */
public class UpdateSettingsTask implements MonitorTask {

    private final SettingsDto newSettings;
    private final ServiceSettings settings;
    private final SettingsRepository repository;
    private final ActivityTracker tracker;

    public UpdateSettingsTask(SettingsDto newSettings, ServiceSettings settings,
                              SettingsRepository repository, ActivityTracker tracker) {
        this.newSettings = newSettings;
        this.settings = settings;
        this.repository = repository;
        this.tracker = tracker;
    }

    @Override
    public String name() {
        return "update-settings";
    }

    @Override
    public void execute() {
        repository.save(newSettings);
        settings.set(newSettings);
        tracker.setIdleThreshold(settings.idleThreshold()); // діє з наступного кроку обліку
        System.out.println("[settings] applied " + newSettings);
    }
}
