package ua.reva.activitymonitor.service.stats.visitor;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.TreeMap;

/** Допоміжні обчислення з тривалостями для статистик. */
final class Durations {

    private Durations() {
    }

    /** Тривалість у годинах, округлена до сотих. */
    static double hours(Duration duration) {
        return round2(duration.toMillis() / 3_600_000.0);
    }

    /** Частка part від total у відсотках, округлена до десятих. */
    static double percent(Duration part, Duration total) {
        if (total.isZero()) {
            return 0.0;
        }
        return Math.round(part.toMillis() * 1000.0 / total.toMillis()) / 10.0;
    }

    static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * Розбиває інтервал [start, end) на частини по календарних днях місцевого часу.
     * Потрібно, щоб сесія з 23:30 до 00:30 дала по 30 хвилин двом різним дням.
     */
    static Map<LocalDate, Duration> splitByDay(Instant start, Instant end, ZoneId zone) {
        Map<LocalDate, Duration> result = new TreeMap<>();
        Instant cursor = start;
        while (cursor.isBefore(end)) {
            LocalDate day = cursor.atZone(zone).toLocalDate();
            Instant nextMidnight = ZonedDateTime.of(day.plusDays(1).atStartOfDay(), zone).toInstant();
            Instant pieceEnd = nextMidnight.isBefore(end) ? nextMidnight : end;
            result.merge(day, Duration.between(cursor, pieceEnd), Duration::plus);
            cursor = pieceEnd;
        }
        return result;
    }
}
