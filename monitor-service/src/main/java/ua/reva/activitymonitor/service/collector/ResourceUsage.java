package ua.reva.activitymonitor.service.collector;

/**
 * Знімок використання ресурсів у певний момент.
 *
 * @param cpuPercent  завантаження процесора, 0..100
 * @param ramUsedMb   зайнята оперативна пам'ять, МБ
 * @param ramPercent  зайнята оперативна пам'ять, 0..100
 */
public record ResourceUsage(double cpuPercent, long ramUsedMb, double ramPercent) {
}
