package ua.reva.activitymonitor.common.report;

import java.util.List;

/**
 * Готовий звіт у нейтральному вигляді: заголовок, назви стовпців і рядки.
 *
 * Звіт нічого не знає про те, як його покажуть: графіком, таблицею чи CSV-файлом.
 * Саме це дозволяє клієнту вибирати спосіб виведення окремо від типу звіту (патерн Bridge).
 *
 * @param type      тип звіту
 * @param title     заголовок для показу
 * @param period    опис періоду, наприклад "01.12.2026 – 03.12.2026"
 * @param columns   назви стовпців; перший стовпець - для підписів рядків
 * @param rows      рядки звіту
 */
public record ReportData(ReportType type, String title, String period,
                         List<String> columns, List<ReportRow> rows) {
    // Навмисно без методу isEmpty(): бібліотека JSON прийняла б його за поле "empty"
    // і не змогла б прочитати звіт назад. Порожній звіт перевіряється через rows().isEmpty().
}
