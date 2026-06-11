package codex2;

public class EncryptionModule {
    public String caesar(String text, int shift) {
        if (text == null || text.isEmpty()) return "Usage: encrypt/decrypt <text>";
        StringBuilder result = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isUpperCase(c)) result.append((char) ('A' + (c - 'A' + shift + 26) % 26));
            else if (Character.isLowerCase(c)) result.append((char) ('a' + (c - 'a' + shift + 26) % 26));
            else result.append(c);
        }
        return result.toString();
    }

    public String rot13(String text) {
        return caesar(text, 13);
    }
}