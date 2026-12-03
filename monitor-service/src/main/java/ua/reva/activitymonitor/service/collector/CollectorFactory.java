package ua.reva.activitymonitor.service.collector;

import java.time.Clock;

/**
 * Абстрактна фабрика збирачів (патерн Abstract Factory).
 *
 * Кожна реалізація створює УЗГОДЖЕНЕ сімейство збирачів для одного середовища:
 * WindowsCollectorFactory працює зі справжньою ОС, SimulatedCollectorFactory з вигаданими даними.
 * Решта сервісу знає лише цей інтерфейс, тому не залежить від того, звідки беруться дані.
 */
public interface CollectorFactory {

    ResourceCollector createResourceCollector();

    InputCollector createInputCollector();

    WindowCollector createWindowCollector();

    IdleSource createIdleSource();

    /**
     * Годинник того самого середовища. Для Windows це системний час, для симуляції вигаданий,
     * який тест може "перемотати". Без цього час простою (з IdleSource) і час подій
     * бралися б із різних "світів" і не збігалися б.
     */
    Clock createClock();
}
