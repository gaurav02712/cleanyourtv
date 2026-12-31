package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Draws the tvOS / Apple Liquid Glass style band behind the active row and keeps concentric padding. */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerRim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF innerRect = new RectF();

    /** Extra band below the tiles for their names (always_show_names), in px. */
    private final float namesRoom;
    /** Light glass like the top bar's pills (config.xml dock_glass): a white tint that fades downwards. */
    private final boolean lightGlass;
    /** Padding all round the tiles equal to the gap between them (config.xml dock_even_padding). */
    private final boolean evenPadding;
    /** The band's top and bottom the glass gradient was made for; it is remade when they move. */
    private float shaderTop = Float.NaN, shaderBottom = Float.NaN;
    /** Draw the band and its edge (config.xml dock_band); false leaves the tiles floating on the wallpaper. */
    private final boolean bandVisible;
    /** single_row: the tiles after the dock share its row, so they take the same offsets to stay level with it. */
    private final boolean singleRow;
    /** dock_band_all: in a single row, the band runs behind every app instead of the dock apps only. */
    private final boolean bandAll;

    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll) {
        this.dockSize = dockSize;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        band.setColor(translucent ? 0x8C121014 : (Math.round(opacity * 2.55f) << 24) | 0x141416);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.5f * density);
        edge.setColor(lightGlass ? 0x5CFFFFFF : translucent ? 0x26FFFFFF : 0x1FFFFFFF);
        innerRim.setStyle(Paint.Style.STROKE);
        innerRim.setStrokeWidth(1.0f * density);
        innerRim.setColor(0x2EFFFFFF);
    }

    /** Concentric corners: the band's radius is the tiles' radius plus the band's padding around them. */
    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0) {
            outRect.top = (int) (6 * density);
            outRect.bottom = (int) (16 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        // Determine which row is currently focused so the Liquid Glass dock band stays at the active bottom row
        // when switching from the top dock row to a lower row.
        int targetRow = 0;
        if (!singleRow && dockSize > 0) {
            View focused = parent.getFocusedChild();
            if (focused != null) {
                int fPos = parent.getChildAdapterPosition(focused);
                if (fPos >= 0) targetRow = fPos / dockSize;
            } else {
                int maxRow = 0;
                for (int i = 0; i < parent.getChildCount(); i++) {
                    View ch = parent.getChildAt(i);
                    int p = parent.getChildAdapterPosition(ch);
                    if (p >= 0 && ch.getBottom() <= parent.getHeight() + 4 * density) {
                        maxRow = Math.max(maxRow, p / dockSize);
                    }
                }
                if (parent.canScrollVertically(-1)) targetRow = maxRow;
            }
        }
        int rowStart = targetRow * dockSize;
        int rowEnd = rowStart + dockSize;

        boolean any = false;
        int cardWidth = 0;
        int cardHeight = 0;
        float fullLeft = Float.MAX_VALUE;
        float fullRight = 0f;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float r = l + card.getWidth();
            if (pos < dockSize) {
                fullLeft = Math.min(fullLeft, l);
                fullRight = Math.max(fullRight, r);
            }
            if (!singleRow && (pos < rowStart || pos >= rowEnd)) continue;
            if (singleRow && !bandAll && pos >= dockSize) continue;
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            cardHeight = card.getHeight();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        // If a lower row has fewer tiles than the dock (e.g. 2 tiles), span the full dock width so the bottom
        // glass dock bar keeps its full width at the bottom of the screen.
        if (!singleRow && targetRow > 0 && fullRight > fullLeft) {
            rect.left = Math.min(rect.left, fullLeft);
            rect.right = Math.max(rect.right, fullRight);
        }
        float pad = 14 * density;
        float sidePad = 22 * density;
        float side = Math.max(0f, Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density));
        float radius = AppAdapter.cornerRadius(cardWidth, density);
        if (evenPadding) {
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            float expandX = cardWidth * (AppAdapter.FOCUS_SCALE - 1f) / 2f;
            float expandY = cardHeight * (AppAdapter.FOCUS_SCALE - 1f) / 2f;
            float maxSideRoom = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float rawEven = evenPaddingPx(inner, dockSize, cardWidth, Math.max(12 * density, maxSideRoom));
            // Equal spacing around the ZOOMED icon on all 4 sides (left, right, top, bottom):
            // Since a 16:9 tile expands more in X than in Y when scaled from center, we add expandX to X inset
            // and expandY to Y inset so that once zoomed, top/bottom/left/right margins to the dock band are identical.
            float zoomedMargin = Math.max(8f * density, Math.min(rawEven - expandX, maxSideRoom - expandX));
            float insetX = zoomedMargin + expandX;
            float insetY = zoomedMargin + expandY;
            rect.inset(-insetX, -insetY);
            radius = radiusPx(radius * AppAdapter.FOCUS_SCALE, zoomedMargin);
        } else {
            rect.inset(singleRow ? -sidePad : -side, -pad);
            radius = 26 * density;
        }
        if (singleRow) {
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom;
        if (lightGlass && (rect.top != shaderTop || rect.bottom != shaderBottom)) {
            // Apple Liquid Glass multi-stop gradient: bright top sheen, translucent frosted middle, subtle bottom rim reflection
            band.setShader(new LinearGradient(
                    0, rect.top, 0, rect.bottom,
                    new int[]{0x3AFFFFFF, 0x1AFFFFFF, 0x10FFFFFF, 0x26FFFFFF},
                    new float[]{0f, 0.32f, 0.72f, 1f},
                    Shader.TileMode.CLAMP));
            edge.setShader(new LinearGradient(
                    0, rect.top, 0, rect.bottom,
                    new int[]{0x80FFFFFF, 0x28FFFFFF, 0x48FFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP));
            shaderTop = rect.top;
            shaderBottom = rect.bottom;
        }
        c.drawRoundRect(rect, radius, radius, band);
        c.drawRoundRect(rect, radius, radius, edge);
        if (lightGlass) {
            innerRect.set(rect.left + 1.25f * density, rect.top + 1.25f * density,
                    rect.right - 1.25f * density, rect.bottom - 1.25f * density);
            c.drawRoundRect(innerRect, Math.max(0f, radius - 1.25f * density),
                    Math.max(0f, radius - 1.25f * density), innerRim);
        }
    }
}
