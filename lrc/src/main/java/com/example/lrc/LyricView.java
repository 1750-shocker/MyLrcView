package com.example.lrc;

import android.content.Context;
import android.graphics.Canvas;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.List;

public class LyricView extends View {

    private LyricEngine engine;
    private float scrollY;
    private int currentIndex = -1;
    private boolean edgeFadeEnabled = true;

    private TextPaint normalPaint;
    private TextPaint activePaint;

    public LyricView(Context context) {
        this(context, null);
    }

    public LyricView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LyricView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        normalPaint = new TextPaint();
        normalPaint.setAntiAlias(true);
        normalPaint.setTextSize(sp(40f));

        activePaint = new TextPaint();
        activePaint.setAntiAlias(true);
        activePaint.setTextSize(sp(50f));
    }

    private float sp(float sp) {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            sp,
            getResources().getDisplayMetrics()
        );
    }

    public void setLyrics(List<LyricEntry> entries) {
        engine = new LyricEngine(entries);
        currentIndex = -1;
        if (getWidth() > 0) {
            engine.init(normalPaint, getWidth());
            resetScroll();
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (engine != null) {
            engine.init(normalPaint, w);
            resetScroll();
        }
    }

    /** 前奏期（currentIndex == -1）把第一行停在中央偏下一行的位置 */
    private void resetScroll() {
        if (engine.entries.isEmpty()) return;
        LyricEntry first = engine.entries.get(0);
        scrollY = -(getHeight() - first.lineHeight) / 2f - first.lineHeight;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // TODO: draw lyric lines using engine, scrollY, normalPaint, activePaint
    }

    public void setProgress(long timeMs) {
        if (engine == null || engine.entries.isEmpty()) return;
        int idx = engine.findIndexAt(timeMs);
        if (idx == currentIndex) return;
        currentIndex = idx;
        if (idx < 0) {
            resetScroll();
        } else {
            LyricEntry entry = engine.entries.get(idx);
            scrollY = entry.offsetY - (getHeight() - entry.lineHeight) / 2f;
        }
        invalidate();
    }

    public void setEdgeFadeEnabled(boolean enabled) {
        edgeFadeEnabled = enabled;
        invalidate();
    }
}
