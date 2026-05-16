package com.example.lrc;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Locale;

public class LyricView extends View {

    public interface OnSeekListener {
        void onSeekTo(long timeMs);
    }

    private static final long PREVIEW_TIMEOUT_MS = 3500L;

    private LyricEngine engine;
    private final LyricAnimator animator;
    private int currentIndex = -1;
    private boolean edgeFadeEnabled = true;

    private TextPaint normalPaint;
    private TextPaint activePaint;
    private TextPaint highlightPaint;
    private TextPaint timestampPaint;
    private Paint playButtonPaint;
    private Drawable playButtonDrawable;

    // 顶/底渐隐蒙层（DST_IN 把 dst 的 alpha 与 shader alpha 相乘）
    private Paint topFadePaint;
    private Paint bottomFadePaint;
    private float fadeHeightPx;
    private float textLeftPaddingPx;
    private float dragTextLeftPaddingPx;
    private float lineSpacingPx;

    // 颜色（normalPaint.color 会在 onDraw 里临时切换，用字段记住默认值以便恢复）
    private int normalColor = 0xFF888888;
    private int previewColor = 0xFFFFFFFF;

    // touch / preview 状态机
    private boolean isDragging;
    private boolean isPreviewing;
    private boolean pressedOnButton;
    private float lastTouchY;
    private float downY;
    private long currentProgressMs;
    private final int touchSlop;
    private final Handler previewHandler = new Handler(Looper.getMainLooper());
    private Runnable previewTimeoutRunnable;
    private OnSeekListener seekListener;

    public LyricView(Context context) {
        this(context, null);
    }

    public LyricView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LyricView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        float normalSize = sp(30f);
        float activeSize = sp(40f);
        float timestampSize = sp(28f);
        int activeCol = 0xFFFFFFFF;
        fadeHeightPx = dp(80f);

        if (attrs != null) {
            TypedArray ta = context.obtainStyledAttributes(
                    attrs, R.styleable.LyricView, defStyleAttr, 0);
            try {
                normalSize = ta.getDimension(R.styleable.LyricView_lrcNormalTextSize, normalSize);
                activeSize = ta.getDimension(R.styleable.LyricView_lrcActiveTextSize, activeSize);
                normalColor = ta.getColor(R.styleable.LyricView_lrcNormalColor, normalColor);
                activeCol = ta.getColor(R.styleable.LyricView_lrcActiveColor, activeCol);
                previewColor = ta.getColor(R.styleable.LyricView_lrcPreviewColor, previewColor);
                edgeFadeEnabled = ta.getBoolean(R.styleable.LyricView_lrcEdgeFadeEnabled, edgeFadeEnabled);
                fadeHeightPx = ta.getDimension(R.styleable.LyricView_lrcEdgeFadeHeight, fadeHeightPx);
                textLeftPaddingPx = ta.getDimension(R.styleable.LyricView_lrcTextLeftPadding, textLeftPaddingPx);
                dragTextLeftPaddingPx = ta.getDimension(R.styleable.LyricView_lrcDragTextLeftPadding, textLeftPaddingPx);
                lineSpacingPx = ta.getDimension(R.styleable.LyricView_lrcLineSpacing, lineSpacingPx);
                timestampSize = ta.getDimension(R.styleable.LyricView_lrcTimestampTextSize, timestampSize);
                playButtonDrawable = ta.getDrawable(R.styleable.LyricView_lrcPlayButtonSrc);
            } finally {
                ta.recycle();
            }
        }

        initPaints(normalSize, activeSize, timestampSize, activeCol);
        animator = new LyricAnimator(this);
        touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
    }

    private void initPaints(float normalTextSizePx, float activeTextSizePx, float timestampTextSizePx, int activeCol) {
        normalPaint = new TextPaint();
        normalPaint.setAntiAlias(true);
        normalPaint.setTextSize(normalTextSizePx);
        normalPaint.setColor(normalColor);

        activePaint = new TextPaint();
        activePaint.setAntiAlias(true);
        activePaint.setTextSize(activeTextSizePx);
        activePaint.setColor(normalColor);

        highlightPaint = new TextPaint();
        highlightPaint.setAntiAlias(true);
        highlightPaint.setTextSize(activeTextSizePx);
        highlightPaint.setColor(0xFFFFFFFF);
        highlightPaint.setAlpha(255);

        timestampPaint = new TextPaint();
        timestampPaint.setAntiAlias(true);
        timestampPaint.setTextSize(timestampTextSizePx);
        timestampPaint.setColor(previewColor);

        playButtonPaint = new Paint();
        playButtonPaint.setAntiAlias(true);
        playButtonPaint.setColor(0xFFFFFFFF);
        playButtonPaint.setStyle(Paint.Style.FILL);

        PorterDuffXfermode dstIn = new PorterDuffXfermode(PorterDuff.Mode.DST_IN);
        topFadePaint = new Paint();
        topFadePaint.setXfermode(dstIn);
        bottomFadePaint = new Paint();
        bottomFadePaint.setXfermode(dstIn);
    }

    public void setOnSeekListener(OnSeekListener l) {
        this.seekListener = l;
    }

    private float sp(float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
    }

    private float dp(float d) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, d, getResources().getDisplayMetrics());
    }

    private int layoutWidth(int viewWidth) {
        int reserve = (int) Math.max(textLeftPaddingPx, dragTextLeftPaddingPx);
        int w = viewWidth - reserve;
        return w > 0 ? w : viewWidth;
    }

    private int dragLayoutWidth(int viewWidth) {
        // Reserve right space for the widest possible timestamp ("00:00:00") plus a small gap
        float timestampReserve = timestampPaint.measureText("00:00:00") + dp(4f);
        int w = layoutWidth(viewWidth) - (int) timestampReserve;
        return w > 0 ? w : layoutWidth(viewWidth);
    }

    private float currentTextLeftPadding() {
        return (isDragging || isPreviewing) ? dragTextLeftPaddingPx : textLeftPaddingPx;
    }

    public void setLyrics(List<LyricEntry> entries) {
        engine = new LyricEngine(entries);
        currentIndex = -1;
        if (getWidth() > 0) {
            engine.init(normalPaint, activePaint, dragLayoutWidth(getWidth()), layoutWidth(getWidth()), lineSpacingPx);
            snapToCurrent();
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (engine != null) {
            engine.init(normalPaint, activePaint, dragLayoutWidth(w), layoutWidth(w), lineSpacingPx);
            snapToCurrent();
        }
        // 重建渐隐 shader（依赖高度）
        topFadePaint.setShader(new LinearGradient(
                0, 0, 0, fadeHeightPx,
                0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
        bottomFadePaint.setShader(new LinearGradient(
                0, h - fadeHeightPx, 0, h,
                0xFF000000, 0x00000000, Shader.TileMode.CLAMP));
    }

    private float computeTargetScrollY() {
        if (currentIndex < 0) {
            LyricEntry first = engine.entries.get(0);
            return -(getHeight() - first.lineHeight) / 2f - first.lineHeight;
        }
        LyricEntry entry = engine.entries.get(currentIndex);
        return entry.offsetY - (getHeight() - entry.lineHeight) / 2f;
    }

    private void snapToCurrent() {
        if (engine == null || engine.entries.isEmpty() || getHeight() == 0) return;
        animator.snapTo(computeTargetScrollY());
    }

    private void smoothScrollToCurrent() {
        if (engine == null || engine.entries.isEmpty() || getHeight() == 0) return;
        animator.animateTo(computeTargetScrollY());
    }

    /**
     * 找到当前 scrollY 下屏幕竖直中心最接近的歌词行索引
     */
    private int findLineNearestCenter() {
        if (engine == null || engine.entries.isEmpty()) return -1;
        float scrollY = animator.getValue();
        float centerY = scrollY + getHeight() / 2f;
        int best = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < engine.entries.size(); i++) {
            LyricEntry entry = engine.entries.get(i);
            float lineCenter = entry.offsetY + entry.lineHeight / 2f;
            float dist = Math.abs(lineCenter - centerY);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (engine == null || engine.entries.isEmpty()) return;
        float scrollY = animator.getValue();
        int previewIdx = (isDragging || isPreviewing) ? findLineNearestCenter() : -1;

        // 需要渐隐：先 saveLayer 到离屏缓冲，画完歌词再用 DST_IN 应用顶/底蒙层
        int layerSave = -1;
        if (edgeFadeEnabled) {
            layerSave = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
        }

        for (int i = 0; i < engine.entries.size(); i++) {
            LyricEntry entry = engine.entries.get(i);
            float y = entry.offsetY - scrollY;
            if (y + entry.lineHeight < 0) continue;
            if (y > getHeight()) break;
            canvas.save();
            canvas.translate(currentTextLeftPadding(), y);
            if (i == previewIdx) {
                normalPaint.setColor(previewColor);
                entry.normalLayout.draw(canvas);
                normalPaint.setColor(normalColor);
            } else if (i == currentIndex && !isDragging && !isPreviewing) {
                entry.activeLayout.draw(canvas);
                drawHighlightLayout(canvas, entry);
            } else {
                entry.normalLayout.draw(canvas);
            }
            canvas.restore();
        }

        if (previewIdx >= 0) {
            drawPreviewTimestamp(canvas, previewIdx, scrollY);
        }

        if (edgeFadeEnabled) {
            canvas.drawRect(0, 0, getWidth(), fadeHeightPx, topFadePaint);
            canvas.drawRect(0, getHeight() - fadeHeightPx, getWidth(), getHeight(), bottomFadePaint);
            canvas.restoreToCount(layerSave);
        }

        // 按钮在渐隐外绘制，始终完全不透明
        if (isDragging || isPreviewing) {
            drawPlayButton(canvas);
        }
    }

    private void drawPreviewTimestamp(Canvas canvas, int previewIdx, float scrollY) {
        LyricEntry entry = engine.entries.get(previewIdx);
        String text = formatTimestamp(entry.timestamp);
        // 靠 LyricView 右边缘
        float x = getWidth() - timestampPaint.measureText(text);
        // 竖直中心对齐 normalLayout 的可见文本区域
        float topY = entry.offsetY - scrollY;
        float visualCenterY = topY + entry.normalLayout.getHeight() / 2f;
        Paint.FontMetrics fm = timestampPaint.getFontMetrics();
        float baselineY = visualCenterY - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(text, x, baselineY, timestampPaint);
    }

    private void drawHighlightLayout(Canvas canvas, LyricEntry entry) {
        if (entry.highlightLayout == null) {
            return;
        }
        float remainingWidth = entry.getHighlightedFlowWidth(currentProgressMs);
        if (remainingWidth <= 0f) {
            return;
        }
        for (int line = 0; line < entry.highlightLayout.getLineCount() && remainingWidth > 0f; line++) {
            float lineWidth = entry.highlightLayout.getLineWidth(line);
            if (lineWidth <= 0f) {
                continue;
            }
            float revealWidth = Math.min(remainingWidth, lineWidth);
            float lineLeft = entry.highlightLayout.getLineLeft(line);
            int lineTop = entry.highlightLayout.getLineTop(line);
            int lineBottom = entry.highlightLayout.getLineBottom(line);
            canvas.save();
            canvas.clipRect(lineLeft, lineTop, lineLeft + revealWidth, lineBottom);
            entry.highlightLayout.draw(canvas);
            canvas.restore();
            remainingWidth -= lineWidth;
        }
    }

    private static String formatTimestamp(long ms) {
        long totalSec = ms / 1000;
        long hours = totalSec / 3600;
        long minutes = (totalSec % 3600) / 60;
        long seconds = totalSec % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private void drawPlayButton(Canvas canvas) {
        float centerY = getHeight() / 2f;
        if (playButtonDrawable != null) {
            int iw = playButtonDrawable.getIntrinsicWidth();
            int ih = playButtonDrawable.getIntrinsicHeight();
            int w = iw > 0 ? iw : (int) dp(40f);
            int h = ih > 0 ? ih : (int) dp(40f);
            playButtonDrawable.setBounds(0, (int) (centerY - h / 2f), w, (int) (centerY + h / 2f));
            playButtonDrawable.draw(canvas);
        } else {
            // 等边三角形：底边长 size，底边在左侧，尖朝右
            float size = dp(20f);
            float apexX = size * (float) Math.sqrt(3) / 2f;
            Path path = new Path();
            path.moveTo(0, centerY - size / 2f);
            path.lineTo(0, centerY + size / 2f);
            path.lineTo(apexX, centerY);
            path.close();
            canvas.drawPath(path, playButtonPaint);
        }
    }

    private boolean isPointInPlayButton(float x, float y) {
        float centerY = getHeight() / 2f;
        float hitHalfH = dp(24f);
        float hitRight;
        if (playButtonDrawable != null) {
            int iw = playButtonDrawable.getIntrinsicWidth();
            hitRight = (iw > 0 ? iw : dp(40f)) + dp(8f);
        } else {
            hitRight = dp(20f) * (float) Math.sqrt(3) / 2f + dp(8f);
        }
        return x >= 0 && x <= hitRight && Math.abs(y - centerY) <= hitHalfH;
    }

    public void setProgress(long timeMs) {
        if (engine == null || engine.entries.isEmpty()) return;
        currentProgressMs = timeMs;
        int idx = engine.findIndexAt(timeMs);
        if (idx == currentIndex) {
            if (idx >= 0 && idx < engine.entries.size() && engine.entries.get(idx).hasWordPieces()) {
                invalidate();
            }
            return;
        }
        currentIndex = idx;
        if (!isDragging && !isPreviewing) {
            smoothScrollToCurrent();
        }
        invalidate();
        // 拖动/预览期间只更新索引，滚动位置保持；超时/tap 后会归位
    }

    @Override
    public boolean performClick() {
        super.performClick();
        // 触发点击时的行为（如果需要）
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float y = e.getY();
        float x = e.getX();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = y;
                lastTouchY = y;
                if (isPreviewing && isPointInPlayButton(x, y)) {
                    pressedOnButton = true;
                    cancelPreviewTimeout();
                } else {
                    pressedOnButton = false;
                    isDragging = true;
                    isPreviewing = false;
                    cancelPreviewTimeout();
                    animator.cancel();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pressedOnButton) {
                    // 按住按钮然后滑走 → 转为拖动
                    if (Math.abs(y - downY) > touchSlop) {
                        pressedOnButton = false;
                        isDragging = true;
                        lastTouchY = y;
                        animator.cancel();
                    }
                    return true;
                }
                if (isDragging) {
                    float dy = y - lastTouchY;
                    lastTouchY = y;
                    animator.snapTo(animator.getValue() - dy);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pressedOnButton) {
                    pressedOnButton = false;
                    int previewIdx = findLineNearestCenter();
                    isPreviewing = false;
                    if (previewIdx >= 0) {
                        currentIndex = previewIdx;
                        smoothScrollToCurrent();
                        if (seekListener != null) {
                            seekListener.onSeekTo(engine.entries.get(previewIdx).timestamp);
                        }
                    }
                    performClick();
                    invalidate();
                } else if (isDragging) {
                    isDragging = false;
                    isPreviewing = true;
                    schedulePreviewTimeout();
                    invalidate();
                }
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void schedulePreviewTimeout() {
        cancelPreviewTimeout();
        previewTimeoutRunnable = () -> {
            isPreviewing = false;
            smoothScrollToCurrent();
            invalidate();
        };
        previewHandler.postDelayed(previewTimeoutRunnable, PREVIEW_TIMEOUT_MS);
    }

    private void cancelPreviewTimeout() {
        if (previewTimeoutRunnable != null) {
            previewHandler.removeCallbacks(previewTimeoutRunnable);
            previewTimeoutRunnable = null;
        }
    }
}
