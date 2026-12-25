package dev.galaxynx.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/**
 * Crisp geometric vector icons (PS5 / SF-Symbols aesthetic) rendered directly via Canvas.
 * Zero external icon packs, zero banana/peanut icons.
 */
public final class NxIcons {
    private NxIcons() {}

    public enum Glyph {
        PLAY, LIBRARY, BUILDS, DRIVERS, SYSTEM, SETTINGS, ADD, SEARCH,
        SAVES, MODS, BOLT, PAUSE, STOP, LOG, GAMEPAD, CHIP, CHECK,
        BACK, GRID, CAROUSEL, TRASH, REFRESH, SHIELD, SLIDERS, TOUCH, CLOSE
    }

    public static Drawable of(Context c, Glyph g, int color, int sizeDp) {
        return new GlyphDrawable(g, color, NxTheme.dp(c, sizeDp));
    }

    public static Drawable drawable(Context c, Glyph g, int color) {
        return of(c, g, color, 22);
    }

    public static ImageView view(Context c, Glyph g, int color, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(of(c, g, color, sizeDp));
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        return iv;
    }

    private static final class GlyphDrawable extends Drawable {
        private final Glyph g;
        private final int sizePx;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        GlyphDrawable(Glyph g, int color, int sizePx) {
            this.g = g;
            this.sizePx = sizePx;
            stroke.setColor(color);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            fill.setColor(color);
            fill.setStyle(Paint.Style.FILL);
        }

        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float s = Math.min(b.width(), b.height());
            if (s <= 0) return;
            float ox = b.left + (b.width() - s) * 0.5f;
            float oy = b.top + (b.height() - s) * 0.5f;
            c.save();
            c.translate(ox, oy);
            float u = s / 24f;
            stroke.setStrokeWidth(1.9f * u);
            Path p = new Path();
            switch (g) {
                case PLAY:
                    p.moveTo(7.5f * u, 5f * u);
                    p.lineTo(19.5f * u, 12f * u);
                    p.lineTo(7.5f * u, 19f * u);
                    p.close();
                    c.drawPath(p, fill);
                    break;
                case PAUSE:
                    c.drawRoundRect(new RectF(6.5f * u, 5f * u, 10.2f * u, 19f * u), 1.4f * u, 1.4f * u, fill);
                    c.drawRoundRect(new RectF(13.8f * u, 5f * u, 17.5f * u, 19f * u), 1.4f * u, 1.4f * u, fill);
                    break;
                case STOP:
                    c.drawRoundRect(new RectF(6f * u, 6f * u, 18f * u, 18f * u), 2.5f * u, 2.5f * u, fill);
                    break;
                case LIBRARY:
                case GRID:
                    c.drawRoundRect(new RectF(4f * u, 4f * u, 10.5f * u, 10.5f * u), 2f * u, 2f * u, stroke);
                    c.drawRoundRect(new RectF(13.5f * u, 4f * u, 20f * u, 10.5f * u), 2f * u, 2f * u, stroke);
                    c.drawRoundRect(new RectF(4f * u, 13.5f * u, 10.5f * u, 20f * u), 2f * u, 2f * u, stroke);
                    c.drawRoundRect(new RectF(13.5f * u, 13.5f * u, 20f * u, 20f * u), 2f * u, 2f * u, stroke);
                    break;
                case CAROUSEL:
                    c.drawRoundRect(new RectF(7f * u, 5f * u, 17f * u, 19f * u), 2.2f * u, 2.2f * u, stroke);
                    c.drawLine(3.5f * u, 7.5f * u, 3.5f * u, 16.5f * u, stroke);
                    c.drawLine(20.5f * u, 7.5f * u, 20.5f * u, 16.5f * u, stroke);
                    break;
                case BUILDS:
                case BOLT:
                    p.moveTo(13.5f * u, 3f * u);
                    p.lineTo(6.5f * u, 13f * u);
                    p.lineTo(12f * u, 13f * u);
                    p.lineTo(10.5f * u, 21f * u);
                    p.lineTo(17.5f * u, 11f * u);
                    p.lineTo(12f * u, 11f * u);
                    p.close();
                    c.drawPath(p, stroke);
                    break;
                case DRIVERS:
                case CHIP:
                    c.drawRoundRect(new RectF(6.5f * u, 6.5f * u, 17.5f * u, 17.5f * u), 2f * u, 2f * u, stroke);
                    c.drawRect(new RectF(10f * u, 10f * u, 14f * u, 14f * u), fill);
                    for (float t : new float[] {9.5f, 14.5f}) {
                        c.drawLine(t * u, 3.5f * u, t * u, 6.5f * u, stroke);
                        c.drawLine(t * u, 17.5f * u, t * u, 20.5f * u, stroke);
                        c.drawLine(3.5f * u, t * u, 6.5f * u, t * u, stroke);
                        c.drawLine(17.5f * u, t * u, 20.5f * u, t * u, stroke);
                    }
                    break;
                case SYSTEM:
                case SETTINGS:
                    c.drawCircle(12f * u, 12f * u, 3.2f * u, stroke);
                    c.drawCircle(12f * u, 12f * u, 7.6f * u, stroke);
                    break;
                case SLIDERS:
                    c.drawLine(4f * u, 7f * u, 20f * u, 7f * u, stroke);
                    c.drawLine(4f * u, 12f * u, 20f * u, 12f * u, stroke);
                    c.drawLine(4f * u, 17f * u, 20f * u, 17f * u, stroke);
                    c.drawCircle(9f * u, 7f * u, 2.2f * u, fill);
                    c.drawCircle(15.5f * u, 12f * u, 2.2f * u, fill);
                    c.drawCircle(10.5f * u, 17f * u, 2.2f * u, fill);
                    break;
                case ADD:
                    c.drawLine(12f * u, 5f * u, 12f * u, 19f * u, stroke);
                    c.drawLine(5f * u, 12f * u, 19f * u, 12f * u, stroke);
                    break;
                case CLOSE:
                    c.drawLine(6.5f * u, 6.5f * u, 17.5f * u, 17.5f * u, stroke);
                    c.drawLine(17.5f * u, 6.5f * u, 6.5f * u, 17.5f * u, stroke);
                    break;
                case SEARCH:
                    c.drawCircle(10.5f * u, 10.5f * u, 5.8f * u, stroke);
                    c.drawLine(15f * u, 15f * u, 19.5f * u, 19.5f * u, stroke);
                    break;
                case SAVES:
                    c.drawRoundRect(new RectF(5f * u, 4.5f * u, 19f * u, 19.5f * u), 2f * u, 2f * u, stroke);
                    c.drawRect(new RectF(8.5f * u, 4.5f * u, 15.5f * u, 9.5f * u), stroke);
                    c.drawLine(8.5f * u, 15f * u, 15.5f * u, 15f * u, stroke);
                    break;
                case MODS:
                    c.drawRoundRect(new RectF(4.5f * u, 6.5f * u, 19.5f * u, 18.5f * u), 2.5f * u, 2.5f * u, stroke);
                    c.drawLine(9f * u, 6.5f * u, 12f * u, 3.5f * u, stroke);
                    c.drawLine(15f * u, 6.5f * u, 12f * u, 3.5f * u, stroke);
                    c.drawCircle(12f * u, 12.5f * u, 2f * u, fill);
                    break;
                case LOG:
                    c.drawRoundRect(new RectF(5.5f * u, 4f * u, 18.5f * u, 20f * u), 2f * u, 2f * u, stroke);
                    c.drawLine(8.5f * u, 9f * u, 15.5f * u, 9f * u, stroke);
                    c.drawLine(8.5f * u, 13f * u, 15.5f * u, 13f * u, stroke);
                    c.drawLine(8.5f * u, 16.5f * u, 12.5f * u, 16.5f * u, stroke);
                    break;
                case GAMEPAD:
                case TOUCH:
                    c.drawRoundRect(new RectF(3.5f * u, 7.5f * u, 20.5f * u, 16.8f * u), 4.6f * u, 4.6f * u, stroke);
                    c.drawLine(7.5f * u, 10.5f * u, 7.5f * u, 13.8f * u, stroke);
                    c.drawLine(5.8f * u, 12.1f * u, 9.2f * u, 12.1f * u, stroke);
                    c.drawCircle(15.5f * u, 11f * u, 1.1f * u, fill);
                    c.drawCircle(17.5f * u, 13.2f * u, 1.1f * u, fill);
                    break;
                case CHECK:
                    p.moveTo(5.5f * u, 12.5f * u);
                    p.lineTo(10f * u, 17f * u);
                    p.lineTo(18.8f * u, 7.5f * u);
                    c.drawPath(p, stroke);
                    break;
                case BACK:
                    p.moveTo(15f * u, 5.5f * u);
                    p.lineTo(8.5f * u, 12f * u);
                    p.lineTo(15f * u, 18.5f * u);
                    c.drawPath(p, stroke);
                    break;
                case TRASH:
                    c.drawLine(5f * u, 7f * u, 19f * u, 7f * u, stroke);
                    c.drawLine(9.5f * u, 4.5f * u, 14.5f * u, 4.5f * u, stroke);
                    c.drawRoundRect(new RectF(7f * u, 7f * u, 17f * u, 19.5f * u), 1.5f * u, 1.5f * u, stroke);
                    break;
                case REFRESH:
                    c.drawArc(new RectF(5f * u, 5f * u, 19f * u, 19f * u), -40f, 290f, false, stroke);
                    p.moveTo(16.5f * u, 4.5f * u);
                    p.lineTo(19f * u, 8f * u);
                    p.lineTo(15f * u, 9f * u);
                    c.drawPath(p, stroke);
                    break;
                case SHIELD:
                    p.moveTo(12f * u, 3.8f * u);
                    p.lineTo(19f * u, 6.8f * u);
                    p.lineTo(19f * u, 12.5f * u);
                    p.quadTo(19f * u, 17.5f * u, 12f * u, 20.5f * u);
                    p.quadTo(5f * u, 17.5f * u, 5f * u, 12.5f * u);
                    p.lineTo(5f * u, 6.8f * u);
                    p.close();
                    c.drawPath(p, stroke);
                    break;
            }
            c.restore();
        }

        @Override public void setAlpha(int a) { stroke.setAlpha(a); fill.setAlpha(a); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter cf) { stroke.setColorFilter(cf); fill.setColorFilter(cf); invalidateSelf(); }
        @SuppressWarnings("deprecation")
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
