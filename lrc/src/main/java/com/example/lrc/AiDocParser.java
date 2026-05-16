package com.example.lrc;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AiDocParser {

    private AiDocParser() {
    }

    public static List<LyricEntry> parse(String rawDocument) {
        List<LyricEntry> entries = new ArrayList<>();
        if (rawDocument == null || rawDocument.trim().isEmpty()) {
            return entries;
        }
        try {
            JSONArray sentences = new JSONArray(rawDocument);
            for (int i = 0; i < sentences.length(); i++) {
                JSONObject sentence = sentences.optJSONObject(i);
                if (sentence == null) {
                    continue;
                }
                long start = sentence.optLong("start", 0L);
                String text = sentence.optString("text", "").trim();
                if (text.isEmpty()) {
                    continue;
                }
                List<WordPiece> pieces = new ArrayList<>();
                JSONArray wordPieces = sentence.optJSONArray("wordPieces");
                if (wordPieces != null) {
                    for (int j = 0; j < wordPieces.length(); j++) {
                        JSONObject piece = wordPieces.optJSONObject(j);
                        if (piece == null) {
                            continue;
                        }
                        String word = piece.optString("word", "");
                        if (word.isEmpty()) {
                            continue;
                        }
                        pieces.add(new WordPiece(
                                piece.optLong("start", start),
                                piece.optLong("end", start),
                                word
                        ));
                    }
                }
                entries.add(new LyricEntry(start, text, pieces));
            }
        } catch (JSONException ignored) {
        }
        return entries;
    }
}
