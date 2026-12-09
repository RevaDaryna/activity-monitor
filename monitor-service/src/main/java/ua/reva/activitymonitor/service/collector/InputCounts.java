package ua.reva.activitymonitor.service.collector;

/**
 * Лічильники вводу за інтервал. Містить лише кількість дій, а не їхній зміст
 *
 * @param keyPresses      кількість натискань клавіш
 * @param mouseClicks     кількість натискань кнопок миші
 * @param mouseDistancePx відстань, яку пройшов курсор, у пікселях
 */
public record InputCounts(long keyPresses, long mouseClicks, long mouseDistancePx) {

    public static final InputCounts ZERO = new InputCounts(0, 0, 0);
}
