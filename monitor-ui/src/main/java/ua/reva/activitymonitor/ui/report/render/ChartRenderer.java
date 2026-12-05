package ua.reva.activitymonitor.ui.report.render;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.StackedBarChart;
import javafx.scene.chart.XYChart;

/** Виведення звіту графіком JavaFX. Вид графіка визначає звіт через серії; рядки тут не потрібні. */
public class ChartRenderer implements ReportRenderer<Node> {

    private record Series(String name, ChartKind kind, List<String> labels, List<Double> values) {
    }

    private final List<Series> series = new ArrayList<>();
    private String title;

    @Override
    public void begin(String title, String period, List<String> columns) {
        this.title = title + " (" + period + ")";
    }

    @Override
    public void row(String label, List<Double> values) {
        // Графік будується із серій, а не з рядків таблиці.
    }

    @Override
    public void series(String name, ChartKind kind, List<String> labels, List<Double> values) {
        series.add(new Series(name, kind, labels, values));
    }

    @Override
    public Node end() {
        ChartKind kind = series.isEmpty() ? ChartKind.BAR : series.get(0).kind();
        return switch (kind) {
            case PIE -> pieChart();
            case LINE -> withSeries(new LineChart<>(new CategoryAxis(), new NumberAxis()));
            case STACKED_BAR -> withSeries(new StackedBarChart<>(new CategoryAxis(), new NumberAxis()));
            case BAR -> withSeries(new BarChart<>(new CategoryAxis(), new NumberAxis()));
        };
    }

    private Node pieChart() {
        PieChart chart = new PieChart();
        Series first = series.get(0);
        for (int i = 0; i < first.labels().size(); i++) {
            double value = first.values().get(i);
            chart.getData().add(new PieChart.Data(
                    first.labels().get(i) + " (" + CsvRenderer.format(value) + ")", value));
        }
        chart.setTitle(title);
        chart.setLegendVisible(true);
        return chart;
    }

    private Node withSeries(XYChart<String, Number> chart) {
        for (Series s : series) {
            XYChart.Series<String, Number> chartSeries = new XYChart.Series<>();
            chartSeries.setName(s.name());
            for (int i = 0; i < s.labels().size(); i++) {
                Double value = s.values().get(i);
                chartSeries.getData().add(new XYChart.Data<>(s.labels().get(i), value == null ? 0 : value));
            }
            chart.getData().add(chartSeries);
        }
        chart.setTitle(title);
        chart.setAnimated(false);
        return chart;
    }
}
