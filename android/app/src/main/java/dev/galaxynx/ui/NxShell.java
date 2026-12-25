package dev.galaxynx.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Zero-Overlap Docked Navigation Shell for GalaxyNX Ultra (Samsung Galaxy S24 Ultra).
 * <ul>
 *   <li>Portrait: Vertical {@link LinearLayout} with {@code contentHost (weight=1)} above a docked
 *       AMOLED bottom bar — mathematically impossible for navigation to overlap screen content.</li>
 *   <li>Landscape: Horizontal {@link LinearLayout} with a docked left icon rail (76dp) beside
 *       {@code contentHost (weight=1)}.</li>
 *   <li>Gamepad: L1/R1 switches tabs, X opens selected game settings, Y adds games, B navigates back.</li>
 * </ul>
 */
public final class NxShell extends FrameLayout {
    public static final int TAB_LIBRARY = 0;
    public static final int TAB_BUILDS  = 1;
    public static final int TAB_DRIVERS = 2;
    public static final int TAB_SYSTEM  = 3;

    private static final String[] TAB_NAMES = {"Игры", "Сборки", "Драйверы", "Система"};
    private static final NxIcons.Glyph[] TAB_ICONS = {
            NxIcons.Glyph.LIBRARY, NxIcons.Glyph.BUILDS, NxIcons.Glyph.DRIVERS, NxIcons.Glyph.SYSTEM
    };

    private final NxHostActions host;
    private final LinearLayout mainLayout;
    private final FrameLayout contentHost;
    private final LinearLayout navContainer;
    private final View navHairline;
    private final FrameLayout modalHost;
    private final FrameLayout setupHost;

    private final NxLibraryScreen libraryScreen;
    private final NxBuildsScreen buildsScreen;
    private final NxDriversScreen driversScreen;
    private final NxSystemScreen systemScreen;

    private int activeTab = TAB_LIBRARY;
    private boolean landscape;
    private int insetLeft, insetTop, insetRight, insetBottom;
    private NxGameHub activeHub;
    private NxSetupOverlay activeSetup;
    private boolean setupManual;
    private int currentAccent = NxTheme.ACCENT;

    private final LinearLayout[] navItems = new LinearLayout[4];
    private final FrameLayout[] navIconPills = new FrameLayout[4];
    private final ImageView[] navIcons = new ImageView[4];
    private final TextView[] navLabels = new TextView[4];
    private View navBadge;

    public NxShell(Context c, NxHostActions host) {
        super(c);
        this.host = host;
        setBackgroundColor(NxTheme.BG_VOID);
        setFitsSystemWindows(false);

        mainLayout = new LinearLayout(c);
        addView(mainLayout, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        contentHost = new FrameLayout(c);
        navHairline = new View(c);
        navHairline.setBackgroundColor(NxTheme.DIVIDER);
        navContainer = new LinearLayout(c);
        navContainer.setBackgroundColor(NxTheme.BG_NAV);

        modalHost = new FrameLayout(c);
        modalHost.setVisibility(GONE);
        addView(modalHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setupHost = new FrameLayout(c);
        setupHost.setVisibility(GONE);
        addView(setupHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        libraryScreen = new NxLibraryScreen(c, host, this::openGameHub, this::onAccentChanged, () -> selectTab(TAB_DRIVERS));
        buildsScreen = new NxBuildsScreen(c, host, this::updateBuildBadge);
        driversScreen = new NxDriversScreen(c, host);
        systemScreen = new NxSystemScreen(c, host);

        landscape = isLandscapeConfig(c.getResources().getConfiguration());
        rebuildShellStructure();
        mountTab(TAB_LIBRARY, false);
        syncSetupOverlay();

        setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            insetLeft = bars.left;
            insetTop = bars.top;
            insetRight = bars.right;
            insetBottom = bars.bottom;
            applyInsetsToChildren();
            return insets;
        });
    }

    private static boolean isLandscapeConfig(Configuration cfg) {
        return cfg.orientation == Configuration.ORIENTATION_LANDSCAPE || cfg.screenWidthDp >= 640;
    }

    public void onConfigUpdated(Configuration cfg) {
        boolean nowLand = isLandscapeConfig(cfg);
        if (nowLand != landscape) {
            landscape = nowLand;
            rebuildShellStructure();
        }
        libraryScreen.onLayoutModeChanged(landscape);
        applyInsetsToChildren();
        if (activeHub != null) activeHub.applyInsets(insetLeft, insetTop, insetRight, insetBottom);
        if (activeSetup != null) activeSetup.applyInsets(insetLeft, insetTop, insetRight, insetBottom);
    }

    public void openSetupWizard() {
        setupManual = true;
        mountSetup(true);
    }

    private void syncSetupOverlay() {
        boolean need = host.isSetupNeeded();
        if (need && activeSetup == null) {
            setupManual = false;
            mountSetup(false);
        } else if (activeSetup != null) {
            if (!setupManual && !need) {
                closeSetup();
            } else {
                activeSetup.refresh();
            }
        }
    }

    private void mountSetup(boolean manual) {
        activeSetup = new NxSetupOverlay(getContext(), host, manual, this::closeSetup);
        setupHost.removeAllViews();
        setupHost.addView(activeSetup, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setupHost.setVisibility(VISIBLE);
        activeSetup.applyInsets(insetLeft, insetTop, insetRight, insetBottom);
        NxGlass.fadeIn(activeSetup, 0);
    }

    private void closeSetup() {
        setupManual = false;
        activeSetup = null;
        setupHost.removeAllViews();
        setupHost.setVisibility(GONE);
        libraryScreen.refresh();
        if (activeTab == TAB_SYSTEM) systemScreen.refresh();
    }

    public void refreshAll() {
        syncSetupOverlay();
        libraryScreen.refresh();
        if (activeTab == TAB_BUILDS) buildsScreen.refresh();
        else if (activeTab == TAB_DRIVERS) driversScreen.refresh();
        else if (activeTab == TAB_SYSTEM) systemScreen.refresh();
        if (activeHub != null) activeHub.refresh();
        updateBuildBadge(buildsScreen.hasActiveJob());
    }

    public void onResumeHost() {
        refreshAll();
        buildsScreen.startPolling();
    }

    public void onPauseHost() {
        buildsScreen.stopPolling();
    }

    public void selectTab(int tab) {
        if (tab < 0 || tab > 3) return;
        closeGameHub();
        if (tab == activeTab) {
            refreshAll();
            return;
        }
        mountTab(tab, true);
    }

    public int currentTab() { return activeTab; }

    public boolean handleBack() {
        if (activeSetup != null) {
            if (setupManual) { closeSetup(); return true; }
            return true;
        }
        if (activeHub != null) {
            closeGameHub();
            return true;
        }
        if (activeTab != TAB_LIBRARY) {
            selectTab(TAB_LIBRARY);
            return true;
        }
        return false;
    }

    public boolean handleKey(KeyEvent e) {
        int code = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            if (activeSetup != null) return false;
            if (activeHub != null) {
                if (code == KeyEvent.KEYCODE_BUTTON_L1) { activeHub.stepTab(-1); return true; }
                if (code == KeyEvent.KEYCODE_BUTTON_R1) { activeHub.stepTab(1); return true; }
                if (code == KeyEvent.KEYCODE_BUTTON_B) { closeGameHub(); return true; }
                return false;
            }
            if (code == KeyEvent.KEYCODE_BUTTON_L1) { selectTab((activeTab + 3) % 4); return true; }
            if (code == KeyEvent.KEYCODE_BUTTON_R1) { selectTab((activeTab + 1) % 4); return true; }
            if (code == KeyEvent.KEYCODE_BUTTON_X && activeTab == TAB_LIBRARY) { libraryScreen.openSelectedHub(); return true; }
            if (code == KeyEvent.KEYCODE_BUTTON_Y && activeTab == TAB_LIBRARY) { host.onAddGame(); return true; }
            if (code == KeyEvent.KEYCODE_BUTTON_B && activeTab != TAB_LIBRARY) { selectTab(TAB_LIBRARY); return true; }
        }
        return false;
    }

    public void openGameHub(NxModels.GameItem item, int initialTab) {
        if (item == null) return;
        closeGameHub();
        activeHub = new NxGameHub(getContext(), host, item, initialTab, this::closeGameHub, this::refreshAll);
        modalHost.removeAllViews();
        modalHost.addView(activeHub, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        modalHost.setVisibility(VISIBLE);
        activeHub.applyInsets(insetLeft, insetTop, insetRight, insetBottom);
        NxGlass.fadeIn(activeHub, 0);
    }

    public void closeGameHub() {
        if (activeHub == null) return;
        modalHost.removeAllViews();
        modalHost.setVisibility(GONE);
        activeHub = null;
        libraryScreen.refresh();
    }

    private void onAccentChanged(int accent) {
        currentAccent = accent;
        styleNavSelection();
    }

    private void updateBuildBadge(boolean running) {
        if (navBadge != null) navBadge.setVisibility(running ? VISIBLE : GONE);
    }

    private void mountTab(int tab, boolean animate) {
        activeTab = tab;
        contentHost.removeAllViews();
        View screen = screenFor(tab);
        contentHost.addView(screen, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (animate) NxGlass.fadeIn(screen, 0);
        applyInsetsToChildren();
        styleNavSelection();
        if (tab == TAB_LIBRARY) libraryScreen.refresh();
        else if (tab == TAB_BUILDS) buildsScreen.refresh();
        else if (tab == TAB_DRIVERS) driversScreen.refresh();
        else if (tab == TAB_SYSTEM) systemScreen.refresh();
    }

    private View screenFor(int tab) {
        switch (tab) {
            case TAB_BUILDS:  return buildsScreen;
            case TAB_DRIVERS: return driversScreen;
            case TAB_SYSTEM:  return systemScreen;
            default:          return libraryScreen;
        }
    }

    /** Builds the docked non-overlapping shell (Portrait: Content above Bottom Bar; Landscape: Rail beside Content). */
    private void rebuildShellStructure() {
        Context c = getContext();
        mainLayout.removeAllViews();
        navContainer.removeAllViews();

        int hairPx = Math.max(1, NxTheme.dp(c, 1));
        if (landscape) {
            mainLayout.setOrientation(LinearLayout.HORIZONTAL);
            navContainer.setOrientation(LinearLayout.VERTICAL);
            navContainer.setGravity(Gravity.CENTER);
            mainLayout.addView(navContainer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
            mainLayout.addView(navHairline, new LinearLayout.LayoutParams(hairPx, ViewGroup.LayoutParams.MATCH_PARENT));
            mainLayout.addView(contentHost, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            mainLayout.setOrientation(LinearLayout.VERTICAL);
            navContainer.setOrientation(LinearLayout.HORIZONTAL);
            navContainer.setGravity(Gravity.CENTER_VERTICAL);
            mainLayout.addView(contentHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            mainLayout.addView(navHairline, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hairPx));
            mainLayout.addView(navContainer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            int padH = NxTheme.dp(c, 4);
            int padV = NxTheme.dp(c, landscape ? 10 : 8);
            item.setPadding(padH, padV, padH, padV);
            item.setBackground(NxGlass.pillButton(c, 0, 0, 14));

            // Material 3 Active Pill sits cleanly behind the ICON ONLY (56x30dp capsule, zero border!)
            FrameLayout pillBox = new FrameLayout(c);
            ImageView iv = NxIcons.view(c, TAB_ICONS[i], NxTheme.TEXT_SECONDARY, 20);
            pillBox.addView(iv, new LayoutParams(NxTheme.dp(c, 20), NxTheme.dp(c, 20), Gravity.CENTER));
            if (i == TAB_BUILDS) {
                View dot = new View(c);
                dot.setBackground(NxGlass.round(c, NxTheme.STATUS_OK, 0, 999));
                dot.setVisibility(buildsScreen.hasActiveJob() ? VISIBLE : GONE);
                int dsz = NxTheme.dp(c, 7);
                LayoutParams dlp = new LayoutParams(dsz, dsz, Gravity.TOP | Gravity.END);
                dlp.topMargin = NxTheme.dp(c, 4);
                dlp.rightMargin = NxTheme.dp(c, 12);
                pillBox.addView(dot, dlp);
                navBadge = dot;
            }
            item.addView(pillBox, new LinearLayout.LayoutParams(NxTheme.dp(c, 56), NxTheme.dp(c, 30)));

            TextView tv = NxTheme.label(c, TAB_NAMES[i], landscape ? 10.5f : 11.5f, NxTheme.TEXT_SECONDARY, 500);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = NxTheme.dp(c, 4);
            item.addView(tv, tlp);

            NxGlass.listRowInteractive(item);
            item.setOnClickListener(v -> selectTab(idx));

            navItems[i] = item;
            navIconPills[i] = pillBox;
            navIcons[i] = iv;
            navLabels[i] = tv;

            LinearLayout.LayoutParams ilp = landscape
                    ? new LinearLayout.LayoutParams(NxTheme.dp(c, 76), ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (landscape && i > 0) ilp.topMargin = NxTheme.dp(c, 6);
            navContainer.addView(item, ilp);
        }

        styleNavSelection();
        applyInsetsToChildren();
    }

    private void styleNavSelection() {
        Context c = getContext();
        for (int i = 0; i < 4; i++) {
            if (navIconPills[i] == null) continue;
            boolean sel = i == activeTab;
            int col = sel ? NxTheme.ACCENT : NxTheme.TEXT_SECONDARY;
            navIconPills[i].setBackground(sel
                    ? NxGlass.round(c, NxTheme.withAlpha(NxTheme.ACCENT, 34), 0, 999)
                    : null);
            navIcons[i].setImageDrawable(NxIcons.drawable(c, TAB_ICONS[i], col));
            navLabels[i].setTextColor(sel ? NxTheme.TEXT_PRIMARY : NxTheme.TEXT_SECONDARY);
            navLabels[i].setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, sel ? 600 : 500, false));
        }
    }

    private void applyInsetsToChildren() {
        Context c = getContext();
        if (landscape) {
            navContainer.setPadding(insetLeft + NxTheme.dp(c, 6), insetTop + NxTheme.dp(c, 8),
                    NxTheme.dp(c, 6), insetBottom + NxTheme.dp(c, 8));
            libraryScreen.applyInsets(0, insetTop, insetRight, insetBottom, true);
            buildsScreen.applyInsets(0, insetTop, insetRight, insetBottom);
            driversScreen.applyInsets(0, insetTop, insetRight, insetBottom);
            systemScreen.applyInsets(0, insetTop, insetRight, insetBottom);
        } else {
            navContainer.setPadding(insetLeft + NxTheme.dp(c, 6), NxTheme.dp(c, 6),
                    insetRight + NxTheme.dp(c, 6), insetBottom + NxTheme.dp(c, 6));
            libraryScreen.applyInsets(insetLeft, insetTop, insetRight, 0, false);
            buildsScreen.applyInsets(insetLeft, insetTop, insetRight, 0);
            driversScreen.applyInsets(insetLeft, insetTop, insetRight, 0);
            systemScreen.applyInsets(insetLeft, insetTop, insetRight, 0);
        }
        if (activeSetup != null) activeSetup.applyInsets(insetLeft, insetTop, insetRight, insetBottom);
    }
}
