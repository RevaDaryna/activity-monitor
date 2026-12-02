package ua.reva.activitymonitor.service.collector;

import java.util.List;
import java.util.Optional;

/** Збирач інформації про вікна. */
public interface WindowCollector {

    /** Активне (переднє) вікно, якщо воно є. Його може не бути, наприклад, на екрані блокування. */
    Optional<WindowInfo> activeWindow();

    /** Усі видимі вікна верхнього рівня. Потрібні, щоб помітити відкриття нового вікна. */
    List<WindowInfo> topLevelWindows();
}
