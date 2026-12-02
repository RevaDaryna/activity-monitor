package ua.reva.activitymonitor.service.collector.windows;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinUser;
import java.time.Duration;
import ua.reva.activitymonitor.service.collector.IdleSource;

/**
 * Час від останнього вводу через функцію Windows GetLastInputInfo.
 *
 * Windows сама пам'ятає момент останньої події клавіатури чи миші (у мілісекундах від запуску системи).
 * Ми віднімаємо його від поточного часу GetTickCount. Обидва значення 32-бітні і приблизно
 * раз на 49,7 доби "перескакують" через нуль, тому різницю беремо як беззнакову.
 *
 * Функція працює лише в сеансі користувача. Саме тому сервіс не можна робити службою Windows.
 */
class WinApiIdleSource implements IdleSource {

    @Override
    public Duration timeSinceLastInput() {
        WinUser.LASTINPUTINFO info = new WinUser.LASTINPUTINFO();
        if (!User32.INSTANCE.GetLastInputInfo(info)) {
            return Duration.ZERO;
        }
        long now = Integer.toUnsignedLong(Kernel32.INSTANCE.GetTickCount());
        long last = Integer.toUnsignedLong(info.dwTime);
        long idleMillis = (now - last) & 0xFFFFFFFFL;
        return Duration.ofMillis(idleMillis);
    }
}
