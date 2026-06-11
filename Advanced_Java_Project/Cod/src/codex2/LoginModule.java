package codex2;

import javax.swing.*;
import java.awt.*;

public class LoginModule extends JDialog {
    private UserSession session;
    private final UserModule userModule = new UserModule();

    private final JTextField usernameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);

    public LoginModule(Frame owner) {
        super(owner, "Codex2.0 Login", true);

        setSize(520, 340);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(24, 40, 24, 40));
        mainPanel.setBackground(new Color(245, 247, 250));

        JLabel title = new JLabel("Codex2.0 User Login");
        title.setFont(new Font("Segoe UI", Font.BOLD, 28));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        mainPanel.add(title);
        mainPanel.add(Box.createVerticalStrut(25));

        mainPanel.add(createFieldBlock("Username", usernameField));
        mainPanel.add(Box.createVerticalStrut(18));

        mainPanel.add(createFieldBlock("Password", passwordField));
        mainPanel.add(Box.createVerticalStrut(28));

        JButton loginButton = new JButton("Login");
        JButton registerButton = new JButton("Register");

        styleButton(loginButton);
        styleButton(registerButton);

        JPanel buttonPanel = new JPanel(new GridLayout(1, 2, 18, 0));
        buttonPanel.setOpaque(false);
        buttonPanel.setMaximumSize(new Dimension(440, 46));
        buttonPanel.add(loginButton);
        buttonPanel.add(registerButton);

        mainPanel.add(buttonPanel);

        add(mainPanel);

        loginButton.addActionListener(e -> login());
        registerButton.addActionListener(e -> register());
    }

    private JPanel createFieldBlock(String label, JTextField field) {
        JPanel block = new JPanel();
        block.setLayout(new BoxLayout(block, BoxLayout.Y_AXIS));
        block.setOpaque(false);
        block.setMaximumSize(new Dimension(440, 76));

        JLabel labelText = new JLabel(label);
        labelText.setFont(new Font("Segoe UI", Font.BOLD, 16));
        labelText.setAlignmentX(Component.LEFT_ALIGNMENT);

        styleTextField(field);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);

        block.add(labelText);
        block.add(Box.createVerticalStrut(6));
        block.add(field);

        return block;
    }

    private void styleTextField(JTextField field) {
        field.setFont(new Font("Segoe UI", Font.PLAIN, 18));
        field.setPreferredSize(new Dimension(440, 38));
        field.setMaximumSize(new Dimension(440, 38));
        field.setMinimumSize(new Dimension(440, 38));
        field.setMargin(new Insets(5, 10, 5, 10));
        field.setCaretColor(Color.BLACK);
        field.setForeground(Color.BLACK);
        field.setBackground(Color.WHITE);
    }

    private void styleButton(JButton button) {
        button.setFont(new Font("Segoe UI", Font.BOLD, 16));
        button.setFocusPainted(false);
    }

    private void login() {
        try {
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());

            session = userModule.loginUser(username, password);

            if (session == null) {
                JOptionPane.showMessageDialog(this, "Invalid username or password.");
                return;
            }

            dispose();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Login error: " + e.getMessage());
        }
    }

    private void register() {
        try {
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());

            if (username.isEmpty() || password.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Username and password are required.");
                return;
            }

            String result = userModule.registerUser(username, password);
            JOptionPane.showMessageDialog(this, result + "\n\nNow click Login.");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Register error: " + e.getMessage());
        }
    }

    public UserSession getSession() {
        return session;
    }

    public static UserSession showLogin(Frame owner) {
        LoginModule login = new LoginModule(owner);
        login.setVisible(true);
        return login.getSession();
    }
}