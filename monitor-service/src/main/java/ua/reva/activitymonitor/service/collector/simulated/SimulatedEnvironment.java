package ua.reva.activitymonitor.service.collector.simulated;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import ua.reva.activitymonitor.service.collector.InputCounts;
import ua.reva.activitymonitor.service.collector.ResourceUsage;
import ua.reva.activitymonitor.service.collector.WindowInfo;

/**
 * Вигаданий "комп'ютер" для тестів і демонстрації.
 *
 * Усі збирачі однієї SimulatedCollectorFactory читають стан саме з цього об'єкта.
 * Тому вони узгоджені: якщо тест "натискає клавішу", то і лічильник клавіш зростає,
 * і час від останнього вводу обнуляється. Саме таку узгодженість і забезпечує Abstract Factory.
 */
public class SimulatedEnvironment {

    private Instant now = Instant.parse("2026-12-01T09:00:00Z");
    private Instant lastInput = now;

    private ResourceUsage resources = new ResourceUsage(10.0, 4096, 25.0);

    private long keyPresses;
    private long mouseClicks;
    private long mouseDistancePx;

    private final List<WindowInfo> windows = new ArrayList<>();
    private WindowInfo activeWindow;
    private long nextHandle = 1;

    // ---------- Керування станом (викликають тести або демо) ----------

    /** Переводить годинник уперед, не створюючи вводу. Так моделюється відсутність користувача. */
    public synchronized void advance(Duration duration) {
        now = now.plus(duration);
    }

    public synchronized void pressKey() {
        keyPresses++;
        lastInput = now;
    }

    public synchronized void click() {
        mouseClicks++;
        lastInput = now;
    }

    public synchronized void moveMouse(long distancePx) {
        mouseDistancePx += distancePx;
        lastInput = now;
    }

    public synchronized void setResources(ResourceUsage usage) {
        this.resources = usage;
    }

    /** Відкриває нове вікно і робить його активним. */
    public synchronized WindowInfo openWindow(String processName, String title) {
        WindowInfo window = new WindowInfo(nextHandle++, processName, title);
        windows.add(window);
        activeWindow = window;
        return window;
    }

    public synchronized void activate(WindowInfo window) {
        activeWindow = window;
    }

    // ---------- Читання стану (викликають збирачі) ----------

    synchronized Instant now() {
        return now;
    }

    synchronized Duration timeSinceLastInput() {
        return Duration.between(lastInput, now);
    }

    synchronized ResourceUsage resources() {
        return resources;
    }

    /** Повертає накопичені лічильники і обнуляє їх. */
    synchronized InputCounts drainCounts() {
        InputCounts counts = new InputCounts(keyPresses, mouseClicks, mouseDistancePx);
        keyPresses = 0;
        mouseClicks = 0;
        mouseDistancePx = 0;
        return counts;
    }

    synchronized WindowInfo activeWindow() {
        return activeWindow;
    }

    synchronized List<WindowInfo> windows() {
        return List.copyOf(windows);
    }
}
