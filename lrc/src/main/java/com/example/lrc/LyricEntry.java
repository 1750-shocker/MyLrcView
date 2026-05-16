package com.example.lrc;

import android.text.StaticLayout;

import java.util.Collections;
import java.util.List;

public class LyricEntry {
    long timestamp;        // 时间戳（毫秒）
    String text;           // 歌词文本
    float offsetY;         // 距离顶部的累计偏移量
    float lineHeight;      // 折行后的高度
    StaticLayout normalLayout;
    StaticLayout activeLayout;
    StaticLayout highlightLayout;
    final List<WordPiece> wordPieces;
    float[] wordPieceWidths = new float[0];
    float totalHighlightWidth;

    public LyricEntry(long timestamp, String text) {
        this(timestamp, text, Collections.emptyList());
    }

    public LyricEntry(long timestamp, String text, List<WordPiece> wordPieces) {
        this.timestamp = timestamp;
        this.text = text;
        this.wordPieces = wordPieces == null ? Collections.emptyList() : wordPieces;
    }

    boolean hasWordPieces() {
        return !wordPieces.isEmpty();
    }

    void initHighlightData(float[] widths, float totalWidth) {
        wordPieceWidths = widths == null ? new float[0] : widths;
        totalHighlightWidth = Math.max(0f, totalWidth);
    }

    float getHighlightedFlowWidth(long progressMs) {
        if (totalHighlightWidth <= 0f) {
            return 0f;
        }
        if (!hasWordPieces()) {
            return progressMs >= timestamp ? totalHighlightWidth : 0f;
        }
        if (progressMs <= wordPieces.get(0).startTimeMs) {
            return 0f;
        }
        float highlightedWidth = 0f;
        for (int i = 0; i < wordPieces.size(); i++) {
            WordPiece piece = wordPieces.get(i);
            float pieceWidth = i < wordPieceWidths.length ? wordPieceWidths[i] : 0f;
            if (progressMs >= piece.endTimeMs) {
                highlightedWidth += pieceWidth;
                continue;
            }
            if (progressMs <= piece.startTimeMs) {
                break;
            }
            highlightedWidth += getPartialWidth(piece, pieceWidth, progressMs);
            break;
        }
        return Math.min(totalHighlightWidth, highlightedWidth);
    }

    private float getPartialWidth(WordPiece piece, float pieceWidth, long progressMs) {
        if (pieceWidth <= 0f) {
            return 0f;
        }
        long duration = Math.max(1L, piece.endTimeMs - piece.startTimeMs);
        float ratio = Math.max(0f, Math.min(1f, (progressMs - piece.startTimeMs) / (float) duration));
        return pieceWidth * ratio;
    }
}
