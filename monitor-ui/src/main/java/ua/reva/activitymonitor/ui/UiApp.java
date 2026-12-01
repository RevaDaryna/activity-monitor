package ua.reva.activitymonitor.ui;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import ua.reva.activitymonitor.common.ApiDefaults;

/**
 * Точка входу графічного клієнта.
 * Поки що відкриває порожнє вікно, щоб перевірити, що JavaFX підключено правильно.
 */
public class UiApp extends Application {

    @Override
    public void start(Stage stage) {
        Label label = new Label("Монітор активності системи\nСервіс: "
                + ApiDefaults.HOST + ":" + ApiDefaults.PORT);
        StackPane root = new StackPane(label);
        root.setPadding(new Insets(24));

        stage.setTitle("Монітор активності системи");
        stage.setScene(new Scene(root, 480, 240));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
