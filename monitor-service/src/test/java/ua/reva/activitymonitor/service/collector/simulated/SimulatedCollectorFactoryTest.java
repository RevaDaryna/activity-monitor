package ua.reva.activitymonitor.service.collector.simulated;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import ua.reva.activitymonitor.service.collector.CollectorFactory;
import ua.reva.activitymonitor.service.collector.IdleSource;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.WindowCollector;
import ua.reva.activitymonitor.service.collector.WindowInfo;

class SimulatedCollectorFactoryTest {

    private final SimulatedEnvironment env = new SimulatedEnvironment();
    private final CollectorFactory factory = new SimulatedCollectorFactory(env);

    @Test
    void inputCountsAreDrainedAndReset() {
        InputCollector input = factory.createInputCollector();
        env.pressKey();
        env.pressKey();
        env.click();
        env.moveMouse(150);

        assertEquals(new InputCounts(2, 1, 150), input.drainCounts());
        // Після зчитування лічильники мають обнулитися, щоб наступний інтервал рахувався з нуля.
        assertEquals(InputCounts.ZERO, input.drainCounts());
    }

    @Test
    void idleSourceAndInputCollectorShareTheSameEnvironment() {
        // Перевіряємо узгодженість сімейства: ввід через один збирач впливає на інший.
        IdleSource idle = factory.createIdleSource();

        env.advance(Duration.ofMinutes(7));
        assertEquals(Duration.ofMinutes(7), idle.timeSinceLastInput());

        env.pressKey();
        assertEquals(Duration.ZERO, idle.timeSinceLastInput());
    }

    @Test
    void windowCollectorSeesOpenedAndActivatedWindows() {
        WindowCollector windows = factory.createWindowCollector();
        WindowInfo browser = env.openWindow("chrome.exe", "Google");
        WindowInfo editor = env.openWindow("Code.exe", "ServiceApp.java");

        assertEquals(editor, windows.activeWindow().orElseThrow());
        env.activate(browser);
        assertEquals(browser, windows.activeWindow().orElseThrow());
        assertTrue(windows.topLevelWindows().containsAll(java.util.List.of(browser, editor)));
    }
}
