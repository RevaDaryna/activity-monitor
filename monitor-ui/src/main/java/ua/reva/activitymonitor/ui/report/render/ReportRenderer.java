package ua.reva.activitymonitor.ui.report.render;

import java.util.List;

/**
 * Спосіб виведення звіту - "реалізація" в патерні Bridge.
 *
 * Містить лише прості операції: почати, додати рядок даних, додати серію для графіка, завершити.
 * Звіт (абстракція) складає з цих операцій своє представлення, не знаючи, чи вийде з цього
 * графік JavaFX, таблиця чи текст CSV.
 *
 * @param <R> результат: елемент інтерфейсу (Node) для графіка й таблиці або String для CSV
 */
public interface ReportRenderer<R> {

    /** Початок звіту: заголовок, період і назви стовпців (перший - для підписів рядків). */
    void begin(String title, String period, List<String> columns);

    /** Рядок даних: підпис і значення для решти стовпців (null - значення відсутнє). */
    void row(String label, List<Double> values);

    /** Серія для графіка: назва, вид графіка, підписи по осі X і значення. */
    void series(String name, ChartKind kind, List<String> labels, List<Double> values);

    /** Завершує побудову і повертає результат. */
    R end();
}
