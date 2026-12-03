package ua.reva.activitymonitor.service.collector.windows;

import java.time.Clock;

import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.IdleSource;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.WindowCollector;

/**
 * Конкретна фабрика для Windows: усі збирачі працюють зі справжньою операційною системою.
 * Використовується під час звичайної роботи сервісу.
 */
public class WindowsCollectorFactory implements CollectorFactory {

    @Override
    public ResourceCollector createResourceCollector() {
        return new OshiResourceCollector();
    }

    @Override
    public InputCollector createInputCollector() {
        return new NativeHookInputCollector();
    }

    @Override
    public WindowCollector createWindowCollector() {
        return new WinApiWindowCollector();
    }

    @Override
    public IdleSource createIdleSource() {
        return new WinApiIdleSource();
    }

    @Override
    public Clock createClock() {
        return Clock.systemUTC();
    }
}
