package ua.reva.activitymonitor.service.activity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import ua.reva.activitymonitor.service.collector.IdleSource;
import ua.reva.activitymonitor.service.collector.WindowCollector;
import ua.reva.activitymonitor.service.collector.WindowInfo;
import ua.reva.activitymonitor.service.storage.ActivityRepository;

/**
 * Облік активності користувача: сесії вікон, періоди простою, відкриття вікон.
 *
 * Метод tick() викликається приблизно раз на секунду. Поки користувач активний, ведеться
 * сесія поточного вікна, а при перемиканні на інше вікно відкривається нова. Якщо вводу
 * немає довше порогу, сесії не ведуться, а записується період простою.
 */
public class ActivityTracker {

    private final WindowCollector windows;
    private final IdleSource idleSource;
    private final Clock clock;
    private final ActivityRepository repository;

    /** Поріг простою. Змінюється командою UpdateSettingsTask; volatile, бо читається і з потоку API. */
    private volatile Duration idleThreshold;

    // volatile: стан читає потік API, а змінює потік планувальника.
    private volatile boolean idle;
    private Long currentIdleId;

    private volatile WindowInfo currentWindow;
    private Long currentSessionId;

    private final Set<Long> knownWindowHandles = new HashSet<>();
    private boolean windowsInitialized;

    public ActivityTracker(WindowCollector windows, IdleSource idleSource, Clock clock,
                           ActivityRepository repository, Duration idleThreshold) {
        this.windows = windows;
        this.idleSource = idleSource;
        this.clock = clock;
        this.repository = repository;
        this.idleThreshold = idleThreshold;
    }

    /** Один крок обліку. Викликається періодично. */
    public synchronized void tick() {
        Instant now = clock.instant();
        Duration sinceLastInput = idleSource.timeSinceLastInput();
        Instant lastInputAt = now.minus(sinceLastInput);
        boolean userAbsent = sinceLastInput.compareTo(idleThreshold) >= 0;

        // Момент, з якого починається нова сесія. Зазвичай це "зараз", але якщо користувач
        // щойно повернувся, сесія починається з моменту його першого вводу
        Instant sessionStart = now;

        if (!idle && userAbsent) {
            startIdle(lastInputAt);
        } else if (idle && !userAbsent) {
            endIdle(lastInputAt);
            sessionStart = lastInputAt;
        }

        if (!idle) {
            trackActiveWindow(sessionStart);
        }
        detectOpenedWindows(now);
    }

    /** Завершує облік під час зупинки сервісу: закриває відкриту сесію або простій. */
    public synchronized void stop() {
        Instant now = clock.instant();
        closeCurrentSession(now);
        if (idle && currentIdleId != null) {
            repository.closeIdlePeriod(currentIdleId, now);
            currentIdleId = null;
        }
    }

    public boolean isIdle() {
        return idle;
    }

    public Optional<WindowInfo> currentWindow() {
        return Optional.ofNullable(currentWindow);
    }

    public Duration idleThreshold() {
        return idleThreshold;
    }

    /** Новий поріг застосовується з наступного виклику tick(), без перезапуску. */
    public void setIdleThreshold(Duration idleThreshold) {
        this.idleThreshold = idleThreshold;
    }

    private void startIdle(Instant lastInputAt) {
        closeCurrentSession(lastInputAt);
        currentIdleId = repository.openIdlePeriod(lastInputAt);
        idle = true;
        System.out.println("[tracker] idle since " + lastInputAt);
    }

    private void endIdle(Instant returnedAt) {
        repository.closeIdlePeriod(currentIdleId, returnedAt);
        currentIdleId = null;
        idle = false;
        System.out.println("[tracker] user returned at " + returnedAt);
    }

    private void trackActiveWindow(Instant at) {
        Optional<WindowInfo> active = windows.activeWindow();
        if (active.isPresent() && isSameWindow(active.get(), currentWindow)) {
            return; // те саме вікно: сесія триває
        }
        closeCurrentSession(at);
        active.ifPresent(window -> {
            currentWindow = window;
            currentSessionId = repository.openWindowSession(window.processName(), window.title(), at);
            System.out.println("[tracker] session: " + window.processName() + " - " + window.title());
        });
    }

    /**
     * Те саме вікно = той самий дескриптор і процес. Зміну заголовка (наприклад, інша вкладка браузера)
     * не вважаємо новою сесією, інакше їх були б тисячі на день.
     */
    private static boolean isSameWindow(WindowInfo a, WindowInfo b) {
        return b != null && a.handle() == b.handle() && a.processName().equals(b.processName());
    }

    private void closeCurrentSession(Instant end) {
        if (currentSessionId != null) {
            repository.closeWindowSession(currentSessionId, end);
        }
        currentSessionId = null;
        currentWindow = null;
    }

    /** Порівнює список вікон із попереднім; нові дескриптори означають відкриття нових вікон. */
    private void detectOpenedWindows(Instant now) {
        List<WindowInfo> current = windows.topLevelWindows();
        Set<Long> currentHandles = new HashSet<>();
        for (WindowInfo window : current) {
            currentHandles.add(window.handle());
            // Під час першого виклику всі вікна вже були відкриті до старту сервісу: їх не записуємо.
            if (windowsInitialized && !knownWindowHandles.contains(window.handle())) {
                repository.recordWindowOpened(window.processName(), window.title(), now);
            }
        }
        knownWindowHandles.clear();
        knownWindowHandles.addAll(currentHandles);
        windowsInitialized = true;
    }
}
