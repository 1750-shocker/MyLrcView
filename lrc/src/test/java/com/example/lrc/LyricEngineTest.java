package com.example.lrc;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class LyricEngineTest {

    private LyricEngine engineWith(long... timestamps) {
        LyricEntry[] entries = new LyricEntry[timestamps.length];
        for (int i = 0; i < timestamps.length; i++) {
            entries[i] = new LyricEntry(timestamps[i], "");
        }
        return new LyricEngine(Arrays.asList(entries));
    }

    @Test
    public void emptyList_returnsMinusOne() {
        LyricEngine engine = new LyricEngine(Collections.emptyList());
        assertEquals(-1, engine.findIndexAt(1000));
    }

    @Test
    public void beforeAllEntries_returnsMinusOne() {
        LyricEngine engine = engineWith(5000, 10000);
        assertEquals(-1, engine.findIndexAt(0));
    }

    @Test
    public void exactMatch_returnsThatIndex() {
        LyricEngine engine = engineWith(1000, 3000, 6000);
        assertEquals(1, engine.findIndexAt(3000));
    }

    @Test
    public void betweenTwoEntries_returnsPrevious() {
        LyricEngine engine = engineWith(1000, 3000, 6000);
        assertEquals(1, engine.findIndexAt(4000));
    }

    @Test
    public void afterAllEntries_returnsLast() {
        LyricEngine engine = engineWith(1000, 3000, 6000);
        assertEquals(2, engine.findIndexAt(99000));
    }

    @Test
    public void highlightedFlowWidth_progressivelyIncreases() {
        LyricEntry entry = new LyricEntry(0, "你好世界", Arrays.asList(
                new WordPiece(0, 1000, "你好"),
                new WordPiece(1000, 2000, "世界")
        ));
        entry.initHighlightData(new float[]{40f, 60f}, 100f);
        assertTrue(entry.hasWordPieces());
        assertEquals(0f, entry.getHighlightedFlowWidth(0), 0.01f);
        assertEquals(20f, entry.getHighlightedFlowWidth(500), 0.01f);
        assertEquals(40f, entry.getHighlightedFlowWidth(1000), 0.01f);
        assertEquals(70f, entry.getHighlightedFlowWidth(1500), 0.01f);
        assertEquals(100f, entry.getHighlightedFlowWidth(2200), 0.01f);
    }
}
