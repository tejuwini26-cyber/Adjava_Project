package codex2;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class Sidebar extends JPanel {
    private static final Color PANEL = new Color(30, 43, 55);
    private static final Color ACTIVE = new Color(88, 108, 121);
    private static final Color CYAN = new Color(42, 239, 231);
    private static final Color TEXT = new Color(226, 236, 244);

    private final List<NavButton> navButtons = new ArrayList<>();
    private boolean collapsed = false;

    public Sidebar(Consumer<String> commandRunner) {
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(220, 0));
        setBorder(BorderFactory.createEmptyBorder(18, 12, 18, 12));
        setBackground(PANEL);

        JButton collapseButton = new JButton("<");
        collapseButton.setFont(new Font("Segoe UI", Font.BOLD, 20));
        collapseButton.setForeground(TEXT);
        collapseButton.setBackground(PANEL);
        collapseButton.setFocusPainted(false);
        collapseButton.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        collapseButton.addActionListener(e -> toggleSidebar(collapseButton));

        JPanel menu = new JPanel(new GridLayout(9, 1, 0, 10));
        menu.setOpaque(false);
        menu.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));

        addButton(menu, "DASHBOARD", "status", true, commandRunner);
        addButton(menu, "MENU", "menu", false, commandRunner);
        addButton(menu, "NOTES", "notes", false, commandRunner);
        addButton(menu, "REMINDERS", "reminder Project demo", false, commandRunner);
        addButton(menu, "CALCULATOR", "calculator", false, commandRunner);
        addButton(menu, "FILES", "file", false, commandRunner);
        addButton(menu, "SYSTEM", "status", false, commandRunner);
        addButton(menu, "VOICE", "voice", false, commandRunner);
        addButton(menu, "EXIT", "exit", false, commandRunner);

        JPanel userPanel = new JPanel(new BorderLayout(8, 0));
        userPanel.setOpaque(false);

        JLabel avatar = new JLabel("●", SwingConstants.CENTER);
        avatar.setFont(new Font("Segoe UI", Font.BOLD, 28));
        avatar.setForeground(new Color(183, 199, 209));

        JLabel user = new JLabel("DEVELOPER_ADMIN");
        user.setForeground(TEXT);
        user.setFont(new Font("Segoe UI", Font.BOLD, 13));

        userPanel.add(avatar, BorderLayout.WEST);
        userPanel.add(user, BorderLayout.CENTER);

        add(collapseButton, BorderLayout.NORTH);
        add(menu, BorderLayout.CENTER);
        add(userPanel, BorderLayout.SOUTH);
    }

    private void addButton(JPanel menu, String title, String command,
                           boolean active, Consumer<String> runner) {
        NavButton button = new NavButton(title, command, active);
        button.addActionListener(e -> runner.accept(command));
        navButtons.add(button);
        menu.add(button);
    }

    private void toggleSidebar(JButton collapseButton) {
        collapsed = !collapsed;
        setPreferredSize(new Dimension(collapsed ? 74 : 220, 0));
        collapseButton.setText(collapsed ? ">" : "<");

        for (NavButton button : navButtons) {
            button.refresh(collapsed);
        }

        revalidate();
        repaint();

        Container parent = getParent();

        if (parent != null) {
            parent.revalidate();
            parent.repaint();
        }
    }

    private static class NavButton extends JButton {
        private final String title;
        private final boolean active;

        NavButton(String title, String command, boolean active) {
            this.title = title;
            this.active = active;

            setHorizontalAlignment(SwingConstants.LEFT);
            setFocusPainted(false);
            setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 12));
            setFont(new Font("Segoe UI", Font.BOLD, 14));
            setBackground(active ? ACTIVE : PANEL);
            setForeground(active ? CYAN : TEXT);
            setToolTipText(title + " - " + command);
            refresh(false);
        }

        void refresh(boolean collapsed) {
            setText(collapsed ? title.substring(0, 1) : "  " + title);
            setHorizontalAlignment(collapsed ? SwingConstants.CENTER : SwingConstants.LEFT);
        }
    }
}
