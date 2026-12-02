package ua.reva.activitymonitor.service.collector;

import java.time.Duration;

/** Джерело інформації про те, скільки часу минуло від останнього вводу користувача. */
public interface IdleSource {

    /** Час, що минув від останнього натискання клавіші, кліку чи руху миші. */
    Duration timeSinceLastInput();
}
