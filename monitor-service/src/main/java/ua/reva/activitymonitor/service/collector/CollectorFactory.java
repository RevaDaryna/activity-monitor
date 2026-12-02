package ua.reva.activitymonitor.service.collector;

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
}
