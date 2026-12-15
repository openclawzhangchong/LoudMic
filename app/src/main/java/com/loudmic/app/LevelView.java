package com.loudmic.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 简单的实时音量电平条：低段青绿、偏高琥珀、接近削顶变红。
 */
public class LevelView extends View {

    private static final int BARS = 32;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;

    private float target = 0f;
    private float shown = 0f;

    public LevelView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
    }

    public void setLevel(float level) {
        target = Math.max(0f, Math.min(1f, level));
        if (target > shown) shown = target;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        // 电平衰减（峰值保持 + 平滑回落）
        if (shown > target) {
            shown = Math.max(target, shown * 0.82f);
        }

        float gap = 3f * density;
        float barW = (w - gap * (BARS - 1)) / BARS;
        if (barW <= 0) return;
        float radius = Math.min(barW / 2f, 4f * density);
        int lit = Math.round(shown * BARS);

        for (int i = 0; i < BARS; i++) {
            float left = i * (barW + gap);
            rect.set(left, 0, left + barW, h);
            if (i < lit) {
                paint.setColor(barColor(i));
            } else {
                paint.setColor(0xFF1C2A3E);
            }
            canvas.drawRoundRect(rect, radius, radius, paint);
        }

        if (shown > target + 0.001f) {
            postInvalidateOnAnimation();
        }
    }

    private int barColor(int i) {
        float f = i / (float) (BARS - 1);
        if (f < 0.65f) return 0xFF22D3A6;
        if (f < 0.86f) return 0xFFFBBF24;
        return 0xFFF87171;
    }
}
