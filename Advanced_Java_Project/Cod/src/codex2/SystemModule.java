package codex2;

import java.time.LocalDateTime;

public class SystemModule {
    public String status(int commandCount, int recordCount) {
        return String.join(System.lineSeparator(),
                "Project: Codex2.0",
                "Time: " + LocalDateTime.now(),
                "OS: " + System.getProperty("os.name"),
                "Java: " + System.getProperty("java.version"),
                "Commands used: " + commandCount,
                "DB records: " + recordCount);
    }
}
