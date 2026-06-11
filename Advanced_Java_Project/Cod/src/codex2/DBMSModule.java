package codex2;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class DBMSModule {
    public boolean registerUser(String username, String password) throws Exception {
        String sql = "INSERT INTO users (username, password_hash) VALUES (?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, hash(password));
            return ps.executeUpdate() > 0;
        }
    }

    public UserSession loginUser(String username, String password) throws Exception {
        String sql = "SELECT user_id, username, role FROM users WHERE username = ? AND password_hash = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, hash(password));

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                return new UserSession(
                        rs.getInt("user_id"),
                        rs.getString("username"),
                        rs.getString("role")
                );
            }
        }

        return null;
    }

    public String insertNote(int userId, String content) throws Exception {
        String sql = "INSERT INTO notes (user_id, content) VALUES (?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, content);
            ps.executeUpdate();
        }

        log(userId, "NOTES_MODULE", "Created note: " + content);
        return "Note saved to MySQL.";
    }

    public String listNotes(int userId) throws Exception {
        String sql = "SELECT note_id, content, created_at FROM notes WHERE user_id = ? ORDER BY note_id DESC";
        StringBuilder result = new StringBuilder();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                result.append("#")
                        .append(rs.getInt("note_id"))
                        .append(": ")
                        .append(rs.getString("content"))
                        .append(" | ")
                        .append(rs.getTimestamp("created_at"))
                        .append("\n");
            }
        }

        return result.length() == 0 ? "No notes found." : result.toString();
    }

    public String updateNote(int userId, int noteId, String newContent) throws Exception {
        String sql = "UPDATE notes SET content = ? WHERE note_id = ? AND user_id = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, newContent);
            ps.setInt(2, noteId);
            ps.setInt(3, userId);

            if (ps.executeUpdate() == 0) {
                return "Note not found or does not belong to this user.";
            }
        }

        log(userId, "NOTES_MODULE", "Updated note ID " + noteId);
        return "Note updated.";
    }

    public String deleteNote(int userId, int noteId) throws Exception {
        String sql = "DELETE FROM notes WHERE note_id = ? AND user_id = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, noteId);
            ps.setInt(2, userId);

            if (ps.executeUpdate() == 0) {
                return "Note not found or does not belong to this user.";
            }
        }

        log(userId, "NOTES_MODULE", "Deleted note ID " + noteId);
        return "Note deleted.";
    }

    public String insertReminder(int userId, String text, LocalDateTime time) throws Exception {
        String sql = "INSERT INTO reminders (user_id, reminder_text, reminder_time) VALUES (?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, text);
            ps.setTimestamp(3, Timestamp.valueOf(time));
            ps.executeUpdate();
        }

        log(userId, "REMINDERS_MODULE", "Created reminder: " + text);
        return "Reminder saved to MySQL.";
    }

    public String listReminders(int userId) throws Exception {
        String sql = "SELECT reminder_id, reminder_text, reminder_time, status FROM reminders WHERE user_id = ? ORDER BY reminder_time ASC";
        StringBuilder result = new StringBuilder();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                result.append("#")
                        .append(rs.getInt("reminder_id"))
                        .append(": ")
                        .append(rs.getString("reminder_text"))
                        .append(" | ")
                        .append(rs.getTimestamp("reminder_time"))
                        .append(" | ")
                        .append(rs.getString("status"))
                        .append("\n");
            }
        }

        return result.length() == 0 ? "No reminders found." : result.toString();
    }

    public String updateReminder(int userId, int reminderId, String text, String dateTime) throws Exception {
        String sql = "UPDATE reminders SET reminder_text = ?, reminder_time = ?, status = 'PENDING' WHERE reminder_id = ? AND user_id = ?";
        LocalDateTime time = LocalDateTime.parse(dateTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, text);
            ps.setTimestamp(2, Timestamp.valueOf(time));
            ps.setInt(3, reminderId);
            ps.setInt(4, userId);

            if (ps.executeUpdate() == 0) {
                return "Reminder not found or does not belong to this user.";
            }
        }

        log(userId, "REMINDERS_MODULE", "Updated reminder ID " + reminderId);
        return "Reminder updated.";
    }

    public String deleteReminder(int userId, int reminderId) throws Exception {
        String sql = "DELETE FROM reminders WHERE reminder_id = ? AND user_id = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, reminderId);
            ps.setInt(2, userId);

            if (ps.executeUpdate() == 0) {
                return "Reminder not found or does not belong to this user.";
            }
        }

        log(userId, "REMINDERS_MODULE", "Deleted reminder ID " + reminderId);
        return "Reminder deleted.";
    }

    public String insertFile(int userId, String fileName, String filePath, String content) throws Exception {
        String sql = "INSERT INTO saved_files (user_id, file_name, file_path, file_content) VALUES (?, ?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, fileName);
            ps.setString(3, filePath);
            ps.setString(4, content);
            ps.executeUpdate();
        }

        log(userId, "FILES_MODULE", "Created file: " + fileName);
        return "File record saved to MySQL.";
    }

    public String listFiles(int userId) throws Exception {
        String sql = "SELECT file_id, file_name, file_path, created_at FROM saved_files WHERE user_id = ? ORDER BY file_id DESC";
        StringBuilder result = new StringBuilder();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                result.append("#")
                        .append(rs.getInt("file_id"))
                        .append(": ")
                        .append(rs.getString("file_name"))
                        .append(" | ")
                        .append(rs.getString("file_path"))
                        .append(" | ")
                        .append(rs.getTimestamp("created_at"))
                        .append("\n");
            }
        }

        return result.length() == 0 ? "No files found." : result.toString();
    }

    public String updateFile(int userId, int fileId, String fileName, String content) throws Exception {
        String sql = "UPDATE saved_files SET file_name = ?, file_content = ? WHERE file_id = ? AND user_id = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, fileName);
            ps.setString(2, content);
            ps.setInt(3, fileId);
            ps.setInt(4, userId);

            if (ps.executeUpdate() == 0) {
                return "File not found or does not belong to this user.";
            }
        }

        log(userId, "FILES_MODULE", "Updated file ID " + fileId);
        return "File record updated.";
    }

    public String deleteFile(int userId, int fileId) throws Exception {
        String selectSql = "SELECT file_path FROM saved_files WHERE file_id = ? AND user_id = ?";
        String deleteSql = "DELETE FROM saved_files WHERE file_id = ? AND user_id = ?";

        try (Connection con = DBConnection.getConnection()) {
            String filePath = null;

            try (PreparedStatement ps = con.prepareStatement(selectSql)) {
                ps.setInt(1, fileId);
                ps.setInt(2, userId);

                ResultSet rs = ps.executeQuery();

                if (rs.next()) {
                    filePath = rs.getString("file_path");
                }
            }

            try (PreparedStatement ps = con.prepareStatement(deleteSql)) {
                ps.setInt(1, fileId);
                ps.setInt(2, userId);

                if (ps.executeUpdate() == 0) {
                    return "File not found or does not belong to this user.";
                }
            }

            if (filePath != null) {
                Files.deleteIfExists(Path.of(filePath));
            }
        }

        log(userId, "FILES_MODULE", "Deleted file ID " + fileId);
        return "File deleted from MySQL and storage folder.";
    }

    public List<String> noteQuickView(int userId) {
        List<String> notes = new ArrayList<>();
        String sql = "SELECT note_id, content FROM notes WHERE user_id = ? ORDER BY note_id DESC LIMIT 6";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                notes.add("#" + rs.getInt("note_id") + ": " + rs.getString("content"));
            }
        } catch (Exception e) {
            notes.add("Could not load notes.");
        }

        return notes;
    }

    public List<String> fileQuickView(int userId) {
        List<String> files = new ArrayList<>();
        String sql = "SELECT file_id, file_name FROM saved_files WHERE user_id = ? ORDER BY file_id DESC LIMIT 6";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                files.add("#" + rs.getInt("file_id") + ": " + rs.getString("file_name"));
            }
        } catch (Exception e) {
            files.add("Could not load files.");
        }

        return files;
    }

    public void log(int userId, String module, String message) {
        String sql = "INSERT INTO activity_logs (user_id, module_name, log_message) VALUES (?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, module);
            ps.setString(3, message);
            ps.executeUpdate();
        } catch (Exception ignored) {
        }
    }

    private String hash(String text) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] encoded = digest.digest(text.getBytes());

        StringBuilder result = new StringBuilder();

        for (byte b : encoded) {
            result.append(String.format("%02x", b));
        }

        return result.toString();
    }
}