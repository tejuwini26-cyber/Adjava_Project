package codex2;

import javax.swing.*;
import java.awt.*;

public class SplashScreen extends JWindow {
    public SplashScreen() {
        JLabel label = new JLabel("Codex2.0", SwingConstants.CENTER);
        label.setFont(new Font("Segoe UI", Font.BOLD, 36));
        add(label);
        setSize(320, 160);
        setLocationRelativeTo(null);
    }
}