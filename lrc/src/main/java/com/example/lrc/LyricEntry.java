package com.example.lrc;

import android.text.StaticLayout;

public class LyricEntry {
    long timestamp;        // 时间戳（毫秒）
    String text;           // 歌词文本
    float offsetY;         // 距离顶部的累计偏移量
    float lineHeight;      // 折行后的高度
    StaticLayout normalLayout;
    StaticLayout activeLayout;

    public LyricEntry(long timestamp, String text) {
        this.timestamp = timestamp;
        this.text = text;
    }
}
