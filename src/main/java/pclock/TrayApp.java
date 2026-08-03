package pclock;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

public class TrayApp {

    public interface Callbacks {
        void onLockNow();
        void onEnroll();
        void onExit();
    }

    public void install(Callbacks callbacks) {
        if (!SystemTray.isSupported()) {
            System.err.println("System tray not supported on this system.");
            return;
        }

        SystemTray tray = SystemTray.getSystemTray();
        Image icon = Toolkit.getDefaultToolkit().createImage(new byte[0]); // replace with a real icon image
        // Fallback: draw a simple 16x16 dot if no icon resource is bundled yet
        Image fallbackIcon = createFallbackIcon();

        PopupMenu menu = new PopupMenu();

        MenuItem lockItem = new MenuItem("Lock now");
        lockItem.addActionListener((ActionListener) e -> callbacks.onLockNow());

        MenuItem enrollItem = new MenuItem("Enroll fingerprint");
        enrollItem.addActionListener((ActionListener) e -> callbacks.onEnroll());

        MenuItem exitItem = new MenuItem("Exit");
        exitItem.addActionListener((ActionListener) e -> callbacks.onExit());

        menu.add(lockItem);
        menu.add(enrollItem);
        menu.addSeparator();
        menu.add(exitItem);

        TrayIcon trayIcon = new TrayIcon(fallbackIcon, "PC Fingerprint Lock", menu);
        trayIcon.setImageAutoSize(true);

        try {
            tray.add(trayIcon);
        } catch (AWTException e) {
            System.err.println("Could not add tray icon: " + e.getMessage());
        }
    }

    private Image createFallbackIcon() {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(60, 140, 255));
        g.fillOval(0, 0, 16, 16);
        g.dispose();
        return img;
    }
}
