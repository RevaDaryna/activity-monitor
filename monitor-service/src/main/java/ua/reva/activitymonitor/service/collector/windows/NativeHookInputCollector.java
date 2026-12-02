package ua.reva.activitymonitor.service.collector.windows;

import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import com.github.kwhat.jnativehook.mouse.NativeMouseEvent;
import com.github.kwhat.jnativehook.mouse.NativeMouseListener;
import com.github.kwhat.jnativehook.mouse.NativeMouseMotionListener;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import ua.reva.activitymonitor.service.collector.InputCollector;
import ua.reva.activitymonitor.service.collector.InputCounts;

/**
 * Лічильники клавіатури й миші через глобальні хуки JNativeHook.
 *
 * ПРИВАТНІСТЬ (НФВ-1): обробники подій клавіатури НЕ звертаються до об'єкта події,
 * тобто код клавіші чи символ ніколи не читаються. Ми лише збільшуємо лічильник.
 *
 * Рахуємо ВІДПУСКАННЯ клавіш, а не натискання: якщо клавішу затиснути, Windows надсилає
 * багато повторних "натискань", а відпускання завжди одне. Так одне фізичне натискання = 1.
 *
 * Події надходять в окремому потоці JNativeHook, а drainCounts() викликає планувальник
 * з іншого потоку, тому лічильники зроблено атомарними (AtomicLong).
 */
class NativeHookInputCollector implements InputCollector,
        NativeKeyListener, NativeMouseListener, NativeMouseMotionListener {

    private final AtomicLong keyPresses = new AtomicLong();
    private final AtomicLong mouseClicks = new AtomicLong();
    private final AtomicLong mouseDistance = new AtomicLong();

    // Остання позиція курсора. Змінюється лише в потоці подій JNativeHook.
    private int lastX;
    private int lastY;
    private boolean hasLastPosition;

    @Override
    public void start() {
        // JNativeHook за замовчуванням пише в журнал кожну подію; вимикаємо це.
        Logger.getLogger(GlobalScreen.class.getPackage().getName()).setLevel(Level.WARNING);
        Logger.getLogger(GlobalScreen.class.getPackage().getName()).setUseParentHandlers(false);
        try {
            GlobalScreen.registerNativeHook();
        } catch (NativeHookException e) {
            throw new IllegalStateException("Cannot register global keyboard/mouse hook", e);
        }
        GlobalScreen.addNativeKeyListener(this);
        GlobalScreen.addNativeMouseListener(this);
        GlobalScreen.addNativeMouseMotionListener(this);
    }

    @Override
    public void stop() {
        GlobalScreen.removeNativeKeyListener(this);
        GlobalScreen.removeNativeMouseListener(this);
        GlobalScreen.removeNativeMouseMotionListener(this);
        try {
            GlobalScreen.unregisterNativeHook();
        } catch (NativeHookException e) {
            // Сервіс і так завершується; хук буде знято операційною системою.
        }
    }

    @Override
    public InputCounts drainCounts() {
        return new InputCounts(
                keyPresses.getAndSet(0),
                mouseClicks.getAndSet(0),
                mouseDistance.getAndSet(0));
    }

    // ---------- Клавіатура: параметр event навмисно не використовується ----------

    @Override
    public void nativeKeyPressed(NativeKeyEvent event) {
        // Не рахуємо: затиснута клавіша дає повторні натискання.
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent event) {
        keyPresses.incrementAndGet();
    }

    @Override
    public void nativeKeyTyped(NativeKeyEvent event) {
        // Не використовується: тут був би доступний символ, а ми його свідомо не читаємо.
    }

    // ---------- Миша ----------

    @Override
    public void nativeMousePressed(NativeMouseEvent event) {
        mouseClicks.incrementAndGet();
    }

    @Override
    public void nativeMouseReleased(NativeMouseEvent event) {
    }

    @Override
    public void nativeMouseClicked(NativeMouseEvent event) {
        // Не рахуємо: клік уже врахований у nativeMousePressed.
    }

    @Override
    public void nativeMouseMoved(NativeMouseEvent event) {
        addDistance(event.getX(), event.getY());
    }

    @Override
    public void nativeMouseDragged(NativeMouseEvent event) {
        addDistance(event.getX(), event.getY());
    }

    /** Додає до лічильника відстань від попередньої позиції курсора до нової. */
    private void addDistance(int x, int y) {
        if (hasLastPosition) {
            long dx = x - lastX;
            long dy = y - lastY;
            mouseDistance.addAndGet(Math.round(Math.sqrt(dx * dx + dy * dy)));
        }
        lastX = x;
        lastY = y;
        hasLastPosition = true;
    }
}
