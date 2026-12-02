package ua.reva.activitymonitor.service;

import java.time.Duration;
import ua.reva.activitymonitor.common.ApiDefaults;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.IdleSource;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.WindowCollector;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedCollectorFactory;
import ua.reva.activitymonitor.service.collector.simulated.SimulatedEnvironment;

/**
 * Точка входу сервісу збору даних.
 * Поки що демонструє роботу збирачів на симульованих даних.
 * У наступному кроці тут з'явиться вибір фабрики: Windows або симуляція.
 */
public final class ServiceApp {

    public static void main(String[] args) {
        System.out.println("Activity Monitor service, API: " + ApiDefaults.HOST + ":" + ApiDefaults.PORT);

        SimulatedEnvironment env = new SimulatedEnvironment();
        CollectorFactory factory = new SimulatedCollectorFactory(env);
        printOneSample(factory, env);
    }

    /** Імітує трохи активності користувача і виводить, що побачили збирачі. */
    private static void printOneSample(CollectorFactory factory, SimulatedEnvironment env) {
        ResourceCollector resources = factory.createResourceCollector();
        InputCollector input = factory.createInputCollector();
        WindowCollector windows = factory.createWindowCollector();
        IdleSource idle = factory.createIdleSource();

        env.openWindow("chrome.exe", "Google");
        env.pressKey();
        env.click();
        env.moveMouse(320);
        env.advance(Duration.ofSeconds(40));

        System.out.println("Resources:     " + resources.sample());
        System.out.println("Input:         " + input.drainCounts());
        System.out.println("Active window: " + windows.activeWindow().orElse(null));
        System.out.println("Idle for:      " + idle.timeSinceLastInput().toSeconds() + " s");
    }
}
