package com.example.lrc;

public class WordPiece {
    final long startTimeMs;
    final long endTimeMs;
    final String text;

    public WordPiece(long startTimeMs, long endTimeMs, String text) {
        this.startTimeMs = startTimeMs;
        this.endTimeMs = endTimeMs;
        this.text = text == null ? "" : text;
    }
}
