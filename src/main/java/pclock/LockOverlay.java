package pclock;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.function.BooleanSupplier;

/**
 * Full-screen, always-on-top, undecorated window that stands in for a
 * "lock screen." This is a SOFT lock: it blocks casual access to this
 * app's normal window and gives you the fingerprint-gated UX you want,
 * but it does not replace Windows' own secure logon -- someone could
 * still Alt+Tab to another already-open app, or Ctrl+Alt+Del to switch
 * user. If you need a hard, OS-level lock, that requires a Windows
 * Credential Provider (a much bigger project) -- worth keeping in mind
 * for how much protection you actually need here.
 */
public class LockOverlay {

    private Stage stage;
    private Label statusLabel;

    public void show(BooleanSupplier onFingerprintAttempt, Runnable onUnlocked) {
        Platform.runLater(() -> {
            stage = new Stage(StageStyle.UNDECORATED);
            stage.setAlwaysOnTop(true);
            stage.initStyle(StageStyle.UNDECORATED);

            var bounds = Screen.getPrimary().getVisualBounds();
            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());

            Label title = new Label("PC Locked");
            title.setFont(Font.font(36));
            title.setTextFill(Color.WHITE);

            statusLabel = new Label("Touch the fingerprint scanner to unlock");
            statusLabel.setFont(Font.font(16));
            statusLabel.setTextFill(Color.LIGHTGRAY);
            statusLabel.setTranslateY(40);

            StackPane root = new StackPane(title, statusLabel);
            root.setAlignment(Pos.CENTER);
            root.setStyle("-fx-background-color: #10131a;");

            Scene scene = new Scene(root, bounds.getWidth(), bounds.getHeight());
            stage.setScene(scene);
            stage.setFullScreen(true);
            stage.setFullScreenExitHint("");
            stage.show();
            stage.toFront();

            pollForUnlock(onFingerprintAttempt, onUnlocked);
        });
    }

    private void pollForUnlock(BooleanSupplier onFingerprintAttempt, Runnable onUnlocked) {
        PauseTransition tick = new PauseTransition(Duration.seconds(1));
        tick.setOnFinished(e -> {
            if (stage == null || !stage.isShowing()) return;

            new Thread(() -> {
                boolean matched;
                try {
                    matched = onFingerprintAttempt.getAsBoolean();
                } catch (Exception ex) {
                    matched = false;
                }
                boolean finalMatched = matched;
                Platform.runLater(() -> {
                    if (finalMatched) {
                        hide();
                        onUnlocked.run();
                    } else {
                        pollForUnlock(onFingerprintAttempt, onUnlocked);
                    }
                });
            }).start();
        });
        tick.play();
    }

    public void hide() {
        Platform.runLater(() -> {
            if (stage != null) stage.close();
        });
    }
}
