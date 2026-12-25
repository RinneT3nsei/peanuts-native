package dev.galaxynx.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.TextView;

/**
 * Samsung One UI 7 Dark × Material Design 3 tonal surface tokens for GalaxyNX Ultra (S24 Ultra AMOLED).
 * Pure matte tonal hierarchy — zero fake glossy gradients, zero harsh border clutter.
 */
public final class NxTheme {
    private NxTheme() {}

    // Matte AMOLED Tonal Hierarchy (Samsung One UI 7 / Material 3 surface roles)
    public static final int BG_VOID        = 0xFF000000;   // Pure AMOLED canvas
    public static final int BG_NAV         = 0xFF0E1015;   // Docked Navigation Bar (surfaceContainerLow)
    public static final int BG_ELEVATED    = 0xFF17191F;   // One UI Focus Block / Card (surfaceContainer)
    public static final int BG_SURFACE     = 0xFF222630;   // Elevated pills, inputs, chips (surfaceContainerHigh)
    public static final int BG_PRESSED     = 0xFF2B303D;   // Pressed / tonal button fill
    public static final int GLASS_PANEL    = 0xFF12151C;   // Dialog / Pause deck surface
    public static final int GLASS_CARD     = 0xFF17191F;   // Card fill alias
    public static final int GLASS_PILL     = 0xFF222630;   // Secondary button / pill fill
    public static final int GLASS_SCRIM    = 0xB8000000;   // Modal scrim
    public static final int GLASS_STROKE   = 0x12FFFFFF;   // Whisper-thin optional hairline (7% white)
    public static final int DIVIDER        = 0x14FFFFFF;   // Inset list divider (8% white)
    public static final int GLASS_SPECULAR = 0x1FFFFFFF;

    // Typography ink (WCAG AA+ / AAA verified against BG_VOID and BG_ELEVATED)
    public static final int TEXT_PRIMARY   = 0xFFF5F7FA;   // High-emphasis off-white
    public static final int TEXT_SECONDARY = 0xFF9EA7B8;   // Medium-emphasis cool grey
    public static final int TEXT_MUTED     = 0xFF737C8E;   // Section headers & subtle metadata
    public static final int TEXT_ON_ACCENT = 0xFF05080F;   // Crisp dark ink on luminous accent

    // Accents & semantic status (Samsung One UI 7 Dark calibrated)
    public static final int ACCENT         = 0xFF54A8FF;   // One UI 7 Dark Blue
    public static final int ACCENT_ALT     = 0xFF7C9CFF;   // Soft Indigo companion
    public static final int STATUS_OK      = 0xFF34D399;   // Emerald
    public static final int STATUS_WARN    = 0xFFFBBF24;   // Amber
    public static final int STATUS_DANGER  = 0xFFF87171;   // Coral Red

    // One UI 7 continuous curve radii (dp)
    public static final int R_CARD = 24;
    public static final int R_PILL = 999;
    public static final int R_TILE = 18;
    public static final int R_CHIP = 12;

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static float dpf(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    public static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha))) << 24);
    }

    public static int blend(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        return Color.argb(
                Math.round(aa + (ba - aa) * k),
                Math.round(ar + (br - ar) * k),
                Math.round(ag + (bg - ag) * k),
                Math.round(ab + (bb - ab) * k));
    }

    /** Extracts a vibrant, high-contrast accent color from a game's cover art. */
    public static int accentFromCover(Bitmap bmp) {
        if (bmp == null || bmp.isRecycled() || bmp.getWidth() < 4 || bmp.getHeight() < 4) return ACCENT;
        Bitmap small = Bitmap.createScaledBitmap(bmp, 20, 20, true);
        int best = ACCENT;
        float bestScore = -1f;
        float[] hsv = new float[3];
        int w = small.getWidth(), h = small.getHeight();
        for (int y = 2; y < h - 2; y++) {
            for (int x = 2; x < w - 2; x++) {
                int px = small.getPixel(x, y);
                if (Color.alpha(px) < 180) continue;
                Color.colorToHSV(px, hsv);
                if (hsv[1] < 0.28f || hsv[2] < 0.30f) continue;
                float score = hsv[1] * 0.65f + (1f - Math.abs(hsv[2] - 0.72f)) * 0.35f;
                if (score > bestScore) { bestScore = score; best = px; }
            }
        }
        if (small != bmp) small.recycle();
        if (bestScore < 0f) return ACCENT;
        Color.colorToHSV(best, hsv);
        hsv[1] = Math.max(0.50f, Math.min(0.80f, hsv[1]));
        hsv[2] = Math.max(0.76f, Math.min(0.95f, hsv[2]));
        return Color.HSVToColor(0xFF, hsv);
    }

    public static int companionOf(int accent) {
        float[] hsv = new float[3];
        Color.colorToHSV(accent, hsv);
        hsv[0] = (hsv[0] + 22f) % 360f;
        hsv[1] = Math.max(0.45f, hsv[1] * 0.92f);
        hsv[2] = Math.max(0.70f, hsv[2] * 0.92f);
        return Color.HSVToColor(0xFF, hsv);
    }

    public static TextView label(Context c, CharSequence text, float sp, int color, int weight) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create(Typeface.SANS_SERIF, weight, false));
        tv.setIncludeFontPadding(false);
        return tv;
    }

    public static TextView mono(Context c, CharSequence text, float sp, int color, int weight) {
        TextView tv = label(c, text, sp, color, weight);
        tv.setFontFeatureSettings("tnum");
        return tv;
    }
}
