package codex2;

import java.util.List;

public class NotesModule {
    private final DBMSModule db = new DBMSModule();
    private final UserSession session;

    public NotesModule(UserSession session) {
        this.session = session;
    }

    public String saveNote(String note) {
        if (note == null || note.trim().isEmpty()) {
            return "Note cannot be empty.";
        }

        try {
            return db.insertNote(session.getUserId(), note.trim());
        } catch (Exception e) {
            return "Could not save note: " + e.getMessage();
        }
    }

    public String readNotes() {
        try {
            return db.listNotes(session.getUserId());
        } catch (Exception e) {
            return "Could not read notes: " + e.getMessage();
        }
    }

    public String editNote(int noteId, String newContent) {
        if (newContent == null || newContent.trim().isEmpty()) {
            return "Updated note cannot be empty.";
        }

        try {
            return db.updateNote(session.getUserId(), noteId, newContent.trim());
        } catch (Exception e) {
            return "Could not update note: " + e.getMessage();
        }
    }

    public String deleteNote(int noteId) {
        try {
            return db.deleteNote(session.getUserId(), noteId);
        } catch (Exception e) {
            return "Could not delete note: " + e.getMessage();
        }
    }

    public List<String> quickView() {
        return db.noteQuickView(session.getUserId());
    }
}