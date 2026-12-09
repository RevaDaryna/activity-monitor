package ua.reva.activitymonitor.service.scheduler;

/**
 * Команда (патерн Command): одна дія сервісу, оформлена як об'єкт.
 */
public interface MonitorTask {

    /** Коротка назва для журналу, наприклад "collect-sample". */
    String name();

    /** Виконує дію. Виняток означає невдачу; планувальник спробує ще раз. */
    void execute();
}
