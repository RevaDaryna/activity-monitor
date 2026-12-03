package ua.reva.activitymonitor.service.stats.visitor;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportRow;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.service.stats.event.EventKind;
import ua.reva.activitymonitor.service.stats.event.ResourceSampleEvent;

/**
 * ФВ-9: середнє завантаження процесора для кожної години доби (00:00 ... 23:00)
 * за весь період. Години, за які немає жодного знімка, у звіт не потрапляють.
 */
public class CpuByHourVisitor implements StatisticVisitor {

    private final ZoneId zone;
    private final double[] sum = new double[24];
    private final long[] count = new long[24];

    public CpuByHourVisitor(ZoneId zone) {
        this.zone = zone;
    }

    @Override
    public Set<EventKind> requiredKinds() {
        return Set.of(EventKind.RESOURCE_SAMPLE);
    }

    @Override
    public void visit(ResourceSampleEvent event) {
        int hour = event.ts().atZone(zone).getHour();
        sum[hour] += event.cpuPercent();
        count[hour]++;
    }

    @Override
    public ReportData toReport(String period) {
        List<ReportRow> rows = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            if (count[hour] > 0) {
                double average = Math.round(sum[hour] / count[hour] * 10.0) / 10.0;
                rows.add(new ReportRow(String.format("%02d:00", hour), List.of(average, (double) count[hour])));
            }
        }
        return new ReportData(ReportType.CPU_BY_HOUR, ReportType.CPU_BY_HOUR.title(), period,
                List.of("Година", "Середнє завантаження CPU, %", "Кількість знімків"), rows);
    }
}
