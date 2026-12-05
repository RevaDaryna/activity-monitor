package ua.reva.activitymonitor.ui.view;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import ua.reva.activitymonitor.common.report.ReportData;
import ua.reva.activitymonitor.common.report.ReportType;
import ua.reva.activitymonitor.ui.client.ApiClient;
import ua.reva.activitymonitor.ui.report.Reports;
import ua.reva.activitymonitor.ui.report.render.ChartRenderer;
import ua.reva.activitymonitor.ui.report.render.CsvRenderer;
import ua.reva.activitymonitor.ui.report.render.TableRenderer;

/**
 * Вкладка "Звіти" (ФВ-8 ... ФВ-13, сценарії 1 і 3).
 *
 * Дані звіту запитуються в сервісу один раз. Перемикання "Графік / Таблиця" і експорт у CSV
 * використовують ті самі дані з різними способами виведення (Bridge), без повторного запиту.
 */
public class ReportsView {

    private final ApiClient client;

    private final ComboBox<ReportType> type = new ComboBox<>();
    private final DatePicker from = new DatePicker(LocalDate.now().minusDays(6));
    private final DatePicker to = new DatePicker(LocalDate.now());
    private final Button build = new Button("Побудувати");
    private final ToggleButton chartMode = new ToggleButton("Графік");
    private final ToggleButton tableMode = new ToggleButton("Таблиця");
    private final Button export = new Button("Експорт у CSV");
    private final Label message = new Label();
    private final StackPane content = new StackPane(new Label("Оберіть звіт і період, потім натисніть «Побудувати»."));
    private final BorderPane root = new BorderPane();

    private ReportData lastReport;

    public ReportsView(ApiClient client) {
        this.client = client;

        type.getItems().addAll(ReportType.values());
        type.setValue(ReportType.BROWSER_SHARE);
        type.setCellFactory(list -> new TitleCell());
        type.setButtonCell(new TitleCell());
        type.setPrefWidth(380);

        ToggleGroup mode = new ToggleGroup();
        chartMode.setToggleGroup(mode);
        tableMode.setToggleGroup(mode);
        chartMode.setSelected(true);
        mode.selectedToggleProperty().addListener((obs, old, selected) -> {
            if (selected == null) {
                old.setSelected(true); // одна з кнопок має бути вибрана завжди
            } else {
                showLastReport();
            }
        });

        // Сценарій 1, виняток № 2: кінцева дата раніша за початкову - кнопка недоступна.
        build.disableProperty().bind(from.valueProperty().isNull().or(to.valueProperty().isNull())
                .or(javafx.beans.binding.Bindings.createBooleanBinding(
                        () -> from.getValue() != null && to.getValue() != null && to.getValue().isBefore(from.getValue()),
                        from.valueProperty(), to.valueProperty())));
        build.setDefaultButton(true);
        build.setOnAction(e -> buildReport());
        export.setDisable(true);
        export.setOnAction(e -> exportCsv());

        HBox row1 = new HBox(10, new Label("Звіт:"), type);
        row1.setAlignment(Pos.CENTER_LEFT);
        HBox row2 = new HBox(10, new Label("З:"), from, new Label("по:"), to, build);
        row2.setAlignment(Pos.CENTER_LEFT);
        HBox row3 = new HBox(10, new Label("Вигляд:"), chartMode, tableMode, export, message);
        row3.setAlignment(Pos.CENTER_LEFT);

        VBox top = new VBox(10, row1, row2, row3);
        top.setPadding(new Insets(16, 16, 8, 16));
        content.setPadding(new Insets(8, 16, 16, 16));
        root.setTop(top);
        root.setCenter(content);
    }

    public Node node() {
        return root;
    }

    private void buildReport() {
        ReportType selected = type.getValue();
        LocalDate start = from.getValue();
        LocalDate end = to.getValue();
        message.setText("Завантаження...");
        setMessageStyle(true);
        Async.run(() -> client.report(selected, start, end),
                report -> {
                    lastReport = report;
                    message.setText("");
                    export.setDisable(report.rows().isEmpty());
                    showLastReport();
                },
                error -> {
                    message.setText(error.getMessage());
                    setMessageStyle(false);
                });
    }

    /** Показує вже отриманий звіт обраним способом: тут і працює Bridge. */
    private void showLastReport() {
        if (lastReport == null) {
            return;
        }
        if (lastReport.rows().isEmpty()) {
            content.getChildren().setAll(new Label("Немає даних за вибраний період"));
            return;
        }
        Node view = chartMode.isSelected()
                ? Reports.create(lastReport.type(), new ChartRenderer()).render(lastReport)
                : Reports.create(lastReport.type(), new TableRenderer()).render(lastReport);
        content.getChildren().setAll(view);
    }

    /** Сценарій 3: експорт поточного звіту в CSV-файл. */
    private void exportCsv() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Зберегти звіт у CSV");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"));
        chooser.setInitialFileName(lastReport.type().id() + "_" + from.getValue() + "_" + to.getValue() + ".csv");
        File file = chooser.showSaveDialog(root.getScene().getWindow());
        if (file == null) {
            return; // користувач скасував збереження
        }
        String csv = Reports.create(lastReport.type(), new CsvRenderer()).render(lastReport);
        try {
            // BOM на початку файлу підказує Excel, що текст у кодуванні UTF-8 (інакше кирилиця зламається).
            Files.writeString(file.toPath(), "﻿" + csv, StandardCharsets.UTF_8);
            message.setText("Збережено: " + file.getAbsolutePath());
            setMessageStyle(true);
        } catch (IOException e) {
            message.setText("Не вдалося зберегти файл: " + e.getMessage());
            setMessageStyle(false);
        }
    }

    private void setMessageStyle(boolean ok) {
        message.getStyleClass().removeAll("ok", "error");
        message.getStyleClass().add(ok ? "ok" : "error");
    }

    /** Показує в списку назву звіту українською замість назви константи. */
    private static final class TitleCell extends ListCell<ReportType> {
        @Override
        protected void updateItem(ReportType item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty || item == null ? null : item.title());
        }
    }
}
