package codex2;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.util.List;

public class ChatPanel extends JPanel {
    private static final Color BG = new Color(17, 28, 39);
    private static final Color CARD = new Color(26, 40, 53);
    private static final Color CARD_LIGHT = new Color(45, 61, 76);
    private static final Color CYAN = new Color(42, 239, 231);
    private static final Color TEXT = new Color(234, 242, 248);
    private static final Color LISTENING = new Color(255, 205, 86);

    private final AssistantCore core;
    private final JTextArea logArea = new JTextArea();
    private final JTextArea calcFeed = new JTextArea();
    private final JTextField input = new JTextField();
    private final DefaultListModel<String> notesModel = new DefaultListModel<>();
    private final DefaultListModel<String> filesModel = new DefaultListModel<>();
    private final JLabel voiceStatus = new JLabel("VOICE: IDLE");

    public ChatPanel(AssistantCore core) {
        this.core = core;
        this.core.setReminderListener(this::showReminderInsideDashboard);


        setLayout(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        setBackground(BG);

        add(buildLeftColumn(), BorderLayout.WEST);
        add(buildMainColumn(), BorderLayout.CENTER);
        add(buildRightColumn(), BorderLayout.EAST);

        refreshNotes();
        refreshFiles();
    }
    private void showReminderInsideDashboard(String message) {
        append("REMINDER", "Reminder alert: " + message);
    }


    private JPanel buildLeftColumn() {
        JPanel left = new JPanel(new GridLayout(3, 1, 0, 14));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(260, 0));

        JPanel hero = new JPanel(new BorderLayout());
        hero.setBackground(new Color(6, 54, 64));
        hero.setBorder(BorderFactory.createLineBorder(CYAN, 1));

        JLabel title = new JLabel("CODEX 2.0", SwingConstants.CENTER);
        title.setForeground(CYAN);
        title.setFont(new Font("Segoe UI", Font.BOLD, 32));
        hero.add(title, BorderLayout.CENTER);

        JPanel notesCard = card(new BorderLayout(0, 10));
        notesCard.add(header("NOTES QUICK VIEW"), BorderLayout.NORTH);

        JList<String> notes = new JList<>(notesModel);
        notes.setBackground(CARD);
        notes.setForeground(TEXT);
        notes.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        notes.setFixedCellHeight(38);
        notesCard.add(new JScrollPane(notes), BorderLayout.CENTER);

        JPanel filesCard = card(new BorderLayout(0, 10));
        filesCard.add(header("FILES QUICK VIEW"), BorderLayout.NORTH);

        JList<String> files = new JList<>(filesModel);
        files.setBackground(CARD);
        files.setForeground(TEXT);
        files.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        files.setFixedCellHeight(38);
        filesCard.add(new JScrollPane(files), BorderLayout.CENTER);

        left.add(hero);
        left.add(notesCard);
        left.add(filesCard);

        return left;
    }

    private JPanel buildMainColumn() {
        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);

        JPanel logCard = card(new BorderLayout());
        logCard.add(header("CODEX 2.0 SYSTEM LOG"), BorderLayout.NORTH);

        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 15));
        logArea.setForeground(TEXT);
        logArea.setBackground(new Color(16, 25, 34));
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        logCard.add(new JScrollPane(logArea), BorderLayout.CENTER);

        JPanel commandDock = card(new BorderLayout(10, 0));
        commandDock.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CYAN, 2),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        input.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        input.setForeground(TEXT);
        input.setCaretColor(CYAN);
        input.setBackground(new Color(24, 36, 48));
        input.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        input.addActionListener(e -> runInput());

        JButton send = new JButton("SEND");
        send.setFont(new Font("Segoe UI", Font.BOLD, 13));
        send.setForeground(CYAN);
        send.setBackground(new Color(24, 36, 48));
        send.setFocusPainted(false);
        send.addActionListener(e -> runInput());

        commandDock.add(input, BorderLayout.CENTER);
        commandDock.add(send, BorderLayout.EAST);

        center.add(logCard, BorderLayout.CENTER);
        center.add(commandDock, BorderLayout.SOUTH);

        return center;
    }

    private JPanel buildRightColumn() {
        JPanel right = new JPanel(new BorderLayout(0, 14));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(190, 0));

        JPanel calcCard = card(new BorderLayout());
        calcCard.setPreferredSize(new Dimension(190, 190));
        calcCard.add(header("CALCULATOR FEED"), BorderLayout.NORTH);

        calcFeed.setEditable(false);
        calcFeed.setBackground(new Color(16, 25, 34));
        calcFeed.setForeground(TEXT);
        calcFeed.setFont(new Font("Consolas", Font.PLAIN, 14));
        calcFeed.setText("Enter calc expression");
        calcFeed.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        calcCard.add(calcFeed, BorderLayout.CENTER);

        JPanel voiceCard = card(new BorderLayout());
        voiceStatus.setOpaque(true);
        voiceStatus.setHorizontalAlignment(SwingConstants.CENTER);
        voiceStatus.setFont(new Font("Segoe UI", Font.BOLD, 15));
        voiceStatus.setForeground(TEXT);
        voiceStatus.setBackground(new Color(16, 25, 34));
        voiceStatus.setBorder(BorderFactory.createEmptyBorder(16, 8, 16, 8));
        voiceCard.add(header("VOICE STATUS"), BorderLayout.NORTH);
        voiceCard.add(voiceStatus, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(3, 1, 0, 8));
        buttons.setOpaque(false);

        JButton voice = smallButton("VOICE");
        JButton copy = smallButton("COPY LOG");
        JButton clear = smallButton("CLEAR");

        voice.addActionListener(e -> runCommand("voice"));
        copy.addActionListener(e -> Toolkit.getDefaultToolkit()
                .getSystemClipboard()
                .setContents(new StringSelection(logArea.getText()), null));
        clear.addActionListener(e -> logArea.setText(""));

        buttons.add(voice);
        buttons.add(copy);
        buttons.add(clear);

        JPanel upper = new JPanel(new GridLayout(2, 1, 0, 14));
        upper.setOpaque(false);
        upper.add(calcCard);
        upper.add(voiceCard);

        right.add(upper, BorderLayout.NORTH);
        right.add(buttons, BorderLayout.SOUTH);

        return right;
    }

    private JPanel card(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(CARD);
        panel.setBorder(BorderFactory.createLineBorder(new Color(38, 55, 70), 1));
        return panel;
    }

    private JLabel header(String text) {
        JLabel label = new JLabel(text);
        label.setOpaque(true);
        label.setBackground(CARD_LIGHT);
        label.setForeground(TEXT);
        label.setFont(new Font("Segoe UI", Font.BOLD, 15));
        label.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        return label;
    }

    private JButton smallButton(String text) {
        JButton button = new JButton(text);
        button.setFocusPainted(false);
        button.setFont(new Font("Segoe UI", Font.BOLD, 12));
        button.setForeground(CYAN);
        button.setBackground(CARD);
        return button;
    }

    private void runInput() {
        String command = input.getText().trim();
        input.setText("");
        runCommand(command);
    }

    public void runCommand(String command) {
        if (command == null || command.trim().isEmpty()) {
            return;
        }

        String normalizedCommand = command.trim().toLowerCase();

        append("COMMAND", "User entered: \"" + command + "\"");

        if (normalizedCommand.equals("voice")) {
            setVoiceListening(true);
        }

        SwingWorker<String, Void> worker = new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return core.handle(command);
            }

            @Override
            protected void done() {
                try {
                    String result = get();

                    if ("__CLEAR__".equals(result)) {
                        logArea.setText("");
                        setVoiceListening(false);
                        return;
                    }

                    if (result.startsWith("VOICE_COMMAND:")) {
                        String[] lines = result.split("\\n");
                        String spokenCommand = lines[0]
                                .substring("VOICE_COMMAND:".length())
                                .trim();

                        append("VOICE", "Command: " + spokenCommand);

                        if (lines.length > 1 && lines[1].startsWith("RAW_VOICE:")) {
                            append("VOICE", "Raw: "
                                    + lines[1].substring("RAW_VOICE:".length()).trim());
                        }

                        setVoiceListening(false);
                        runCommand(spokenCommand);
                        return;
                    }

                    if (result.startsWith("VOICE_INFO:")) {
                        append("VOICE", result.substring("VOICE_INFO:".length()));
                        setVoiceListening(false);
                        return;
                    }

                    append("SYSTEM", result);

                    if (normalizedCommand.startsWith("calc")
                            && !result.startsWith("Enter an expression")) {
                        calcFeed.append(System.lineSeparator() + result);
                    }

                    if (normalizedCommand.startsWith("note")
                            || normalizedCommand.startsWith("editnote")
                            || normalizedCommand.startsWith("deletenote")) {
                        refreshNotes();
                    }

                    if (normalizedCommand.startsWith("file")
                            || normalizedCommand.startsWith("editfile")
                            || normalizedCommand.startsWith("deletefile")) {
                        refreshFiles();
                    }

                    setVoiceListening(false);
                } catch (Exception e) {
                    append("SYSTEM", "Error: " + e.getMessage());
                    setVoiceListening(false);
                }
            }
        };

        worker.execute();
    }

    private void setVoiceListening(boolean listening) {
        if (listening) {
            voiceStatus.setText("VOICE: LISTENING...");
            voiceStatus.setBackground(LISTENING);
            voiceStatus.setForeground(Color.BLACK);
        } else {
            voiceStatus.setText("VOICE: IDLE");
            voiceStatus.setBackground(new Color(16, 25, 34));
            voiceStatus.setForeground(TEXT);
        }
    }

    private void refreshNotes() {
        notesModel.clear();

        List<String> notes = core.getNoteQuickView();

        for (String note : notes) {
            notesModel.addElement(note);
        }
    }

    private void refreshFiles() {
        filesModel.clear();

        List<String> files = core.getFileQuickView();

        for (String file : files) {
            filesModel.addElement(file);
        }
    }

    public void append(String speaker, String text) {
        logArea.append("[" + speaker + "] " + text + System.lineSeparator());
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}
