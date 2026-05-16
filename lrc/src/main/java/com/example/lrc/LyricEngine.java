package com.example.lrc;

import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.util.List;

public class LyricEngine {
    List<LyricEntry> entries;

    public LyricEngine(List<LyricEntry> entries) {
        this.entries = entries;
    }

    public void init(TextPaint normalPaint, TextPaint activePaint, int normalWidth, int activeWidth, float extraLineSpacing) {
        float offsetY = 0f;
        for (LyricEntry entry : entries) {
            entry.normalLayout = buildLayout(entry.text, normalPaint, normalWidth);
            entry.activeLayout = buildLayout(entry.text, activePaint, activeWidth);
            entry.highlightLayout = buildLayout(entry.text, activePaint, activeWidth);
            entry.initHighlightData(buildWordPieceWidths(entry, activePaint), getLayoutFlowWidth(entry.highlightLayout));
            entry.lineHeight = Math.max(entry.normalLayout.getHeight(), entry.activeLayout.getHeight()) + extraLineSpacing;
            entry.offsetY = offsetY;
            offsetY += entry.lineHeight;
        }
    }

    private static float[] buildWordPieceWidths(LyricEntry entry, TextPaint paint) {
        if (!entry.hasWordPieces()) {
            return new float[0];
        }
        float[] widths = new float[entry.wordPieces.size()];
        for (int i = 0; i < entry.wordPieces.size(); i++) {
            widths[i] = paint.measureText(entry.wordPieces.get(i).text);
        }
        return widths;
    }

    private static float getLayoutFlowWidth(StaticLayout layout) {
        float width = 0f;
        for (int i = 0; i < layout.getLineCount(); i++) {
            width += layout.getLineWidth(i);
        }
        return width;
    }

    static StaticLayout buildLayout(String text, TextPaint paint, int width) {
        return StaticLayout.Builder
                .obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build();
    }

    /**
     * 返回最后一个 timestamp ≤ timeMs 的索引，无则返回 -1
     * 边界：
     *   1. 空列表 → -1
     *   2. timeMs 比所有都早 → -1
     *   3. timeMs 恰好等于某个 timestamp → 返回那行
     *   4. timeMs 落在两行之间 → 返回前一行
     *   5. timeMs 比所有都晚 → 返回最后一行
     * @param timeMs 歌曲进度
     * @return 歌词（List<LyricEntry>）下标
     */
    public int findIndexAt(long timeMs) {
        if (entries == null || entries.isEmpty()) return -1;
        int lo = 0, hi = entries.size() - 1, result = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;    //防溢出
            if (entries.get(mid).timestamp <= timeMs) {
                result = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return result;
    }
}
