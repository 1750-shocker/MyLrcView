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
        normalPaint.setColor(0xFF888888);

        activePaint = new TextPaint();
        activePaint.setAntiAlias(true);
        activePaint.setTextSize(sp(50f));
        activePaint.setColor(0xFFFFFFFF);
    }

    public void setNormalColor(int color) {
        normalPaint.setColor(color);
        invalidate();
    }

    public void setActiveColor(int color) {
        activePaint.setColor(color);
        invalidate();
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
            engine.init(normalPaint, activePaint, getWidth());
            snapToCurrent();
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (engine != null) {
            engine.init(normalPaint, activePaint, w);
            snapToCurrent();
        }
    }

    /** 按当前 currentIndex 把 scrollY 定到"该行在屏幕中央"位置；-1 时第一行位于中央下方一行 */
    private void snapToCurrent() {
        if (engine.entries.isEmpty() || getHeight() == 0) return;
        if (currentIndex < 0) {
            LyricEntry first = engine.entries.get(0);
            scrollY = -(getHeight() - first.lineHeight) / 2f - first.lineHeight;
        } else {
            LyricEntry entry = engine.entries.get(currentIndex);
            scrollY = entry.offsetY - (getHeight() - entry.lineHeight) / 2f;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (engine == null || engine.entries.isEmpty()) return;
        for (int i = 0; i < engine.entries.size(); i++) {
            LyricEntry entry = engine.entries.get(i);
            float y = entry.offsetY - scrollY;
            if (y + entry.lineHeight < 0) continue;
            if (y > getHeight()) break;
            canvas.save();
            canvas.translate(0, y);
            if (i == currentIndex) entry.activeLayout.draw(canvas);
            else entry.normalLayout.draw(canvas);
            canvas.restore();
        }
    }

    public void setProgress(long timeMs) {
        if (engine == null || engine.entries.isEmpty()) return;
        int idx = engine.findIndexAt(timeMs);
        if (idx == currentIndex) return;
        currentIndex = idx;
        snapToCurrent();
        invalidate();
    }

    public void setEdgeFadeEnabled(boolean enabled) {
        edgeFadeEnabled = enabled;
        invalidate();
    }
}
