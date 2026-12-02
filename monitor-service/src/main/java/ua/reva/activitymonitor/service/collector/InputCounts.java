package ua.reva.activitymonitor.service.collector;

/**
 * Лічильники вводу за інтервал. Містить лише КІЛЬКІСТЬ дій, а не їхній зміст (НФВ-1):
 * тут немає і не може бути кодів клавіш чи введених символів.
 *
 * @param keyPresses      кількість натискань клавіш
 * @param mouseClicks     кількість натискань кнопок миші
 * @param mouseDistancePx відстань, яку пройшов курсор, у пікселях
 */
public record InputCounts(long keyPresses, long mouseClicks, long mouseDistancePx) {

    public static final InputCounts ZERO = new InputCounts(0, 0, 0);
}
