package ua.reva.activitymonitor.ui.report.render;

/** Вид графіка. Вибирає звіт (абстракція); табличне і CSV-виведення цей вид ігнорують. */
public enum ChartKind {
    BAR, STACKED_BAR, LINE, PIE
}
