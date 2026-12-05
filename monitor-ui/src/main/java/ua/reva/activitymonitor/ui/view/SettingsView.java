package ua.reva.activitymonitor.ui.view;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import ua.reva.activitymonitor.common.api.SettingsDto;
import ua.reva.activitymonitor.ui.client.ApiClient;

/**
 * Вкладка "Налаштування" (ФВ-7, ФВ-15, сценарій 2).
 * Межі значень беруться з SettingsDto, тобто ті самі, що перевіряє сервіс.
 */
public class SettingsView {

    private final ApiClient client;

    private final Spinner<Integer> idleMinutes = spinner(
            SettingsDto.MIN_IDLE_MINUTES, SettingsDto.MAX_IDLE_MINUTES, SettingsDto.DEFAULTS.idleThresholdMinutes());
    private final Spinner<Integer> intervalSeconds = spinner(
            SettingsDto.MIN_INTERVAL_SECONDS, SettingsDto.MAX_INTERVAL_SECONDS,
            SettingsDto.DEFAULTS.sampleIntervalSeconds());
    private final Spinner<Integer> retentionDays = spinner(
            SettingsDto.MIN_RETENTION_DAYS, SettingsDto.MAX_RETENTION_DAYS, SettingsDto.DEFAULTS.retentionDays());

    private final Button save = new Button("Зберегти");
    private final Label message = new Label();
    private final VBox root;

    public SettingsView(ApiClient client) {
        this.client = client;

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        grid.addRow(0, new Label("Поріг простою, хв (1–60)"), idleMinutes);
        grid.addRow(1, new Label("Інтервал збору, с (1–60)"), intervalSeconds);
        grid.addRow(2, new Label("Термін зберігання даних, днів (1–365)"), retentionDays);

        Label hint = new Label("Якщо протягом заданого порогу немає вводу з клавіатури чи миші, "
                + "час вважається простоєм і не входить до активного часу роботи. "
                + "Нові значення застосовуються одразу, без перезапуску.");
        hint.setWrapText(true);
        hint.setMaxWidth(520);
        hint.getStyleClass().add("caption");

        Label title = new Label("Налаштування");
        title.getStyleClass().add("title");
        save.setDefaultButton(true);
        save.setOnAction(e -> save());

        root = new VBox(16, title, grid, hint, save, message);
        root.setPadding(new Insets(20));
    }

    public Node node() {
        return root;
    }

    /** Завантажує поточні значення з сервісу. Викликається при відкритті вкладки. */
    public void reload() {
        Async.run(client::settings, this::fill, error -> showMessage(false, error.getMessage()));
    }

    private void fill(SettingsDto settings) {
        idleMinutes.getValueFactory().setValue(settings.idleThresholdMinutes());
        intervalSeconds.getValueFactory().setValue(settings.sampleIntervalSeconds());
        retentionDays.getValueFactory().setValue(settings.retentionDays());
        message.setText("");
    }

    private void save() {
        commitTypedValues();
        SettingsDto settings = new SettingsDto(
                idleMinutes.getValue(), intervalSeconds.getValue(), retentionDays.getValue());
        String error = settings.validate();
        if (error != null) {
            showMessage(false, error);
            return;
        }
        save.setDisable(true);
        Async.run(() -> client.updateSettings(settings),
                saved -> {
                    save.setDisable(false);
                    showMessage(true, "Налаштування збережено");
                },
                failure -> {
                    save.setDisable(false);
                    showMessage(false, failure.getMessage());
                });
    }

    /** Значення, набране з клавіатури в Spinner, застосовується лише після Enter; робимо це явно. */
    private void commitTypedValues() {
        for (Spinner<Integer> spinner : java.util.List.of(idleMinutes, intervalSeconds, retentionDays)) {
            try {
                spinner.getValueFactory().setValue(Integer.parseInt(spinner.getEditor().getText().trim()));
            } catch (NumberFormatException e) {
                spinner.getEditor().setText(String.valueOf(spinner.getValue()));
            }
        }
    }

    private void showMessage(boolean ok, String text) {
        message.setText(text);
        message.getStyleClass().removeAll("ok", "error");
        message.getStyleClass().add(ok ? "ok" : "error");
    }

    private static Spinner<Integer> spinner(int min, int max, int initial) {
        Spinner<Integer> spinner = new Spinner<>(min, max, initial);
        spinner.setEditable(true);
        spinner.setPrefWidth(110);
        return spinner;
    }
}
