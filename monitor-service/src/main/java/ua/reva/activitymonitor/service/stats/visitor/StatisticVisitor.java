package ua.reva.activitymonitor.service.stats.visitor;

import java.util.Set;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.EventVisitor;

/**
 * Відвідувач, який накопичує статистику і в кінці перетворює її на звіт.
 */
public interface StatisticVisitor extends EventVisitor {

    /** Які види подій потрібні цій статистиці (решту з бази не читаємо). */
    Set<EventKind> requiredKinds();

    /** Формує звіт з накопичених даних. Викликається після обходу всіх подій. */
    ReportData toReport(String period);
}
