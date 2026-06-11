package codex2;

import java.awt.Desktop;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SearchModule {
    public String searchWeb(String query) throws Exception {
        if (query == null || query.trim().isEmpty()) {
            return "Usage: search <query>\nExample: search dogs";
        }

        String encodedQuery = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8);
        String url = "https://www.google.com/search?q=" + encodedQuery;
        URI uri = new URI(url);

        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
                return "Opened browser search for: " + query;
            }
        } catch (Exception ignored) {
        }

        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            new ProcessBuilder("cmd", "/c", "start", "", url).start();
            return "Opened browser search for: " + query;
        }

        return "Could not open browser automatically. Search URL: " + url;
    }

    public String fetchFirstLine(String urlText) throws Exception {
        if (urlText == null || urlText.trim().isEmpty()) {
            return "Usage: fetch <url>\nExample: fetch https://example.com";
        }

        String target = urlText.trim().startsWith("http") ? urlText.trim() : "https://" + urlText.trim();
        HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();
        connection.setInstanceFollowRedirects(true);
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("User-Agent", "Codex2.0 Assistant/1.0");
        connection.setRequestProperty("Accept", "text/html,text/plain,application/json,*/*");

        int status = connection.getResponseCode();
        String type = connection.getContentType();
        InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();

        if (stream == null) {
            return "Fetched URL: " + target + "\nStatus: " + status + "\nNo readable content returned.";
        }

        String content = readLimited(stream, 180_000);
        StringBuilder response = new StringBuilder();
        response.append("Fetched URL: ").append(target).append('\n');
        response.append("Status: ").append(status);

        if (connection.getResponseMessage() != null) {
            response.append(' ').append(connection.getResponseMessage());
        }

        if (type != null && !type.isBlank()) {
            response.append("\nType: ").append(type);
        }

        String lowerType = type == null ? "" : type.toLowerCase(Locale.ROOT);

        if (lowerType.contains("html") || content.trim().startsWith("<!DOCTYPE") || content.trim().startsWith("<html")) {
            String title = extractHtmlTitle(content);
            String description = extractMetaDescription(content);

            if (!title.isBlank()) {
                response.append("\nTitle: ").append(title);
            }

            if (!description.isBlank()) {
                response.append("\nDescription: ").append(description);
            }

            String preview = htmlToPreview(content);

            if (!preview.isBlank()) {
                response.append("\nPreview: ").append(limit(preview, 320));
            }

            return response.toString();
        }

        response.append("\nPreview: ").append(limit(content.replaceAll("\\s+", " ").trim(), 500));
        return response.toString();
    }

    private String readLimited(InputStream stream, int limit) throws Exception {
        StringBuilder builder = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            char[] buffer = new char[4096];
            int read;

            while ((read = reader.read(buffer)) != -1 && builder.length() < limit) {
                builder.append(buffer, 0, Math.min(read, limit - builder.length()));
            }
        }

        return builder.toString();
    }

    private String extractHtmlTitle(String html) {
        Matcher matcher = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(html);
        return matcher.find() ? cleanHtmlText(matcher.group(1)) : "";
    }

    private String extractMetaDescription(String html) {
        Pattern pattern = Pattern.compile(
                "<meta[^>]+(?:name|property)=[\"'](?:description|og:description)[\"'][^>]+content=[\"'](.*?)[\"'][^>]*>",
                Pattern.CASE_INSENSITIVE | Pattern.DOTALL
        );
        Matcher matcher = pattern.matcher(html);
        return matcher.find() ? cleanHtmlText(matcher.group(1)) : "";
    }

    private String htmlToPreview(String html) {
        String text = html
                .replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?is)<svg.*?</svg>", " ")
                .replaceAll("(?is)<head.*?</head>", " ")
                .replaceAll("(?is)<[^>]+>", " ");

        return cleanHtmlText(text);
    }

    private String cleanHtmlText(String text) {
        return text
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replaceAll("&#\\d+;", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String limit(String value, int max) {
        if (value.length() <= max) {
            return value;
        }

        return value.substring(0, max - 3).trim() + "...";
    }
}
