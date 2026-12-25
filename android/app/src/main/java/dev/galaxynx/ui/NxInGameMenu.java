package dev.galaxynx.ui;

import android.app.ActivityManager;
import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Helper for the GalaxyNX Ultra Centered Frosted Obsidian In-Game Command Deck:
 * live S24 Ultra telemetry pill bar (SoC temp, RAM usage, GPU driver) and glyph mapping.
 */
public final class NxInGameMenu {
    private NxInGameMenu() {}

    public static NxIcons.Glyph glyphFor(String iconName) {
        if (iconName == null) return NxIcons.Glyph.SLIDERS;
        switch (iconName) {
            case "play":       return NxIcons.Glyph.PLAY;
            case "pause":      return NxIcons.Glyph.PAUSE;
            case "panel":      return NxIcons.Glyph.SLIDERS;
            case "save-up":    return NxIcons.Glyph.SAVES;
            case "controller": return NxIcons.Glyph.GAMEPAD;
            case "log":        return NxIcons.Glyph.LOG;
            case "stop":       return NxIcons.Glyph.STOP;
            case "display":    return NxIcons.Glyph.GRID;
            default:           return NxIcons.Glyph.BOLT;
        }
    }

    /** Populates a live horizontal telemetry strip (SoC temp, RAM, active GPU driver) inside the pause deck. */
    public static void populateTelemetry(Context c, LinearLayout strip, int tempC, String driverName) {
        strip.removeAllViews();
        if (tempC > 0) {
            int col = tempC >= 80 ? NxTheme.STATUS_DANGER : tempC >= 68 ? NxTheme.STATUS_WARN : NxTheme.STATUS_OK;
            addChip(c, strip, "SoC " + tempC + "°C", col);
        }
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            if (mi.totalMem > 0) {
                float gib = 1024f * 1024f * 1024f;
                float used = (mi.totalMem - mi.availMem) / gib;
                float tot = mi.totalMem / gib;
                addChip(c, strip, String.format(Locale.ROOT, "ОЗУ %.1f/%.0f ГБ", used, tot),
                        mi.lowMemory ? NxTheme.STATUS_DANGER : NxTheme.ACCENT);
            }
        }
        if (driverName != null && !driverName.isEmpty()) {
            addChip(c, strip, driverName, NxTheme.TEXT_SECONDARY);
        }
    }

    private static void addChip(Context c, LinearLayout row, String text, int color) {
        TextView tv = NxComponents.statusPill(c, text, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (row.getChildCount() > 0) lp.leftMargin = NxTheme.dp(c, 6);
        row.addView(tv, lp);
    }
}
