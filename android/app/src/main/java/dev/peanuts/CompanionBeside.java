package dev.peanuts;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Single-screen Galaxy S24 Ultra build: Companion-beside-game layout is stripped.
 */
public final class CompanionBeside {
    private CompanionBeside() {}

    public static void attach(Activity a, FrameLayout r, View gameSurface, View touchLayer) {}
    public static void gamepad(Activity a, boolean connected) {}
    public static boolean on() { return false; }
    public static String notArrangeable(Activity a) { return "Disabled in single-screen build."; }

    static void update() {}
    static void stop() {}
    static int[] layout(int w, int h) { return new int[] {0, 0, w, h, 0, 0, 0, 0}; }
    static String titleId() { return ""; }
    static int width() { return 0; }
    static int height() { return 0; }
    static void relayout() {}
}
