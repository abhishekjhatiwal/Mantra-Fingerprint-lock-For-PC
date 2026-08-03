package pclock;

import javafx.application.Application;
import javafx.application.Platform;
import javax.swing.*;
import java.awt.*;

public class Main extends Application {

    private final RDServiceClient rdService = new RDServiceClient();
    private final TemplateStore store = new TemplateStore();
    private final FingerprintMatcher matcher = new FingerprintMatcher.NotWiredUpPlaceholder();
    private final LockOverlay overlay = new LockOverlay();

    // Held in memory only after the passphrase is entered once per app run.
    private char[] sessionPassphrase;
    private String enrolledPidXml;

    @Override
    public void start(javafx.stage.Stage primaryStage) {
        // Keep the JVM alive even though there's no visible JavaFX window yet.
        Platform.setImplicitExit(false);

        TrayApp tray = new TrayApp();
        tray.install(new TrayApp.Callbacks() {
            @Override
            public void onLockNow() {
                lockNow();
            }

            @Override
            public void onEnroll() {
                enroll();
            }

            @Override
            public void onExit() {
                Platform.exit();
                System.exit(0);
            }
        });

        if (!store.hasEnrollment()) {
            SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(null,
                            "No fingerprint enrolled yet.\nRight-click the tray icon and choose 'Enroll fingerprint' first.",
                            "PC Fingerprint Lock", JOptionPane.INFORMATION_MESSAGE));
        }
    }

    private void enroll() {
        new Thread(() -> {
            try {
                char[] pass = promptPassphrase("Set a passphrase to protect your enrolled fingerprint data");
                if (pass == null) return;

                showMessage("Touch the fingerprint scanner now to enroll...");
                String pidXml = rdService.capture(10000);

                store.save(pidXml, pass);
                sessionPassphrase = pass;
                enrolledPidXml = pidXml;

                showMessage("Fingerprint enrolled successfully.");
            } catch (Exception e) {
                showMessage("Enrollment failed: " + e.getMessage());
            }
        }).start();
    }

    private void lockNow() {
        if (!store.hasEnrollment()) {
            showMessage("Enroll a fingerprint first (tray menu -> Enroll fingerprint).");
            return;
        }

        // Make sure we have the enrolled template decrypted in memory before locking.
        if (enrolledPidXml == null) {
            char[] pass = promptPassphrase("Enter your passphrase to arm the lock");
            if (pass == null) return;
            try {
                enrolledPidXml = store.load(pass);
                sessionPassphrase = pass;
            } catch (Exception e) {
                showMessage("Wrong passphrase or corrupted enrollment data.");
                return;
            }
        }

        overlay.show(this::attemptUnlockCapture, () -> showMessage("Unlocked."));
    }

    /** Called repeatedly by the overlay each second while locked. */
    private boolean attemptUnlockCapture() {
        try {
            String attempt = rdService.capture(3000);
            return matcher.matches(enrolledPidXml, attempt);
        } catch (Exception e) {
            // Typically just "no finger presented within timeout" -- not a real error.
            return false;
        }
    }

    private char[] promptPassphrase(String message) {
        JPasswordField pf = new JPasswordField();
        int result = JOptionPane.showConfirmDialog(null, new Object[]{message, pf},
                "PC Fingerprint Lock", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return null;
        return pf.getPassword();
    }

    private void showMessage(String msg) {
        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(null, msg, "PC Fingerprint Lock", JOptionPane.INFORMATION_MESSAGE));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
