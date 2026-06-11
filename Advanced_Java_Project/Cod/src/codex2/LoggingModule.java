package codex2;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;

public class LoggingModule {
    private final File logFile = new File("codex2_activity.log");

    public void log(String text) {
        try (FileWriter writer = new FileWriter(logFile, true)) {
            writer.write("[" + LocalDateTime.now() + "] " + text + System.lineSeparator());
        } catch (IOException ignored) {
        }
    }

    public String readLog() throws IOException {
        if (!logFile.exists()) return "No logs yet.";
        return Files.readString(logFile.toPath());
    }
}