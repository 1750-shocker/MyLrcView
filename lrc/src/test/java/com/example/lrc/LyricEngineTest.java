package com.example.lrc;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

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
}
