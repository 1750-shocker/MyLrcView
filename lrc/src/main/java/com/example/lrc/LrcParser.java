package com.example.lrc;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LrcParser {

    private static final Pattern LINE_PATTERN =
            Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})](.*)");

    public static List<LyricEntry> parseLrc(String lrc) {
        List<LyricEntry> entries = new ArrayList<>();
        String[] lines = lrc.split("\n");
        for (String line : lines) {
            Matcher matcher = LINE_PATTERN.matcher(line);
            if (matcher.matches()) {
                int minutes = Integer.parseInt(Objects.requireNonNull(matcher.group(1)));
                int seconds = Integer.parseInt(Objects.requireNonNull(matcher.group(2)));
                String millisStr = matcher.group(3);
                int millis = Integer.parseInt(Objects.requireNonNull(millisStr));
                // 如果是2位毫秒，需要乘以10补齐到3位（如 "34" -> 340）
                if (millisStr.length() == 2) {
                    millis *= 10;
                }
                long timeMs = (long) minutes * 60 * 1000 + seconds * 1000L + millis;
                String text = Objects.requireNonNull(matcher.group(4)).trim();
                entries.add(new LyricEntry(timeMs, text));
            }
        }
        return entries;
    }

    public static List<LyricEntry> parseHimalayaAiDocument(String rawDocument) {
        return AiDocParser.parse(rawDocument);
    }
}
