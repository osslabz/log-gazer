package net.osslabz.loggazer;

import javafx.scene.image.Image;
import javafx.stage.Stage;

final class AppIcon {

    private static final String ICON_PATH = "/icon/icon-256.png";

    private AppIcon() {
        // intentionally empty
    }

    static void addTo(Stage stage) {

        Image appIconImage = new Image(LogGazerApp.class.getResourceAsStream(ICON_PATH));

        stage.getIcons().add(appIconImage);
    }
}
