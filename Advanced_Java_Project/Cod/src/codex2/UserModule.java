package codex2;

import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class UserModule {
    public String registerUser(String username, String password) throws Exception {
        username = username.trim();
        validateUsername(username);
        validatePassword(password);

        String sql = "INSERT INTO users (username, password_hash, role) "
                + "VALUES (?, ?, 'USER') "
                + "ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), role = COALESCE(role, 'USER')";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, username);
            ps.setString(2, hash(password));
            ps.executeUpdate();
        }

        String mysqlResult = createMysqlUser(username, password);

        return "Codex2.0 user is ready.\n"
                + "If this username already existed, its Codex2.0 password was reset to the password you entered.\n"
                + mysqlResult;
    }

    public UserSession loginUser(String username, String password) throws Exception {
        username = username.trim();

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

    public boolean userExists(String username) throws Exception {
        String sql = "SELECT user_id FROM users WHERE username = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, username.trim());
            ResultSet rs = ps.executeQuery();
            return rs.next();
        }
    }

    private String createMysqlUser(String username, String password) {
        try (Connection con = DBConnection.getAdminConnection();
             Statement st = con.createStatement()) {

            String safeUser = username.replace("'", "''");
            String safePassword = password.replace("\\", "\\\\").replace("'", "''");

            st.executeUpdate("CREATE USER IF NOT EXISTS '" + safeUser + "'@'localhost' IDENTIFIED BY '" + safePassword + "'");
            st.executeUpdate("ALTER USER '" + safeUser + "'@'localhost' IDENTIFIED BY '" + safePassword + "'");
            st.executeUpdate("GRANT SELECT, INSERT, UPDATE, DELETE ON codex2_db.* TO '" + safeUser + "'@'localhost'");
            st.executeUpdate("FLUSH PRIVILEGES");

            return "Matching MySQL user also created/updated.";

        } catch (Exception e) {
            return "Codex2.0 user was saved, but MySQL user creation/update failed: " + e.getMessage();
        }
    }

    private void validateUsername(String username) {
        if (username == null || !username.matches("[A-Za-z0-9_]{3,30}")) {
            throw new IllegalArgumentException("Username must be 3-30 characters. Use only letters, numbers, or underscore.");
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 3) {
            throw new IllegalArgumentException("Password must be at least 3 characters.");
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
