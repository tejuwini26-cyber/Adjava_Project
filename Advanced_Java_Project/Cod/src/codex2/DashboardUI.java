package codex2;

import com.formdev.flatlaf.FlatDarkLaf;
import javax.swing.*;
import java.awt.*;

public class DashboardUI extends JFrame {
    private final ChatPanel chatPanel;

    public DashboardUI(AssistantCore core) {
        FlatDarkLaf.setup();

        setTitle("Codex 2.0 Assistant");
        setSize(1120, 720);
        setMinimumSize(new Dimension(980, 620));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel shell = new JPanel(new BorderLayout());
        shell.setBackground(new Color(10, 18, 27));
        shell.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        setContentPane(shell);

        chatPanel = new ChatPanel(core);

        shell.add(new Sidebar(chatPanel::runCommand), BorderLayout.WEST);
        shell.add(chatPanel, BorderLayout.CENTER);

        chatPanel.append("SYSTEM", "Database connected successfully.");
        chatPanel.append("SYSTEM", "Codex2.0 interface loaded. Type menu for commands.");
    }
}
