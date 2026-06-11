package codex2;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class ReminderModule {
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final List<String> activeReminders = new ArrayList<>();
    private ReminderListener listener;

    public void setReminderListener(ReminderListener listener) {
        this.listener = listener;
    }

    public String setReminder(String args) {
        if (args == null || args.trim().isEmpty()) {
            return "Usage: reminder <seconds> <message>\nExample: reminder 10 submit project";
        }

        String[] parts = args.trim().split(" ", 2);

        if (parts.length < 2) {
            return "Usage: reminder <seconds> <message>\nExample: reminder 10 submit project";
        }

        long seconds;

        try {
            seconds = Long.parseLong(parts[0]);
        } catch (NumberFormatException e) {
            return "First value must be seconds.\nExample: reminder 10 submit project";
        }

        if (seconds <= 0) {
            return "Reminder time must be greater than 0 seconds.";
        }

        String message = parts[1].trim();

        if (message.isEmpty()) {
            return "Reminder message cannot be empty.";
        }

        String reminderText = "Reminder in " + seconds + " seconds: " + message;
        activeReminders.add(reminderText);

        scheduler.schedule(() -> SwingUtilities.invokeLater(() -> {
            Toolkit.getDefaultToolkit().beep();

            if (listener != null) {
                listener.onReminder(message);
            }

            showPopup(message);
            activeReminders.remove(reminderText);
        }), seconds, TimeUnit.SECONDS);

        return "Reminder set successfully.\n"
                + "Message: " + message + "\n"
                + "Time: " + seconds + " seconds from now\n"
                + "Created at: " + LocalDateTime.now();
    }

    private void showPopup(String message) {
        JDialog dialog = new JDialog((Frame) null, "Codex2.0 Reminder", false);
        dialog.setAlwaysOnTop(true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setSize(430, 180);
        dialog.setLocationRelativeTo(null);
        dialog.setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel("Codex2.0 Reminder Alert", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));

        JTextArea messageArea = new JTextArea(message);
        messageArea.setEditable(false);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        messageArea.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));

        JButton okButton = new JButton("OK");
        okButton.addActionListener(e -> dialog.dispose());

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(okButton);

        dialog.add(title, BorderLayout.NORTH);
        dialog.add(messageArea, BorderLayout.CENTER);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        dialog.setVisible(true);
        dialog.toFront();
        dialog.requestFocus();
    }

    public int getActiveReminderCount() {
        return activeReminders.size();
    }
}
