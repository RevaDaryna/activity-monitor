package ua.reva.activitymonitor.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import ua.reva.activitymonitor.common.AppConfig;
import ua.reva.activitymonitor.ui.client.ApiClient;
import ua.reva.activitymonitor.ui.client.ServiceLauncher;
import ua.reva.activitymonitor.ui.view.SettingsView;
import ua.reva.activitymonitor.ui.view.StatusView;

/**
 * Точка входу графічного клієнта. Головне вікно з трьома вкладками.
 * Клієнт не працює з базою: усі дані отримує від сервісу через ApiClient.
 */
public class UiApp extends Application {

    @Override
    public void start(Stage stage) {
        ApiClient client = new ApiClient(AppConfig.load().apiPort());

        StatusView statusView = new StatusView(client, new ServiceLauncher());
        SettingsView settingsView = new SettingsView(client);

        Tab statusTab = new Tab("Стан", statusView.node());
        Tab reportsTab = new Tab("Звіти", new Label("  Звіти буде додано в наступному кроці."));
        Tab settingsTab = new Tab("Налаштування", settingsView.node());
        settingsTab.setOnSelectionChanged(e -> {
            if (settingsTab.isSelected()) {
                settingsView.reload();
            }
        });

        TabPane tabs = new TabPane(statusTab, reportsTab, settingsTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Scene scene = new Scene(tabs, 820, 560);
        scene.getStylesheets().add(UiApp.class.getResource("/ui/styles.css").toExternalForm());

        stage.setTitle("Монітор активності системи");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
