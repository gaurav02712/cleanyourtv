package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * Focus highlight with a 100% transparent interior (never blurs or washes out the app icon),
 * a dual Apple Liquid Glass border rim, and a smooth 12-ring app-coloured outer halo glow.
 */
public class GlassView extends View {

    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerRim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF innerRect = new RectF();
    private final float density;
    private float radius;
    /** Glow colour as 0xRRGGBB: white normally, or the focused app's accent colour. */
    private int glowRgb = 0xFFFFFF;
    /** Glow strength: vivid for app-coloured halo around the border. */
    private int glowAlpha = 0x40;

    public GlassView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        radius = 20f * density;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(2.4f * density);
        rim.setColor(0xF2FFFFFF);
        innerRim.setStyle(Paint.Style.STROKE);
        innerRim.setStrokeWidth(1.1f * density);
        innerRim.setColor(0x70FFFFFF);
        glow.setStyle(Paint.Style.STROKE);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    /** Tints the rim and the outer glow; 0 restores the plain white glass. */
    void setAccent(int argb) {
        if (argb == 0) {
            glowRgb = 0xFFFFFF;
            glowAlpha = 0x40;
            rim.setColor(0xF2FFFFFF);
        } else {
            glowRgb = argb & 0xFFFFFF;
            glowAlpha = 0x88;
            // The outer rim is the app accent lifted towards white so the edge reads as refractive glass.
            int r = (((glowRgb >> 16) & 0xFF) + 255 * 2) / 3,
                g = (((glowRgb >> 8) & 0xFF) + 255 * 2) / 3,
                b = ((glowRgb & 0xFF) + 255 * 2) / 3;
            rim.setColor(0xF8000000 | (r << 16) | (g << 8) | b);
        }
        invalidate();
    }

    /** Keeps 100% transparent center across all styles so icons are never milky or frosted. */
    void setStyle(String style) {
        invalidate();
    }

    void setRadius(float px) {
        radius = px;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float inset = 6f * density;   // room for the outer glow
        rect.set(inset, inset, getWidth() - inset, getHeight() - inset);

        // 1. Outer 12-ring app-coloured halo glow around the outside of the border
        int rings = 12;
        float step = inset / rings;
        glow.setStrokeWidth(step + 0.5f);
        for (int i = 0; i < rings; i++) {
            float o = step * (i + 0.5f);
            float t = 1f - (float) i / rings;
            glow.setColor(Math.round(glowAlpha * t) << 24 | glowRgb);
            canvas.drawRoundRect(rect.left - o, rect.top - o, rect.right + o, rect.bottom + o,
                    radius + o, radius + o, glow);
        }

        // 2. Dual Liquid Glass border with 100% transparent interior (zero fill/sheen over the icon)
        canvas.drawRoundRect(rect, radius, radius, rim);
        float d = 1.8f * density;
        innerRect.set(rect.left + d, rect.top + d, rect.right - d, rect.bottom - d);
        canvas.drawRoundRect(innerRect, Math.max(0f, radius - d), Math.max(0f, radius - d), innerRim);
    }
}
