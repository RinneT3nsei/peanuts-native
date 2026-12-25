package dev.nxnative.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import dev.galaxynx.ui.NxTheme;

/**
 * GalaxyNX Ultra Obsidian AMOLED Ambient Backdrop (replaces legacy drifting banana background across
 * sub-activities such as Controllers, Touch Controls, Readiness, and Game Launch covers).
 * Zero bananas, zero peanuts, zero 60Hz idle redraws.
 */
public final class BananaBackgroundView extends View implements dev.peanuts.ui.Ambient.Sleeper {
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lastW, lastH;

    public BananaBackgroundView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setRunning(boolean on) { /* static obsidian OLED surface — zero frame loop cost */ }
    public void stopWhenIdle() { /* no-op */ }
    @Override public void wake() { /* no-op */ }
    public void setOnPop(Runnable r) { /* no-op */ }
    public boolean popAt(float x, float y) { return false; }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(NxTheme.BG_VOID);
        if (w != lastW || h != lastH) {
            lastW = w;
            lastH = h;
            glow.setShader(new RadialGradient(
                    w * 0.25f, h * 0.18f, Math.max(w, h) * 0.85f,
                    new int[] {0x2E38BDF8, 0x14818CF8, 0x0005060A},
                    new float[] {0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, w, h, glow);
    }
}
