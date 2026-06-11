package codex2;

import java.io.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MiniDB {
    private final File notesFolder = new File(
            "C:\\Users\\Tejaswini\\OneDrive\\Documents\\Java_programs\\Cod\\codex2_data\\notes"
    );
    private final File notesFile = new File(notesFolder, "notes.txt");
    private int nextId = 101;

    public MiniDB() {
        loadNextId();
    }

    public String insert(String title, String content) throws IOException {
        if (content == null || content.trim().isEmpty()) {
            return "Nothing to save.";
        }

        if (!notesFolder.exists()) {
            notesFolder.mkdirs();
        }

        int id = nextId++;
        String row = id + "|" + title + "|" + content.trim() + "|" + LocalDateTime.now();

        try (FileWriter writer = new FileWriter(notesFile, true)) {
            writer.write(row + System.lineSeparator());
        }

        return "[NOTES_MODULE] Saved note permanently.\n"
                + "[SYSTEM] ID " + id + " created.\n"
                + "[SYSTEM] Stored at: " + notesFile.getAbsolutePath();
    }

    public String list() throws IOException {
        List<String> notes = noteQuickView();

        if (notes.isEmpty()) {
            return "No notes saved yet.";
        }

        StringBuilder sb = new StringBuilder("Saved notes:\n");

        for (String note : notes) {
            sb.append(note).append("\n");
        }

        return sb.toString();
    }

    public List<String> noteQuickView() {
        List<String> notes = new ArrayList<>();

        if (!notesFile.exists()) {
            return notes;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(notesFile))) {
            String line;

            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\|", 4);

                if (parts.length >= 3) {
                    notes.add("#" + parts[0] + ": " + parts[2]);
                }
            }
        } catch (IOException ignored) {
        }

        return notes;
    }

    public int size() {
        return noteQuickView().size();
    }

    private void loadNextId() {
        int maxId = 100;

        if (!notesFile.exists()) {
            nextId = 101;
            return;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(notesFile))) {
            String line;

            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\|", 2);

                if (parts.length > 0) {
                    maxId = Math.max(maxId, Integer.parseInt(parts[0]));
                }
            }
        } catch (Exception ignored) {
        }

        nextId = maxId + 1;
    }
}
