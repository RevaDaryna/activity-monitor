package ua.reva.activitymonitor.ui.view;

import java.util.Locale;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import ua.reva.activitymonitor.common.api.StatusDto;
import ua.reva.activitymonitor.ui.client.ApiClient;
import ua.reva.activitymonitor.ui.client.ServiceLauncher;

/**
 * Вкладка "Стан" (ФВ-14): поточне навантаження, активне вікно, стан користувача,
 * лічильники вводу за сьогодні і стан зв'язку з сервісом. Оновлюється кожні 2 секунди.
 */
public class StatusView {

    private static final Duration REFRESH = Duration.seconds(2);

    private final ApiClient client;
    private final ServiceLauncher launcher;

    private final Label connection = new Label("З'єднання...");
    private final Button startService = new Button("Запустити сервіс збору");
    private final Label cpu = value();
    private final Label ram = value();
    private final Label state = value();
    private final Label window = value();
    private final Label keys = value();
    private final Label clicks = value();
    private final Label mouse = value();

    private final VBox root;
    private boolean requestInProgress;

    public StatusView(ApiClient client, ServiceLauncher launcher) {
        this.client = client;
        this.launcher = launcher;

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(10);
        int row = 0;
        grid.addRow(row++, caption("Завантаження процесора"), cpu);
        grid.addRow(row++, caption("Зайнята пам'ять"), ram);
        grid.addRow(row++, caption("Стан користувача"), state);
        grid.addRow(row++, caption("Активне вікно"), window);
        grid.addRow(row++, caption("Натискань клавіш сьогодні"), keys);
        grid.addRow(row++, caption("Кліків миші сьогодні"), clicks);
        grid.addRow(row, caption("Переміщення миші сьогодні"), mouse);
        window.setWrapText(true);
        window.setMaxWidth(460);

        startService.setVisible(false);
        startService.setOnAction(e -> launchService());

        Label title = new Label("Поточний стан системи");
        title.getStyleClass().add("title");
        HBox connectionBox = new HBox(12, connection, startService);

        root = new VBox(16, title, connectionBox, grid);
        root.setPadding(new Insets(20));

        Timeline timeline = new Timeline(new KeyFrame(REFRESH, e -> refresh()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
        refresh();
    }

    public Node node() {
        return root;
    }

    private void refresh() {
        if (requestInProgress) {
            return; // попередній запит ще не завершився: не накопичуємо черги
        }
        requestInProgress = true;
        Async.run(client::status, this::show, this::showDisconnected);
    }

    private void show(StatusDto status) {
        requestInProgress = false;
        setConnection(true, "Сервіс збору працює");
        cpu.setText(uk("%.1f %%", status.cpuPercent()));
        ram.setText(uk("%,d МБ (%.1f %%)", status.ramUsedMb(), status.ramPercent()));
        state.setText(status.idle() ? "Неактивний (простій)" : "Активний");
        state.getStyleClass().removeAll("ok", "warning");
        state.getStyleClass().add(status.idle() ? "warning" : "ok");
        window.setText(status.activeProcess() == null
                ? "—"
                : status.activeProcess() + " — " + status.activeTitle());
        keys.setText(uk("%,d", status.keyPressesToday()));
        clicks.setText(uk("%,d", status.mouseClicksToday()));
        mouse.setText(uk("%,d px", status.mouseDistanceToday()));
    }

    private void showDisconnected(Throwable error) {
        requestInProgress = false;
        setConnection(false, "Сервіс збору недоступний");
        startService.setVisible(launcher.canLaunch());
    }

    private void setConnection(boolean ok, String text) {
        connection.setText(text);
        connection.getStyleClass().removeAll("ok", "error");
        connection.getStyleClass().add(ok ? "ok" : "error");
        if (ok) {
            startService.setVisible(false);
        }
    }

    private void launchService() {
        try {
            launcher.launch();
            connection.setText("Сервіс запускається...");
        } catch (Exception e) {
            connection.setText("Не вдалося запустити сервіс: " + e.getMessage());
        }
    }

    private static Label caption(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("caption");
        return label;
    }

    private static Label value() {
        Label label = new Label("—");
        label.getStyleClass().add("value");
        return label;
    }

    /**
     * Українське записування чисел: тисячі через пробіл, дробова частина через кому (2 000; 9,9 %).
     * Нерозривний пробіл не дає числу розірватися при перенесенні рядка.
     */
    private static String uk(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args).replace(',', '\u00A0').replace('.', ',');
    }
}
