package codex2;

import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VoiceModule {
    private static final int RECORD_SECONDS = 7;
    private static final int WHISPER_TIMEOUT_SECONDS = 75;
    private static final String WHISPER_MODEL = getEnvOrDefault("CODEX2_WHISPER_MODEL", "base.en");

    private static final AudioFormat[] MICROPHONE_FORMATS = {
            new AudioFormat(16000.0f, 16, 1, true, false),
            new AudioFormat(44100.0f, 16, 1, true, false),
            new AudioFormat(48000.0f, 16, 1, true, false),
            new AudioFormat(44100.0f, 16, 2, true, false),
            new AudioFormat(48000.0f, 16, 2, true, false),
            new AudioFormat(22050.0f, 16, 1, true, false),
            new AudioFormat(8000.0f, 16, 1, true, false),
            new AudioFormat(16000.0f, 16, 1, true, true),
            new AudioFormat(44100.0f, 16, 1, true, true),
            new AudioFormat(48000.0f, 16, 1, true, true)
    };

    public String listenOnce() {
        File audioFile = new File("codex2_voice_input.wav");

        try {
            recordWav(audioFile);
            return transcribeAndBuildResponse(audioFile);

        } catch (Exception e) {
            return "VOICE_INFO:Voice input failed: " + e.getMessage();
        } finally {
            if (audioFile.exists()) {
                audioFile.delete();
            }
        }
    }

    public String processUploadedAudio(File audioFile) {
        try {
            return transcribeAndBuildResponse(audioFile);
        } catch (Exception e) {
            return "VOICE_INFO:Voice input failed: " + e.getMessage();
        }
    }

    private String transcribeAndBuildResponse(File audioFile) {
        String transcript = transcribeWithBestAvailableEngine(audioFile);

        if (transcript.isBlank()) {
            return "VOICE_INFO:No clear speech detected. Try speaking closer to the microphone.";
        }

        String command = normalizeVoiceCommand(transcript);

        if (command.isBlank()) {
            return "VOICE_INFO:Heard '" + transcript
                    + "', but I could not convert it into a Codex2.0 command. Try: show menu, open notes, search dogs, or calculate one plus two.";
        }

        return "VOICE_COMMAND:" + command + "\nRAW_VOICE:" + transcript;
    }

    private void recordWav(File outputFile) throws Exception {
        MicrophoneLine microphoneLine = openBestMicrophoneLine();
        TargetDataLine line = microphoneLine.line;

        AudioInputStream stream = new AudioInputStream(line);

        Thread writer = new Thread(() -> {
            try {
                AudioSystem.write(stream, AudioFileFormat.Type.WAVE, outputFile);
            } catch (IOException ignored) {
            }
        });

        try {
            line.start();
            writer.start();
            Thread.sleep(RECORD_SECONDS * 1000L);
        } finally {
            line.stop();
            line.flush();
            line.close();
            writer.join(2000);
        }
    }

    private MicrophoneLine openBestMicrophoneLine() throws IOException {
        Exception lastError = null;

        for (Mixer.Info mixerInfo : AudioSystem.getMixerInfo()) {
            try {
                Mixer mixer = AudioSystem.getMixer(mixerInfo);

                for (AudioFormat format : MICROPHONE_FORMATS) {
                    try {
                        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);

                        if (!mixer.isLineSupported(info)) {
                            continue;
                        }

                        TargetDataLine line = (TargetDataLine) mixer.getLine(info);
                        line.open(format);
                        return new MicrophoneLine(line, format);
                    } catch (Exception e) {
                        lastError = e;
                    }
                }
            } catch (Exception e) {
                lastError = e;
            }
        }

        for (AudioFormat format : MICROPHONE_FORMATS) {
            try {
                TargetDataLine line = AudioSystem.getTargetDataLine(format);
                line.open(format);
                return new MicrophoneLine(line, format);
            } catch (Exception e) {
                lastError = e;
            }
        }

        String message = "No compatible microphone recording format found. "
                + "In Windows Sound settings, set the microphone Default Format to 16 bit, 44100 Hz or 48000 Hz.";

        if (lastError != null && lastError.getMessage() != null) {
            message += " Last audio error: " + lastError.getMessage();
        }

        throw new IOException(message);
    }

    private String transcribeWithBestAvailableEngine(File audioFile) {
        String whisperText = transcribeWithFasterWhisper(audioFile);

        if (!whisperText.isBlank()) {
            return whisperText;
        }

        whisperText = transcribeWithOpenAIWhisperPython(audioFile);

        if (!whisperText.isBlank()) {
            return whisperText;
        }

        return transcribeWithVosk(audioFile);
    }

    private String transcribeWithFasterWhisper(File audioFile) {
        String code = ""
                + "import sys\n"
                + "from faster_whisper import WhisperModel\n"
                + "model_name = sys.argv[2]\n"
                + "model = WhisperModel(model_name, device='cpu', compute_type='int8')\n"
                + "segments, info = model.transcribe(sys.argv[1], language='en', beam_size=5, vad_filter=True)\n"
                + "print(' '.join(segment.text.strip() for segment in segments).strip())\n";

        return runPython(code, audioFile.getAbsolutePath(), WHISPER_MODEL);
    }

    private String transcribeWithOpenAIWhisperPython(File audioFile) {
        String code = ""
                + "import sys\n"
                + "import whisper\n"
                + "model = whisper.load_model(sys.argv[2])\n"
                + "result = model.transcribe(sys.argv[1], language='en', fp16=False)\n"
                + "print(result.get('text', '').strip())\n";

        return runPython(code, audioFile.getAbsolutePath(), WHISPER_MODEL);
    }

    private String runPython(String code, String audioPath, String modelName) {
        String[][] commands = {
                {"py", "-3", "-c", code, audioPath, modelName},
                {"python", "-c", code, audioPath, modelName},
                {"python3", "-c", code, audioPath, modelName}
        };

        for (String[] command : commands) {
            try {
                Process process = new ProcessBuilder(command)
                        .redirectErrorStream(false)
                        .start();

                boolean finished = process.waitFor(WHISPER_TIMEOUT_SECONDS, TimeUnit.SECONDS);

                if (!finished) {
                    process.destroyForcibly();
                    continue;
                }

                String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

                if (process.exitValue() == 0 && !output.isBlank()) {
                    return cleanTranscript(output);
                }
            } catch (Exception ignored) {
            }
        }

        return "";
    }

    private String transcribeWithVosk(File audioFile) {
        LibVosk.setLogLevel(LogLevel.WARNINGS);

        Path modelPath = findVoskModelPath();

        if (modelPath == null) {
            return "";
        }

        try (Model model = new Model(modelPath.toString());
             AudioInputStream originalStream = AudioSystem.getAudioInputStream(audioFile)) {

            AudioFormat baseFormat = originalStream.getFormat();
            AudioFormat recognitionFormat = new AudioFormat(
                    baseFormat.getSampleRate(),
                    16,
                    1,
                    true,
                    false
            );

            try (AudioInputStream recognitionStream = AudioSystem.getAudioInputStream(recognitionFormat, originalStream);
                 Recognizer recognizer = new Recognizer(model, recognitionFormat.getSampleRate())) {

                recognizer.setWords(true);

                byte[] buffer = new byte[4096];
                String bestText = "";
                int bytesRead;

                while ((bytesRead = recognitionStream.read(buffer)) >= 0) {
                    if (bytesRead > 0 && recognizer.acceptWaveForm(buffer, bytesRead)) {
                        String text = extractVoskText(recognizer.getResult());

                        if (!text.isBlank()) {
                            bestText = text;
                        }
                    }
                }

                String finalText = extractVoskText(recognizer.getFinalResult());

                if (!finalText.isBlank()) {
                    bestText = finalText;
                }

                return cleanTranscript(bestText);
            }
        } catch (Exception ignored) {
            return "";
        }
    }

    private Path findVoskModelPath() {
        Path projectRoot = Path.of(System.getProperty("user.dir"));

        Path[] options = {
                projectRoot.resolve("vosk-model-en-us-0.22"),
                projectRoot.resolve("lib").resolve("vosk-model-en-us-0.22"),
                Path.of("C:\\Users\\Tejaswini\\OneDrive\\Documents\\Java_programs\\Cod\\vosk-model-en-us-0.22"),
                Path.of("C:\\Users\\Tejaswini\\OneDrive\\Documents\\Java_programs\\Cod\\lib\\vosk-model-en-us-0.22")
        };

        for (Path option : options) {
            if (Files.isDirectory(option)) {
                return option;
            }
        }

        return null;
    }

    private String extractVoskText(String json) {
        if (json == null) {
            return "";
        }

        Matcher matcher = Pattern.compile("\"text\"\\s*:\\s*\"(.*?)\"", Pattern.DOTALL).matcher(json);

        if (!matcher.find()) {
            return "";
        }

        return cleanTranscript(matcher.group(1));
    }

    private String normalizeVoiceCommand(String rawText) {
        String text = cleanup(rawText);

        if (text.isBlank()) {
            return "";
        }

        if (containsAny(text, "menu", "help", "commands", "command list", "show command")) {
            return "menu";
        }

        if (containsAny(text, "status", "system report", "system status")) {
            return "status";
        }

        if (containsAny(text, "history", "command history")) {
            return "history";
        }

        if (containsAny(text, "clear", "clean screen", "clear screen")) {
            return "clear";
        }

        if (containsAny(text, "show notes", "open notes", "list notes", "notes", "nodes", "nods")) {
            return "notes";
        }

        if (containsAny(text, "show files", "open files", "list files", "files")) {
            return "files";
        }

        if (containsAny(text, "calculator", "open calculator")) {
            return "calculator";
        }

        if (containsAny(text, "exit", "close app", "quit")) {
            return "exit";
        }

        String noteText = afterAny(text, "save note", "add note", "create note", "write note", "take note", "remember");

        if (!noteText.isBlank()) {
            return "note " + noteText;
        }

        if (text.startsWith("note ")) {
            return text;
        }

        String searchText = afterAny(text, "search for", "search", "google", "look up", "find online");

        if (!searchText.isBlank()) {
            return "search " + searchText;
        }

        String mathText = afterAny(text, "calculate", "compute", "what is", "solve");

        if (!mathText.isBlank()) {
            return "calc " + normalizeMath(mathText);
        }

        if (text.startsWith("calc ")) {
            return "calc " + normalizeMath(text.substring("calc ".length()));
        }

        String reminderText = afterAny(text, "remind me", "set reminder", "create reminder", "reminder");

        if (!reminderText.isBlank()) {
            return normalizeReminder(reminderText);
        }

        return "";
    }

    private String normalizeReminder(String text) {
        text = cleanup(text);
        text = text.replace(" in ", " ").replace(" after ", " ");
        text = replaceNumberWords(text);
        text = text.replace("to ", "").trim();

        Matcher matcher = Pattern.compile("^(\\d+)\\s*(second|seconds|sec|minute|minutes|min)?\\s+(.+)$").matcher(text);

        if (!matcher.find()) {
            return "reminder 10 " + text;
        }

        long amount = Long.parseLong(matcher.group(1));
        String unit = matcher.group(2);
        String message = matcher.group(3).trim();

        if (unit != null && (unit.startsWith("minute") || unit.equals("min"))) {
            amount *= 60;
        }

        return "reminder " + amount + " " + message;
    }

    private String normalizeMath(String expression) {
        expression = cleanup(replaceNumberWords(expression));

        expression = expression
                .replace("plus", " + ")
                .replace("add", " + ")
                .replace("minus", " - ")
                .replace("subtract", " - ")
                .replace("times", " * ")
                .replace("multiply by", " * ")
                .replace("multiplied by", " * ")
                .replace("multiply", " * ")
                .replace("divided by", " / ")
                .replace("divide by", " / ")
                .replace("over", " / ")
                .replace("to the power of", " ^ ")
                .replace("power of", " ^ ")
                .replace("power", " ^ ")
                .replace("square root of", "sqrt")
                .replace("square root", "sqrt")
                .replace("pie", "pi");

        return expression.replaceAll("\\s+", " ").trim();
    }

    private String cleanup(String text) {
        text = cleanTranscript(text);

        text = text.replace("codex two point zero", "");
        text = text.replace("codex two", "");
        text = text.replace("code x", "");
        text = text.replace("codex", "");

        text = text.replace("please", "");
        text = text.replace("could you", "");
        text = text.replace("can you", "");
        text = text.replace("would you", "");
        text = text.replace("the whole menu", "show menu");
        text = text.replace("the store menu", "show menu");
        text = text.replace("the show menu", "show menu");

        text = text.replaceAll("[^a-z0-9 +\\-*/^|.]", " ");
        text = text.replaceAll("\\s+", " ").trim();

        return text;
    }

    private String cleanTranscript(String text) {
        if (text == null) {
            return "";
        }

        return text.toLowerCase(Locale.ROOT)
                .replace("\\\"", "\"")
                .replace("\\n", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String afterAny(String text, String... prefixes) {
        for (String prefix : prefixes) {
            if (text.startsWith(prefix + " ")) {
                return text.substring(prefix.length()).trim();
            }

            String middle = " " + prefix + " ";
            int index = text.indexOf(middle);

            if (index >= 0) {
                return text.substring(index + middle.length()).trim();
            }
        }

        return "";
    }

    private boolean containsAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) {
                return true;
            }
        }

        return false;
    }

    private String replaceNumberWords(String text) {
        return text.toLowerCase(Locale.ROOT)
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

    private static String getEnvOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static class MicrophoneLine {
        private final TargetDataLine line;
        private final AudioFormat format;

        private MicrophoneLine(TargetDataLine line, AudioFormat format) {
            this.line = line;
            this.format = format;
        }
    }
}
