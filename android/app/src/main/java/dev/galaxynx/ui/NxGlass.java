package dev.galaxynx.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

/**
 * Clean Material Design 3 × Samsung One UI 7 surface drawables, native ripple feedback,
 * and subtle tactile motion — ZERO glossy Vista gradients or harsh border clutter.
 */
public final class NxGlass {
    private NxGlass() {}

    public static final PathInterpolator EASE_OUT = new PathInterpolator(0.2f, 0f, 0f, 1f);

    /** Hardware blur helper (Android 12+). */
    public static void blur(View target, float radiusDp) {
        if (target == null) return;
        if (Build.VERSION.SDK_INT >= 31) {
            float px = NxTheme.dpf(target.getContext(), radiusDp);
            target.setRenderEffect(px > 0.5f ? RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP) : null);
        }
    }

    /** Clean matte tonal card (One UI 7 Focus Block / Material 3 surfaceContainer). */
    public static Drawable card(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(NxTheme.dpf(c, radiusDp));
        if (stroke != 0) {
            gd.setStroke(Math.max(1, NxTheme.dp(c, 0.75f)), stroke);
        }
        return gd;
    }

    /** Default matte focus block card (no harsh stroke). */
    public static Drawable card(Context c, float radiusDp) {
        return card(c, NxTheme.BG_ELEVATED, 0, radiusDp);
    }

    /** Crisp flat Material 3 / One UI filled primary button with smooth ripple. */
    public static Drawable heroButton(Context c, int accent, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(accent);
        gd.setCornerRadius(NxTheme.dpf(c, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(0x33000000), gd, null);
    }

    /** Clean interactive tonal button or transparent list-item ripple (zero fake gloss!). */
    public static Drawable pillButton(Context c, int fill, int stroke, float radiusDp) {
        if (fill == 0 && stroke == 0) {
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(0xFFFFFFFF);
            mask.setCornerRadius(NxTheme.dpf(c, radiusDp));
            return new RippleDrawable(ColorStateList.valueOf(0x18FFFFFF), null, mask);
        }
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(NxTheme.dpf(c, radiusDp));
        if (stroke != 0) {
            gd.setStroke(Math.max(1, NxTheme.dp(c, 0.8f)), stroke);
        }
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), gd, null);
    }

    /** Solid rounded rectangle helper. */
    public static GradientDrawable round(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(NxTheme.dpf(c, radiusDp));
        if (stroke != 0) gd.setStroke(Math.max(1, NxTheme.dp(c, 1f)), stroke);
        return gd;
    }

    /** Subtle native press feedback (gentle 0.985 scale on buttons, zero bouncy gimmicks) + gamepad focus. */
    public static void interactive(View v, int focusAccent) {
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                view.animate().alpha(0.84f).setDuration(75).setInterpolator(EASE_OUT).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().alpha(1f).setDuration(140).setInterpolator(EASE_OUT).start();
            }
            return false;
        });
        v.setOnFocusChangeListener((view, hasFocus) -> {
            if (hasFocus) {
                view.animate().scaleX(1.02f).scaleY(1.02f).setDuration(130).setInterpolator(EASE_OUT).start();
            } else {
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).setInterpolator(EASE_OUT).start();
            }
        });
    }

    /** Subtle list-item interactive flag (uses pure Material RippleDrawable without shrinking whole row). */
    public static void listRowInteractive(View v) {
        v.setClickable(true);
        v.setFocusable(true);
    }

    public static void fadeIn(View v, long delayMs) {
        v.setAlpha(0f);
        v.animate().alpha(1f).setStartDelay(delayMs).setDuration(180).setInterpolator(EASE_OUT).start();
    }
}
