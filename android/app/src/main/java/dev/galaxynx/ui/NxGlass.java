package dev.galaxynx.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;

/**
 * Hardware-accelerated frosted glass surfaces, Android 14+ RenderEffect backdrop blur,
 * specular highlights, gamepad focus rings, and spring touch animations.
 */
public final class NxGlass {
    private NxGlass() {}

    public static final PathInterpolator EASE_OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f);
    public static final OvershootInterpolator SPRING = new OvershootInterpolator(1.2f);

    /** Applies hardware GPU blur to a backdrop ImageView (Android 14+ / S24 Ultra). */
    public static void blur(View target, float radiusDp) {
        if (target == null) return;
        if (Build.VERSION.SDK_INT >= 31) {
            float px = NxTheme.dpf(target.getContext(), radiusDp);
            target.setRenderEffect(px > 0.5f ? RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP) : null);
        }
    }

    /** Frosted obsidian glass drawable with luminous top-edge specular rim and subtle gradient sheen. */
    public static Drawable card(Context c, int fill, int stroke, float radiusDp) {
        return new SpecularGlass(fill, stroke, NxTheme.dpf(c, radiusDp), NxTheme.dpf(c, 1f));
    }

    public static Drawable card(Context c, float radiusDp) {
        return card(c, NxTheme.GLASS_CARD, NxTheme.GLASS_STROKE, radiusDp);
    }

    /** Glowing primary Console Hero button background (dynamic game accent gradient + ripple). */
    public static Drawable heroButton(Context c, int accent, float radiusDp) {
        int c2 = NxTheme.companionOf(accent);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {accent, c2});
        gd.setCornerRadius(NxTheme.dpf(c, radiusDp));
        gd.setStroke(NxTheme.dp(c, 1), NxTheme.withAlpha(0xFFFFFFFF, 95));
        return new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), gd, null);
    }

    /** Interactive glass pill / button with ripple feedback. */
    public static Drawable pillButton(Context c, int fill, int stroke, float radiusDp) {
        Drawable base = new SpecularGlass(fill, stroke, NxTheme.dpf(c, radiusDp), NxTheme.dpf(c, 1f));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), base, null);
    }

    /** Solid rounded rect helper. */
    public static GradientDrawable round(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(NxTheme.dpf(c, radiusDp));
        if (stroke != 0) gd.setStroke(NxTheme.dp(c, 1.2f), stroke);
        return gd;
    }

    /** Adds crisp PS5/SteamOS spring press scale + optional gamepad focus glow. */
    public static void interactive(View v, int focusAccent) {
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).setInterpolator(EASE_OUT).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(SPRING).start();
            }
            return false;
        });
        v.setOnFocusChangeListener((view, hasFocus) -> {
            if (hasFocus) {
                view.animate().scaleX(1.035f).scaleY(1.035f).setDuration(160).setInterpolator(EASE_OUT).start();
                view.setElevation(NxTheme.dpf(view.getContext(), 10));
            } else {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).setInterpolator(EASE_OUT).start();
                view.setElevation(0f);
            }
        });
    }

    public static void fadeIn(View v, long delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(NxTheme.dpf(v.getContext(), 10));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delayMs).setDuration(240).setInterpolator(EASE_OUT).start();
    }

    private static final class SpecularGlass extends Drawable {
        private final int fill, stroke;
        private final float radius, strokeW;
        private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int alpha = 255;

        SpecularGlass(int fill, int stroke, float radius, float strokeW) {
            this.fill = fill;
            this.stroke = stroke;
            this.radius = radius;
            this.strokeW = strokeW;
            pStroke.setStyle(Paint.Style.STROKE);
            pStroke.setStrokeWidth(strokeW);
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float r = Math.min(radius, Math.min(b.width(), b.height()) * 0.5f);
            RectF rf = new RectF(b.left, b.top, b.right, b.bottom);
            pFill.setColor(fill);
            pFill.setAlpha(Math.round(((fill >>> 24) & 0xFF) * (alpha / 255f)));
            canvas.drawRoundRect(rf, r, r, pFill);

            pSheen.setShader(new LinearGradient(b.left, b.top, b.left, b.top + b.height() * 0.55f,
                    NxTheme.withAlpha(0xFFFFFFFF, Math.round(20 * (alpha / 255f))), 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rf, r, r, pSheen);

            if (stroke != 0) {
                float half = strokeW * 0.5f;
                RectF sr = new RectF(b.left + half, b.top + half, b.right - half, b.bottom - half);
                pStroke.setShader(new LinearGradient(b.left, b.top, b.left, b.bottom,
                        NxTheme.withAlpha(0xFFFFFFFF, Math.round(62 * (alpha / 255f))),
                        NxTheme.withAlpha(stroke, Math.round(((stroke >>> 24) & 0xFF) * (alpha / 255f))),
                        Shader.TileMode.CLAMP));
                canvas.drawRoundRect(sr, Math.max(0f, r - half), Math.max(0f, r - half), pStroke);
            }
        }

        @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter cf) { pFill.setColorFilter(cf); pStroke.setColorFilter(cf); invalidateSelf(); }
        @SuppressWarnings("deprecation")
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
