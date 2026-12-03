package ua.reva.activitymonitor.service.stats.event;

/**
 * Подія з історії активності (елемент у патерні Visitor).
 *
 * Метод accept реалізує "подвійну диспетчеризацію": подія сама викликає той метод
 * відвідувача, що відповідає її конкретному типу. Завдяки цьому статистикам
 * не потрібні перевірки instanceof, а класи подій не змінюються, коли додається нова статистика.
 */
public sealed interface ActivityEvent
        permits ResourceSampleEvent, InputSampleEvent, WindowSessionEvent, IdlePeriodEvent {

    void accept(EventVisitor visitor);
}
