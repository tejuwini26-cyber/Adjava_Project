package codex2;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class FileModule {
    private final File outputFolder = new File(
            "C:\\Users\\Tejaswini\\OneDrive\\Documents\\Java_programs\\Cod\\codex2_data\\files"
    );

    public String createFile(String args) throws IOException {
        if (args == null || args.trim().isEmpty()) {
            return "Usage: file <filename>|<content>";
        }

        String[] parts = args.split("\\|", 2);

        if (parts.length < 2) {
            return "Usage: file <filename>|<content>";
        }

        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }

        File file = new File(outputFolder, parts[0].trim());

        try (FileWriter writer = new FileWriter(file)) {
            writer.write(parts[1]);
        }

        return "File created: " + file.getAbsolutePath();
    }

    public String readFile(String filename) throws IOException {
        if (filename == null || filename.trim().isEmpty()) {
            return "Usage: read <filename>";
        }

        File file = new File(outputFolder, filename.trim());

        if (!file.exists()) {
            return "File not found: " + file.getAbsolutePath();
        }

        return Files.readString(file.toPath());
    }

    public List<String> getCreatedFiles() {
        List<String> files = new ArrayList<>();

        if (!outputFolder.exists()) {
            return files;
        }

        File[] listedFiles = outputFolder.listFiles();

        if (listedFiles == null) {
            return files;
        }

        for (File file : listedFiles) {
            if (file.isFile()) {
                files.add(file.getName());
            }
        }

        return files;
    }

    public String getFilePath(String filename) {
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }

        return new File(outputFolder, filename.trim()).getAbsolutePath();
    }
}
