package codex2;

import javax.swing.*;

public class CodexApp {
    public static final String PROJECT_NAME = "Codex2.0";

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            UserSession session = LoginModule.showLogin(null);

            if (session == null) {
                System.exit(0);
            }

            AssistantCore core = new AssistantCore(session);
            new DashboardUI(core).setVisible(true);
        });
    }
}