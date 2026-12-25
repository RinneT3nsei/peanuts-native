package dev.galaxynx.ui;

import android.content.Context;
import android.content.res.Configuration;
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
 * Adaptive Console Hero Navigation Shell for GalaxyNX Ultra.
 * <ul>
 *   <li>Portrait: Full-bleed viewport + floating frosted-glass capsule bottom tab bar (Игры · Сборки · Драйверы · Система).</li>
 *   <li>Landscape: Left vertical SteamOS / PS5 translucent icon rail (72dp) + full-bleed right viewport.</li>
 *   <li>Gamepad: L1/R1 switches sections, B closes modal hub or returns to Игры.</li>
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
    private final FrameLayout contentHost;
    private final FrameLayout navHost;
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
    private final ImageView[] navIcons = new ImageView[4];
    private final TextView[] navLabels = new TextView[4];
    private View navBadge;

    public NxShell(Context c, NxHostActions host) {
        super(c);
        this.host = host;
        setBackgroundColor(NxTheme.BG_VOID);
        setFitsSystemWindows(false);

        contentHost = new FrameLayout(c);
        addView(contentHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        navHost = new FrameLayout(c);
        addView(navHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        modalHost = new FrameLayout(c);
        modalHost.setVisibility(GONE);
        addView(modalHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setupHost = new FrameLayout(c);
        setupHost.setVisibility(GONE);
        addView(setupHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        libraryScreen = new NxLibraryScreen(c, host, this::openGameHub, this::onHeroAccentChanged, () -> selectTab(TAB_DRIVERS));
        buildsScreen = new NxBuildsScreen(c, host, this::updateBuildBadge);
        driversScreen = new NxDriversScreen(c, host);
        systemScreen = new NxSystemScreen(c, host);

        landscape = isLandscapeConfig(c.getResources().getConfiguration());
        rebuildNav();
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
            rebuildNav();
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

    private void onHeroAccentChanged(int accent) {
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

    private void rebuildNav() {
        Context c = getContext();
        navHost.removeAllViews();

        LinearLayout container = new LinearLayout(c);
        container.setOrientation(landscape ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER);
        container.setBackground(NxGlass.card(c, NxTheme.GLASS_PANEL, NxTheme.GLASS_STROKE, landscape ? 24 : 999));
        container.setElevation(NxTheme.dpf(c, 16));

        int padH = NxTheme.dp(c, landscape ? 6 : 10);
        int padV = NxTheme.dp(c, landscape ? 14 : 6);
        container.setPadding(padH, padV, padH, padV);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(NxTheme.dp(c, landscape ? 8 : 14), NxTheme.dp(c, landscape ? 10 : 7),
                    NxTheme.dp(c, landscape ? 8 : 14), NxTheme.dp(c, landscape ? 10 : 7));

            FrameLayout iconBox = new FrameLayout(c);
            ImageView iv = NxIcons.view(c, TAB_ICONS[i], NxTheme.TEXT_SECONDARY, landscape ? 22 : 20);
            iconBox.addView(iv, new LayoutParams(NxTheme.dp(c, landscape ? 22 : 20), NxTheme.dp(c, landscape ? 22 : 20), Gravity.CENTER));
            if (i == TAB_BUILDS) {
                View dot = new View(c);
                dot.setBackground(NxGlass.round(c, NxTheme.STATUS_OK, 0, 999));
                dot.setVisibility(buildsScreen.hasActiveJob() ? VISIBLE : GONE);
                int dsz = NxTheme.dp(c, 8);
                LayoutParams dlp = new LayoutParams(dsz, dsz, Gravity.TOP | Gravity.END);
                iconBox.addView(dot, dlp);
                navBadge = dot;
            }
            item.addView(iconBox, new LinearLayout.LayoutParams(NxTheme.dp(c, 28), NxTheme.dp(c, 24)));

            TextView tv = NxTheme.label(c, TAB_NAMES[i], landscape ? 9.5f : 10.5f, NxTheme.TEXT_SECONDARY, 700);
            tv.setSingleLine(true);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = NxTheme.dp(c, 3);
            item.addView(tv, tlp);

            NxGlass.interactive(item, NxTheme.ACCENT);
            item.setOnClickListener(v -> selectTab(idx));

            navItems[i] = item;
            navIcons[i] = iv;
            navLabels[i] = tv;

            LinearLayout.LayoutParams ilp = landscape
                    ? new LinearLayout.LayoutParams(NxTheme.dp(c, 58), ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (landscape && i > 0) ilp.topMargin = NxTheme.dp(c, 6);
            container.addView(item, ilp);
        }

        LayoutParams nlp;
        if (landscape) {
            nlp = new LayoutParams(NxTheme.dp(c, 70), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.CENTER_VERTICAL);
        } else {
            nlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        }
        navHost.addView(container, nlp);
        styleNavSelection();
        applyInsetsToChildren();
    }

    private void styleNavSelection() {
        Context c = getContext();
        for (int i = 0; i < 4; i++) {
            if (navItems[i] == null) continue;
            boolean sel = i == activeTab;
            int col = sel ? currentAccent : NxTheme.TEXT_SECONDARY;
            navItems[i].setBackground(sel ? NxGlass.round(c, NxTheme.withAlpha(currentAccent, 32), NxTheme.withAlpha(currentAccent, 95), landscape ? 16 : 999) : null);
            navIcons[i].setImageDrawable(NxIcons.drawable(c, TAB_ICONS[i], col));
            navLabels[i].setTextColor(sel ? NxTheme.TEXT_PRIMARY : NxTheme.TEXT_SECONDARY);
        }
    }

    private void applyInsetsToChildren() {
        Context c = getContext();
        int navW = landscape ? NxTheme.dp(c, 92) : 0;
        int navH = landscape ? 0 : NxTheme.dp(c, 88);

        if (navHost.getChildCount() > 0) {
            View bar = navHost.getChildAt(0);
            LayoutParams lp = (LayoutParams) bar.getLayoutParams();
            if (landscape) {
                lp.leftMargin = insetLeft + NxTheme.dp(c, 12);
                lp.topMargin = insetTop + NxTheme.dp(c, 12);
                lp.bottomMargin = insetBottom + NxTheme.dp(c, 12);
                lp.rightMargin = 0;
            } else {
                lp.leftMargin = insetLeft + NxTheme.dp(c, 18);
                lp.rightMargin = insetRight + NxTheme.dp(c, 18);
                lp.bottomMargin = insetBottom + NxTheme.dp(c, 12);
                lp.topMargin = 0;
            }
            bar.setLayoutParams(lp);
        }

        libraryScreen.applyInsets(insetLeft + navW, insetTop, insetRight, insetBottom + navH, landscape);
        buildsScreen.applyInsets(insetLeft + navW, insetTop, insetRight, insetBottom + navH);
        driversScreen.applyInsets(insetLeft + navW, insetTop, insetRight, insetBottom + navH);
        systemScreen.applyInsets(insetLeft + navW, insetTop, insetRight, insetBottom + navH);
        if (activeSetup != null) activeSetup.applyInsets(insetLeft, insetTop, insetRight, insetBottom);
    }
}
