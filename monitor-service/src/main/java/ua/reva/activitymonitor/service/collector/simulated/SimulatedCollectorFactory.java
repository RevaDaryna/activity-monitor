package ua.reva.activitymonitor.service.collector.simulated;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.IdleSource;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.WindowCollector;
import ua.reva.activitymonitor.service.collector.WindowInfo;

/**
 * Конкретна фабрика: створює збирачі, які беруть дані з SimulatedEnvironment, а не з Windows.
 * Використовується в модульних тестах (НФВ-9) і для демонстрації без реального вводу.
 */
public class SimulatedCollectorFactory implements CollectorFactory {

    private final SimulatedEnvironment environment;

    public SimulatedCollectorFactory(SimulatedEnvironment environment) {
        this.environment = environment;
    }

    @Override
    public ResourceCollector createResourceCollector() {
        return environment::resources;
    }

    @Override
    public InputCollector createInputCollector() {
        return new InputCollector() {
            @Override
            public void start() {
                // У симуляції слухати нічого: події "надходять", коли тест викликає pressKey() тощо.
            }

            @Override
            public void stop() {
            }

            @Override
            public InputCounts drainCounts() {
                return environment.drainCounts();
            }
        };
    }

    @Override
    public WindowCollector createWindowCollector() {
        return new WindowCollector() {
            @Override
            public Optional<WindowInfo> activeWindow() {
                return Optional.ofNullable(environment.activeWindow());
            }

            @Override
            public List<WindowInfo> topLevelWindows() {
                return environment.windows();
            }
        };
    }

    @Override
    public IdleSource createIdleSource() {
        return environment::timeSinceLastInput;
    }

    @Override
    public Clock createClock() {
        // Годинник, який показує "час" симульованого середовища.
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return environment.now();
            }
        };
    }
}
