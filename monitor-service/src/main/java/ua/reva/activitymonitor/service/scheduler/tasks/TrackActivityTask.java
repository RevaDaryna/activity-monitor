package ua.reva.activitymonitor.service.scheduler.tasks;

import ua.reva.activitymonitor.service.activity.ActivityTracker;
import ua.reva.activitymonitor.service.scheduler.MonitorTask;

/** Команда: один крок обліку активності (вікна, простій). Виконується щосекунди. */
public class TrackActivityTask implements MonitorTask {

    private final ActivityTracker tracker;

    public TrackActivityTask(ActivityTracker tracker) {
        this.tracker = tracker;
    }

    @Override
    public String name() {
        return "track-activity";
    }

    @Override
    public void execute() {
        tracker.tick();
    }
}
