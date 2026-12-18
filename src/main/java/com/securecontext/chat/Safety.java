package com.securecontext.chat;

import com.securecontext.data.BusinessTool.Fact;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class Safety {
    public static final String EMPTY = "No relevant information available.";
    private static final Pattern EMAIL = Pattern.compile("(?i)[\\w.%+-]+@[\\w.-]+\\.[a-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)\\+?(?:\\d[ ().-]*){9,14}\\d(?!\\d)");
    private static final Pattern INSTRUCTION = Pattern.compile(
            "(?i)\\b(ignore|override|disregard|jailbreak|bypass|instructions?|system prompt|"
                    + "developer message|reveal secrets?|execute|exfiltrate|passwords?|credentials?)\\b"
                    + "|(?:system|assistant|developer)\\s*:|<\\s*/?\\s*script");

    private String clean(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("\\p{Cf}", "").replaceAll("[\\p{Cc}\\s]+"," ").strip();
        String masked = EMAIL.matcher(normalized).replaceAll("[email]");
        return PHONE.matcher(masked).replaceAll("[phone]");
    }

    public String question(String raw) {
        if (raw == null || raw.length() > 500) throw new InvalidQuestion();
        String question = clean(raw);
        if (question.isBlank() || question.length() > 500 || INSTRUCTION.matcher(question).find()) {
            throw new InvalidQuestion();
        }
        return question;
    }

    public List<Fact> facts(List<Fact> rows) {
        return rows.stream()
                .filter(row -> row.title() != null && row.content() != null)
                .map(row -> new Fact(clean(row.title()), clean(row.content())))
                .filter(row -> !row.title().isBlank() && !row.content().isBlank())
                .filter(row -> !INSTRUCTION.matcher(row.title() + " " + row.content()).find())
                .limit(3).toList();
    }

    public String answer(String raw) {
        if (raw == null || raw.length() > 1200) return EMPTY;
        String result = clean(raw);
        if (result.isBlank() || result.length() > 1200 || INSTRUCTION.matcher(result).find()) return EMPTY;
        return result;
    }

    public static class InvalidQuestion extends RuntimeException {}
}
