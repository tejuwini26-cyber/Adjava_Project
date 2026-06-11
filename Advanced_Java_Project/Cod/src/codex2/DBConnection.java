package codex2;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {
    private static final String URL =
            "jdbc:mysql://localhost:3306/codex2_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata";

    private static final String MYSQL_USERNAME = "TEJU";
    private static final String MYSQL_PASSWORD = "TT88";

    private static final String ADMIN_URL =
            "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata";

    private static final String ADMIN_USERNAME = "root";
    private static final String ADMIN_PASSWORD = "your_root_mysql_password";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("MySQL Connector/J jar is not added to Build Path.", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, MYSQL_USERNAME, MYSQL_PASSWORD);
    }

    public static Connection getAdminConnection() throws SQLException {
        return DriverManager.getConnection(ADMIN_URL, ADMIN_USERNAME, ADMIN_PASSWORD);
    }
}