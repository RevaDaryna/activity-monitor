package ua.reva.activitymonitor.common.api;

/**
 * Поточний стан системи для головного вікна клієнта (ФВ-14).
 *
 * @param cpuPercent           завантаження процесора, %
 * @param ramUsedMb            зайнята пам'ять, МБ
 * @param ramPercent           зайнята пам'ять, %
 * @param idle                 чи користувач зараз вважається відсутнім
 * @param activeProcess        процес активного вікна (або null)
 * @param activeTitle          заголовок активного вікна (або null)
 * @param keyPressesToday      натискань клавіш за сьогодні
 * @param mouseClicksToday     кліків миші за сьогодні
 * @param mouseDistanceToday   відстань миші за сьогодні, px
 */
public record StatusDto(double cpuPercent, long ramUsedMb, double ramPercent,
                        boolean idle, String activeProcess, String activeTitle,
                        long keyPressesToday, long mouseClicksToday, long mouseDistanceToday) {
}
