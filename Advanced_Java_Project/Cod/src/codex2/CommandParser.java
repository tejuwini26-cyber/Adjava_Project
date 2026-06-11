package codex2;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class CommandParser {
    private final UserSession session;
    private final List<String> history = new ArrayList<>();

    private final DBMSModule db = new DBMSModule();
    private final VoiceModule voiceModule = new VoiceModule();
    private final FileModule fileModule = new FileModule();
    private final ReminderModule reminderModule = new ReminderModule();
    private final SearchModule searchModule = new SearchModule();
    private final EncryptionModule encryptionModule = new EncryptionModule();

    public CommandParser(UserSession session) {
        this.session = session;
    }

    public String parse(String command) {
        if (command == null || command.trim().isEmpty()) {
            return "Type menu for commands.";
        }

        String originalCommand = command.trim();
        command = normalizeNaturalCommand(originalCommand);

        history.add(originalCommand);
        db.log(session.getUserId(), "COMMAND", "User entered: " + originalCommand);

        String[] parts = command.trim().split(" ", 2);
        String action = parts[0].toLowerCase();
        String args = parts.length > 1 ? parts[1] : "";

        try {
            switch (action) {
                case "menu":
                case "help":
                    return MenuSystem.commandFormatGuide();

                case "note":
                    if (args.isBlank()) return "Usage: note <text>";
                    return db.insertNote(session.getUserId(), args);

                case "notes":
                    return db.listNotes(session.getUserId());

                case "editnote":
                    return editNote(args);

                case "deletenote":
                    return db.deleteNote(session.getUserId(), Integer.parseInt(args.trim()));

                case "reminder":
                case "remind":
                    return createReminder(args);

                case "reminders":
                    return db.listReminders(session.getUserId());

                case "editreminder":
                    return editReminder(args);

                case "deletereminder":
                    return db.deleteReminder(session.getUserId(), Integer.parseInt(args.trim()));

                case "file":
                    return createFile(args);

                case "files":
                    return db.listFiles(session.getUserId());

                case "editfile":
                    return editFile(args);

                case "deletefile":
                    return db.deleteFile(session.getUserId(), Integer.parseInt(args.trim()));

                case "read":
                    return fileModule.readFile(args);

                case "search":
                case "google":
                    return searchModule.searchWeb(args);

                case "fetch":
                    return searchModule.fetchFirstLine(args);

                case "reverse":
                    if (args.isBlank()) return "Usage: reverse <text>";
                    return new StringBuilder(args).reverse().toString();

                case "case":
                    return convertCase(args);

                case "rot13":
                    if (args.isBlank()) return "Usage: rot13 <text>";
                    return encryptionModule.rot13(args);

                case "calc":
                    if (args.isBlank()) return "Usage: calc <expression>";
                    return args + " = " + Calculator.evaluate(args);

                case "calculator":
                    return "Calculator ready. Type: calc 125 + 75";

                case "voice":
                    return handleVoiceCommand();

                case "history":
                    return String.join("\n", history);

                case "status":
                    return "Codex2.0 online\n"
                            + "Logged in user: " + session.getUsername() + "\n"
                            + "Role: " + session.getRole() + "\n"
                            + "Commands used: " + history.size() + "\n"
                            + "Time: " + LocalDateTime.now();

                case "clear":
                    return "__CLEAR__";

                case "exit":
                    System.exit(0);
                    return "Goodbye.";

                default:
                    return "Unknown command. Type menu.";
            }
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    private String normalizeNaturalCommand(String command) {
        String trimmed = command.trim();
        String lower = trimmed.toLowerCase();

        if (lower.startsWith("note ")
                || lower.startsWith("notes")
                || lower.startsWith("editnote")
                || lower.startsWith("deletenote")
                || lower.startsWith("reminder")
                || lower.startsWith("remind")
                || lower.startsWith("file ")
                || lower.startsWith("files")
                || lower.startsWith("editfile")
                || lower.startsWith("deletefile")
                || lower.startsWith("read ")
                || lower.startsWith("search ")
                || lower.startsWith("google ")
                || lower.startsWith("fetch ")
                || lower.startsWith("reverse ")
                || lower.startsWith("case ")
                || lower.startsWith("rot13 ")
                || lower.startsWith("calc ")
                || lower.equals("calculator")
                || lower.equals("menu")
                || lower.equals("help")
                || lower.equals("history")
                || lower.equals("status")
                || lower.equals("clear")
                || lower.equals("voice")
                || lower.equals("exit")) {
            return trimmed;
        }

        lower = lower.replace("codex two point zero", "")
                .replace("codex two", "")
                .replace("code x", "")
                .replace("codex", "")
                .replace("please", "")
                .replace("could you", "")
                .replace("can you", "")
                .replace("would you", "")
                .replaceAll("\\s+", " ")
                .trim();

        if (containsAny(lower, "show menu", "open menu", "command list", "commands", "help")) {
            return "menu";
        }

        if (containsAny(lower, "show notes", "open notes", "list notes", "my notes", "notes")) {
            return "notes";
        }

        if (containsAny(lower, "show files", "open files", "list files", "my files", "files")) {
            return "files";
        }

        if (containsAny(lower, "show reminders", "open reminders", "list reminders", "my reminders")) {
            return "reminders";
        }

        if (containsAny(lower, "system status", "status report", "dashboard status")) {
            return "status";
        }

        if (containsAny(lower, "command history", "show history")) {
            return "history";
        }

        if (containsAny(lower, "clear screen", "clear log", "clean screen")) {
            return "clear";
        }

        if (containsAny(lower, "open calculator", "calculator mode")) {
            return "calculator";
        }

        String noteText = afterAny(lower,
                "save a note about", "save note about", "save note",
                "add a note about", "add note about", "add note",
                "create a note about", "create note about", "create note",
                "write a note about", "write note about", "take a note about",
                "remember that", "remember");

        if (!noteText.isBlank()) {
            return "note " + noteText;
        }

        String searchText = afterAny(lower, "search for", "search", "google", "look up", "find online");

        if (!searchText.isBlank()) {
            return "search " + searchText;
        }

        String mathText = afterAny(lower, "calculate", "compute", "what is", "solve");

        if (!mathText.isBlank()) {
            return "calc " + normalizeMathWords(mathText);
        }

        String reminderText = afterAny(lower, "remind me in", "remind me after", "remind me", "set reminder in", "set reminder", "create reminder");

        if (!reminderText.isBlank()) {
            return normalizeReminderWords(reminderText);
        }

        return trimmed;
    }

    private String convertCase(String args) {
        String[] parts = args.trim().split(" ", 2);

        if (parts.length < 2) {
            return "Usage: case <upper/lower/title> <text>";
        }

        String mode = parts[0].toLowerCase();
        String text = parts[1];

        switch (mode) {
            case "upper":
                return text.toUpperCase();

            case "lower":
                return text.toLowerCase();

            case "title":
                StringBuilder result = new StringBuilder();
                boolean capitalizeNext = true;

                for (char c : text.toCharArray()) {
                    if (Character.isWhitespace(c)) {
                        capitalizeNext = true;
                        result.append(c);
                    } else if (capitalizeNext) {
                        result.append(Character.toUpperCase(c));
                        capitalizeNext = false;
                    } else {
                        result.append(Character.toLowerCase(c));
                    }
                }

                return result.toString();

            default:
                return "Usage: case <upper/lower/title> <text>";
        }
    }

    private String normalizeReminderWords(String text) {
        text = normalizeNumberWords(text).replace("to ", "").trim();

        String[] parts = text.split(" ", 3);

        if (parts.length >= 3 && isLong(parts[0])) {
            long amount = Long.parseLong(parts[0]);
            String unit = parts[1];
            String message = parts[2];

            if (unit.startsWith("minute")) {
                amount *= 60;
            }

            return "reminder " + amount + " " + message;
        }

        return "reminder 10 " + text;
    }

    private String normalizeMathWords(String text) {
        return normalizeNumberWords(text)
                .replace("plus", " + ")
                .replace("add", " + ")
                .replace("minus", " - ")
                .replace("subtract", " - ")
                .replace("times", " * ")
                .replace("multiplied by", " * ")
                .replace("multiply by", " * ")
                .replace("multiply", " * ")
                .replace("divided by", " / ")
                .replace("divide by", " / ")
                .replace("over", " / ")
                .replace("to the power of", " ^ ")
                .replace("power of", " ^ ")
                .replace("power", " ^ ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String normalizeNumberWords(String text) {
        return text.toLowerCase()
                .replace("zero", "0")
                .replace("one", "1")
                .replace("two", "2")
                .replace("three", "3")
                .replace("four", "4")
                .replace("five", "5")
                .replace("six", "6")
                .replace("seven", "7")
                .replace("eight", "8")
                .replace("nine", "9")
                .replace("ten", "10")
                .replace("eleven", "11")
                .replace("twelve", "12")
                .replace("thirteen", "13")
                .replace("fourteen", "14")
                .replace("fifteen", "15")
                .replace("sixteen", "16")
                .replace("seventeen", "17")
                .replace("eighteen", "18")
                .replace("nineteen", "19")
                .replace("twenty", "20")
                .replace("thirty", "30")
                .replace("forty", "40")
                .replace("fifty", "50")
                .replace("sixty", "60");
    }

    private String afterAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.startsWith(phrase + " ")) {
                return text.substring(phrase.length()).trim();
            }

            int index = text.indexOf(" " + phrase + " ");

            if (index >= 0) {
                return text.substring(index + phrase.length() + 2).trim();
            }
        }

        return "";
    }

    private boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.contains(phrase)) {
                return true;
            }
        }

        return false;
    }

    private boolean isLong(String value) {
        try {
            Long.parseLong(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private String handleVoiceCommand() {
        String voiceResult = voiceModule.listenOnce();

        if (!voiceResult.startsWith("VOICE_COMMAND:")) {
            return voiceResult.replace("VOICE_INFO:", "[VOICE] ");
        }

        String[] lines = voiceResult.split("\\R");
        String recognizedCommand = lines[0].substring("VOICE_COMMAND:".length()).trim();
        String rawVoice = "";

        for (String line : lines) {
            if (line.startsWith("RAW_VOICE:")) {
                rawVoice = line.substring("RAW_VOICE:".length()).trim();
            }
        }

        if (recognizedCommand.isBlank()) {
            return "[VOICE] I heard you, but could not form a command.";
        }

        String commandOutput = parse(recognizedCommand);

        return "[VOICE] Heard: " + rawVoice + "\n"
                + "[VOICE] Running command: " + recognizedCommand + "\n"
                + commandOutput;
    }

    private String editNote(String args) throws Exception {
        String[] data = args.split("\\|", 2);

        if (data.length < 2) {
            return "Usage: editnote <note_id>|<new text>";
        }

        int noteId = Integer.parseInt(data[0].trim());
        return db.updateNote(session.getUserId(), noteId, data[1].trim());
    }

    private String createReminder(String args) throws Exception {
        String[] data = args.trim().split(" ", 2);

        if (data.length < 2) {
            return "Usage: reminder <seconds> <message>";
        }

        long seconds = Long.parseLong(data[0]);
        String message = data[1];

        String popupResult = reminderModule.setReminder(args);
        LocalDateTime reminderTime = LocalDateTime.now().plusSeconds(seconds);

        return popupResult + "\n" + db.insertReminder(session.getUserId(), message, reminderTime);
    }

    private String editReminder(String args) throws Exception {
        String[] data = args.split("\\|", 3);

        if (data.length < 3) {
            return "Usage: editreminder <id>|<message>|yyyy-MM-dd HH:mm:ss";
        }

        int reminderId = Integer.parseInt(data[0].trim());
        return db.updateReminder(session.getUserId(), reminderId, data[1].trim(), data[2].trim());
    }

    private String createFile(String args) throws Exception {
        String[] data = args.split("\\|", 2);

        if (data.length < 2) {
            return "Usage: file <filename>|<content>";
        }

        String fileName = data[0].trim();
        String content = data[1].trim();

        String fileResult = fileModule.createFile(args);
        String filePath = fileModule.getFilePath(fileName);

        return fileResult + "\n" + db.insertFile(session.getUserId(), fileName, filePath, content);
    }

    private String editFile(String args) throws Exception {
        String[] data = args.split("\\|", 3);

        if (data.length < 3) {
            return "Usage: editfile <file_id>|<filename>|<new content>";
        }

        int fileId = Integer.parseInt(data[0].trim());
        return db.updateFile(session.getUserId(), fileId, data[1].trim(), data[2].trim());
    }

    public List<String> getNoteQuickView() {
        return db.noteQuickView(session.getUserId());
    }

    public List<String> getFileQuickView() {
        return db.fileQuickView(session.getUserId());
    }

    public void setReminderListener(ReminderListener listener) {
        reminderModule.setReminderListener(listener);
    }
}
