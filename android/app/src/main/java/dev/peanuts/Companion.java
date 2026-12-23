package dev.peanuts;

import android.app.Activity;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.util.List;

/**
 * Single-screen Galaxy S24 Ultra build: dual-screen Companion subsystem is stripped.
 * Inert no-op facade kept so untouched launcher UI classes compile without reflection or background threads.
 */
public final class Companion {
    private Companion() {}

    static final String TAG = "peanuts";
    public static final String STATE = "dev.peanuts.COMPANION_STATE";

    private static volatile long startedAt;

    public static void preparing(boolean on) {}
    public static void away() {}
    public static void back(Activity game) {}
    public static void gameOnTop(Activity game) {}
    public static long startedAt() { return startedAt; }
    public static Boolean toggleScreen(Activity game) { return null; }
    public static Boolean screenShown(Activity game) { return null; }
    public static void start(Activity game, String gameName) { startedAt = System.currentTimeMillis(); }
    public static void stop() { startedAt = 0; }
    public static Display second(Activity game, DisplayManager dm) { return null; }
    public static boolean inMenu(Activity game) { return false; }
    public static String notHere(Activity game) { return "Dual-screen companions are disabled in this build."; }
    public static void openHere(Activity game) {}
    public static boolean hasSecondDisplay(Context c) { return false; }
    public static void env(Context c, String titleId, List<String> env) {}

    // Package-private stubs for legacy companion UI classes
    static String runningTitleId() { return null; }
    static boolean screenWanted() { return false; }
    static boolean screenPage() { return false; }
    static void refocusGame() {}
    static void screenGone() {}
    static boolean gameKey(KeyEvent e) { return false; }
    static boolean gameMotion(MotionEvent e) { return false; }
    static void screenTouched() {}
    static void gameBack() {}
    static Display secondDisplay(Activity game, DisplayManager dm) { return null; }
    static boolean besideFree(Activity game) { return false; }
}
