package ua.reva.activitymonitor.ui.report.render;

import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import ua.reva.activitymonitor.common.report.ReportRow;

/** Виведення звіту таблицею JavaFX. Серії для графіка ігнорує: у таблиці показуються всі рядки. */
public class TableRenderer implements ReportRenderer<Node> {

    private final TableView<ReportRow> table = new TableView<>();
    private final List<ReportRow> rows = new ArrayList<>();

    @Override
    public void begin(String title, String period, List<String> columns) {
        TableColumn<ReportRow, String> labelColumn = new TableColumn<>(columns.get(0));
        labelColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().label()));
        labelColumn.setPrefWidth(220);
        table.getColumns().add(labelColumn);

        for (int i = 1; i < columns.size(); i++) {
            int index = i - 1; // індекс у списку значень рядка
            TableColumn<ReportRow, String> column = new TableColumn<>(columns.get(i));
            column.setCellValueFactory(cell -> {
                Double value = cell.getValue().values().get(index);
                return new SimpleStringProperty(value == null ? "—" : CsvRenderer.format(value));
            });
            column.setPrefWidth(190);
            column.setStyle("-fx-alignment: CENTER-RIGHT;");
            table.getColumns().add(column);
        }
    }

    @Override
    public void row(String label, List<Double> values) {
        rows.add(new ReportRow(label, values));
    }

    @Override
    public void series(String name, ChartKind kind, List<String> labels, List<Double> values) {
        // Таблиця показує всі рядки; окремі серії не потрібні.
    }

    @Override
    public Node end() {
        table.setItems(FXCollections.observableArrayList(rows));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        return table;
    }
}
