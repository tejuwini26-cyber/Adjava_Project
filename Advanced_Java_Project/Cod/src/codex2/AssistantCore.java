package codex2;

import java.util.List;

public class AssistantCore {
    private final UserSession session;
    private final CommandParser parser;

    public AssistantCore(UserSession session) {
        this.session = session;
        this.parser = new CommandParser(session);
    }

    public String handle(String command) {
        return parser.parse(command);
    }

    public List<String> getNoteQuickView() {
        return parser.getNoteQuickView();
    }

    public List<String> getFileQuickView() {
        return parser.getFileQuickView();
    }

    public void setReminderListener(ReminderListener listener) {
        parser.setReminderListener(listener);
    }

    public UserSession getSession() {
        return session;
    }
}