package dev.galaxynx.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/**
 * Console Hero (PS5 / SteamOS) Library Screen for GalaxyNX Ultra.
 * Full-bleed blurred game cover backdrop, dynamic per-game accent glow, giant glowing Play CTA,
 * adaptive Portrait/Landscape layout, and bottom cover carousel (with optional Grid toggle & inline search).
 */
public final class NxLibraryScreen extends FrameLayout {
    private final NxHostActions host;
    private final BiConsumer<NxModels.GameItem, Integer> openHub;
    private final IntConsumer onAccent;
    private final Runnable openDrivers;

    private final ImageView backdropImage;
    private final AmbientGlowView ambientGlow;
    private final LinearLayout mainColumn;
    private final TextView driverBadge;
    private final EditText searchInput;
    private final LinearLayout searchBox;
    private final ImageView viewToggleIcon;
    private final FrameLayout stageHost;
    private final LinearLayout accessBanner;

    private final List<NxModels.GameItem> allGames = new ArrayList<>();
    private final List<NxModels.GameItem> filtered = new ArrayList<>();
    private String selectedKey;
    private boolean gridMode;
    private boolean searchOpen;
    private boolean landscape;
    private String searchQuery = "";
    private int currentAccent = NxTheme.ACCENT;
    private int padL, padT, padR, padB;

    public NxLibraryScreen(Context c, NxHostActions host,
                           BiConsumer<NxModels.GameItem, Integer> openHub,
                           IntConsumer onAccent,
                           Runnable openDrivers) {
        super(c);
        this.host = host;
        this.openHub = openHub;
        this.onAccent = onAccent;
        this.openDrivers = openDrivers;
        setBackgroundColor(NxTheme.BG_VOID);

        // Layer 1: Full-bleed hardware-blurred game cover backdrop
        backdropImage = new ImageView(c);
        backdropImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdropImage.setAlpha(0.52f);
        NxGlass.blur(backdropImage, 26f);
        addView(backdropImage, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 2: Cinematic obsidian vignette + dynamic per-game radial accent glow
        ambientGlow = new AmbientGlowView(c);
        addView(ambientGlow, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 3: Foreground Console Hero layout
        mainColumn = new LinearLayout(c);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        addView(mainColumn, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top Bar
        LinearLayout topBar = new LinearLayout(c);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brandCol = new LinearLayout(c);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        TextView brand = NxTheme.label(c, "GALAXYNX ULTRA", 14f, NxTheme.TEXT_PRIMARY, 800);
        brand.setLetterSpacing(0.14f);
        TextView sub = NxTheme.mono(c, "S24 ULTRA · ADRENO 750", 10f, NxTheme.TEXT_MUTED, 700);
        sub.setLetterSpacing(0.08f);
        brandCol.addView(brand);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = NxTheme.dp(c, 2);
        brandCol.addView(sub, slp);
        topBar.addView(brandCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Active GPU driver pill (tappable -> jumps to Drivers tab)
        driverBadge = NxTheme.mono(c, "Adreno", 11.5f, NxTheme.ACCENT, 700);
        driverBadge.setSingleLine(true);
        driverBadge.setMaxWidth(NxTheme.dp(c, 130));
        driverBadge.setEllipsize(TextUtils.TruncateAt.END);
        driverBadge.setBackground(NxGlass.pillButton(c, NxTheme.GLASS_PILL, NxTheme.GLASS_STROKE, 999));
        driverBadge.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 7), NxTheme.dp(c, 12), NxTheme.dp(c, 7));
        NxGlass.interactive(driverBadge, NxTheme.ACCENT);
        driverBadge.setOnClickListener(v -> { if (openDrivers != null) openDrivers.run(); });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.rightMargin = NxTheme.dp(c, 8);
        topBar.addView(driverBadge, dlp);

        FrameLayout searchBtn = NxComponents.iconCircle(c, NxIcons.Glyph.SEARCH, NxTheme.TEXT_PRIMARY, "Поиск", v -> toggleSearch());
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
        blp1.rightMargin = NxTheme.dp(c, 8);
        topBar.addView(searchBtn, blp1);

        FrameLayout viewBtn = NxComponents.iconCircle(c, NxIcons.Glyph.GRID, NxTheme.TEXT_PRIMARY, "Вид библиотеки", v -> {
            gridMode = !gridMode;
            renderStage();
            updateViewToggleIcon();
        });
        viewToggleIcon = (ImageView) viewBtn.getChildAt(0);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
        blp2.rightMargin = NxTheme.dp(c, 8);
        topBar.addView(viewBtn, blp2);

        FrameLayout addBtn = NxComponents.iconCircle(c, NxIcons.Glyph.ADD, NxTheme.ACCENT, "Добавить игру", v -> host.onAddGame());
        topBar.addView(addBtn, new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40)));

        mainColumn.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Collapsible inline search box
        searchBox = new LinearLayout(c);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(NxGlass.card(c, NxTheme.GLASS_PILL, NxTheme.GLASS_STROKE, 16));
        searchBox.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 4), NxTheme.dp(c, 10), NxTheme.dp(c, 4));
        searchBox.setVisibility(GONE);

        searchInput = new EditText(c);
        searchInput.setHint("Найти игру по названию или Title ID…");
        searchInput.setHintTextColor(NxTheme.TEXT_MUTED);
        searchInput.setTextColor(NxTheme.TEXT_PRIMARY);
        searchInput.setTextSize(14f);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                applyFilterAndRender();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchBox.addView(searchInput, new LinearLayout.LayoutParams(0, NxTheme.dp(c, 40), 1f));
        FrameLayout clearSearch = NxComponents.iconCircle(c, NxIcons.Glyph.CLOSE, NxTheme.TEXT_SECONDARY, "Закрыть поиск", v -> {
            searchInput.setText("");
            toggleSearch();
        });
        searchBox.addView(clearSearch, new LinearLayout.LayoutParams(NxTheme.dp(c, 34), NxTheme.dp(c, 34)));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sblp.topMargin = NxTheme.dp(c, 10);
        mainColumn.addView(searchBox, sblp);

        // Optional All-Files Access banner
        accessBanner = new LinearLayout(c);
        accessBanner.setOrientation(LinearLayout.HORIZONTAL);
        accessBanner.setGravity(Gravity.CENTER_VERTICAL);
        accessBanner.setBackground(NxGlass.card(c, 0xCC2A1F0D, 0x66FBBF24, 16));
        accessBanner.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 10), NxTheme.dp(c, 14), NxTheme.dp(c, 10));
        accessBanner.setVisibility(GONE);
        TextView accTxt = NxTheme.label(c, "Нужен доступ ко всем файлам для чтения дампов и кэша", 12.5f, NxTheme.STATUS_WARN, 600);
        accessBanner.addView(accTxt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView accBtn = NxTheme.label(c, "Разрешить", 12.5f, NxTheme.TEXT_ON_ACCENT, 800);
        accBtn.setBackground(NxGlass.round(c, NxTheme.STATUS_WARN, 0, 999));
        accBtn.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 6), NxTheme.dp(c, 12), NxTheme.dp(c, 6));
        NxGlass.interactive(accBtn, NxTheme.STATUS_WARN);
        accBtn.setOnClickListener(v -> host.openAllFilesAccess());
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ablp.leftMargin = NxTheme.dp(c, 10);
        accessBanner.addView(accBtn, ablp);
        LinearLayout.LayoutParams banLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        banLp.topMargin = NxTheme.dp(c, 10);
        mainColumn.addView(accessBanner, banLp);

        // Main Hero / Grid Stage
        stageHost = new FrameLayout(c);
        mainColumn.addView(stageHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public void applyInsets(int left, int top, int right, int bottom, boolean isLandscape) {
        padL = left;
        padT = top;
        padR = right;
        padB = bottom;
        landscape = isLandscape;
        int h = NxTheme.dp(getContext(), 18);
        int v = NxTheme.dp(getContext(), 12);
        mainColumn.setPadding(padL + h, padT + v, padR + h, padB + NxTheme.dp(getContext(), 6));
        renderStage();
    }

    public void onLayoutModeChanged(boolean isLandscape) {
        landscape = isLandscape;
        renderStage();
    }

    public void refresh() {
        driverBadge.setText(host.activeDriverShort());
        accessBanner.setVisibility(host.hasAllFilesAccess() ? GONE : VISIBLE);
        host.loadLibraryAsync(items -> {
            allGames.clear();
            if (items != null) allGames.addAll(items);
            applyFilterAndRender();
        });
    }

    public void openSelectedHub() {
        NxModels.GameItem sel = selectedItem();
        if (sel != null) openHub.accept(sel, 0);
    }

    private void toggleSearch() {
        searchOpen = !searchOpen;
        searchBox.setVisibility(searchOpen ? VISIBLE : GONE);
        if (searchOpen) searchInput.requestFocus();
    }

    private void updateViewToggleIcon() {
        viewToggleIcon.setImageDrawable(NxIcons.drawable(getContext(),
                gridMode ? NxIcons.Glyph.CAROUSEL : NxIcons.Glyph.GRID, NxTheme.TEXT_PRIMARY));
    }

    private void applyFilterAndRender() {
        filtered.clear();
        for (NxModels.GameItem g : allGames) {
            if (searchQuery.isEmpty()
                    || g.name.toLowerCase(Locale.ROOT).contains(searchQuery)
                    || g.titleId.toLowerCase(Locale.ROOT).contains(searchQuery)) {
                filtered.add(g);
            }
        }
        if (selectedKey == null && !filtered.isEmpty()) {
            selectedKey = filtered.get(0).key();
        } else if (selectedKey != null && selectedItem() == null && !filtered.isEmpty()) {
            selectedKey = filtered.get(0).key();
        }
        renderStage();
    }

    private NxModels.GameItem selectedItem() {
        for (NxModels.GameItem g : filtered) if (g.key().equals(selectedKey)) return g;
        return filtered.isEmpty() ? null : filtered.get(0);
    }

    private void selectGame(NxModels.GameItem g) {
        if (g == null) return;
        selectedKey = g.key();
        updateBackdrop(g);
        renderStage();
    }

    private void updateBackdrop(NxModels.GameItem g) {
        if (g == null || g.cover == null) {
            backdropImage.setImageDrawable(null);
            currentAccent = NxTheme.ACCENT;
        } else {
            backdropImage.setImageBitmap(g.cover);
            currentAccent = g.accent != 0 ? g.accent : NxTheme.ACCENT;
        }
        ambientGlow.setAccent(currentAccent);
        driverBadge.setTextColor(currentAccent);
        if (onAccent != null) onAccent.accept(currentAccent);
    }

    private void renderStage() {
        Context c = getContext();
        stageHost.removeAllViews();

        if (allGames.isEmpty()) {
            updateBackdrop(null);
            stageHost.addView(buildEmptyOnboarding(c), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }
        if (filtered.isEmpty()) {
            TextView empty = NxTheme.label(c, "По запросу ничего не найдено", 15f, NxTheme.TEXT_SECONDARY, 600);
            empty.setGravity(Gravity.CENTER);
            stageHost.addView(empty, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }

        NxModels.GameItem hero = selectedItem();
        updateBackdrop(hero);

        if (gridMode) {
            stageHost.addView(buildGridStage(c), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            stageHost.addView(buildConsoleHeroStage(c, hero), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    /** Full PS5 / SteamOS Console Hero showcase + bottom cover carousel. */
    private View buildConsoleHeroStage(Context c, NxModels.GameItem g) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);

        // Top flexible Hero section
        ScrollView heroScroll = new ScrollView(c);
        heroScroll.setFillViewport(true);
        heroScroll.setVerticalScrollBarEnabled(false);

        LinearLayout heroWrap = new LinearLayout(c);
        heroWrap.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        heroWrap.setGravity(landscape ? Gravity.CENTER_VERTICAL : Gravity.BOTTOM);
        heroWrap.setPadding(0, NxTheme.dp(c, landscape ? 8 : 16), 0, NxTheme.dp(c, 12));

        // Cover art pedestal
        FrameLayout coverFrame = buildHeroCoverPedestal(c, g, landscape ? 148 : 164);
        if (landscape) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(NxTheme.dp(c, 148), NxTheme.dp(c, 148));
            clp.rightMargin = NxTheme.dp(c, 22);
            heroWrap.addView(coverFrame, clp);
        } else {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(NxTheme.dp(c, 164), NxTheme.dp(c, 164));
            clp.gravity = Gravity.START;
            clp.bottomMargin = NxTheme.dp(c, 16);
            heroWrap.addView(coverFrame, clp);
        }

        // Metadata + CTA column
        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);

        // Status + specs pills row
        LinearLayout pills = new LinearLayout(c);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pills.setGravity(Gravity.CENTER_VERTICAL);
        pills.addView(NxComponents.statusPill(c, g.statusLabel, statusColor(g.status)));
        addMicroPill(c, pills, g.resLabel);
        addMicroPill(c, pills, g.fpsLabel);
        if (g.playedText != null && !g.playedText.isEmpty()) addMicroPill(c, pills, g.playedText);
        info.addView(pills, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Giant Hero Title
        TextView title = NxTheme.label(c, g.name, landscape ? 26f : 28f, NxTheme.TEXT_PRIMARY, 800);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setShadowLayer(12f, 0f, 3f, 0x99000000);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = NxTheme.dp(c, 10);
        info.addView(title, tlp);

        // Subtitle: version, publisher, active driver
        StringBuilder meta = new StringBuilder();
        if (g.version != null && !g.version.isEmpty()) {
            meta.append(g.version.startsWith("v") ? g.version : "v" + g.version);
        }
        if (g.publisher != null && !g.publisher.isEmpty()) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append(g.publisher);
        }
        if (g.driverLabel != null && !g.driverLabel.isEmpty()) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append("GPU: ").append(g.driverLabel);
        }
        if (meta.length() > 0) {
            TextView sub = NxTheme.label(c, meta.toString(), 13f, NxTheme.TEXT_SECONDARY, 500);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = NxTheme.dp(c, 5);
            info.addView(sub, mlp);
        }

        if (g.statusReason != null && !g.statusReason.isEmpty() && g.status != NxModels.GameStatus.READY) {
            TextView reason = NxTheme.label(c, g.statusReason, 12.5f, statusColor(g.status), 500);
            reason.setMaxLines(2);
            reason.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = NxTheme.dp(c, 6);
            info.addView(reason, rlp);
        }

        // Action Buttons Row: giant glowing ▶ ИГРАТЬ + Настройки + Сейвы
        LinearLayout actions = new LinearLayout(c);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        String ctaLabel = ctaLabelFor(g);
        NxIcons.Glyph ctaIcon = g.status == NxModels.GameStatus.NEEDS_BUILD || g.status == NxModels.GameStatus.BUILDING
                ? NxIcons.Glyph.BOLT : NxIcons.Glyph.PLAY;
        int ctaColor = g.status == NxModels.GameStatus.PROBLEM || g.status == NxModels.GameStatus.UNSUPPORTED
                ? NxTheme.STATUS_WARN : currentAccent;
        LinearLayout primaryBtn = NxComponents.heroPlayButton(c, ctaIcon, ctaLabel, ctaColor, v -> host.onPrimaryAction(g));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.rightMargin = NxTheme.dp(c, 10);
        actions.addView(primaryBtn, plp);

        if (g.isScannedOnly) {
            LinearLayout filesBtn = NxComponents.glassButton(c, NxIcons.Glyph.LIBRARY, "Файлы", NxTheme.TEXT_PRIMARY, v -> host.onOpenScannedFiles(g));
            actions.addView(filesBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            LinearLayout cfgBtn = NxComponents.glassButton(c, NxIcons.Glyph.SLIDERS, "Настройки", NxTheme.TEXT_PRIMARY, v -> openHub.accept(g, 0));
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.rightMargin = NxTheme.dp(c, 10);
            actions.addView(cfgBtn, glp);

            if (!landscape) {
                FrameLayout savesBtn = NxComponents.iconCircle(c, NxIcons.Glyph.SAVES, NxTheme.TEXT_PRIMARY, "Сохранения", v -> openHub.accept(g, 2));
                actions.addView(savesBtn, new LinearLayout.LayoutParams(NxTheme.dp(c, 48), NxTheme.dp(c, 48)));
            } else {
                LinearLayout savesBtn = NxComponents.glassButton(c, NxIcons.Glyph.SAVES, "Сейвы", NxTheme.TEXT_PRIMARY, v -> openHub.accept(g, 2));
                actions.addView(savesBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }

        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = NxTheme.dp(c, 16);
        info.addView(actions, alp);

        if (landscape) {
            heroWrap.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        } else {
            heroWrap.addView(info, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        heroScroll.addView(heroWrap);
        root.addView(heroScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Cover Carousel
        LinearLayout carouselHeader = new LinearLayout(c);
        carouselHeader.setOrientation(LinearLayout.HORIZONTAL);
        carouselHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView libTitle = NxTheme.label(c, "БИБЛИОТЕКА · " + filtered.size(), 11f, NxTheme.TEXT_MUTED, 700);
        libTitle.setLetterSpacing(0.10f);
        carouselHeader.addView(libTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chlp.bottomMargin = NxTheme.dp(c, 8);
        root.addView(carouselHeader, chlp);

        HorizontalScrollView hsv = new HorizontalScrollView(c);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        LinearLayout strip = new LinearLayout(c);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(NxTheme.dp(c, 2), NxTheme.dp(c, 4), NxTheme.dp(c, 16), NxTheme.dp(c, 6));

        int tileDp = landscape ? 88 : 104;
        for (int i = 0; i < filtered.size(); i++) {
            NxModels.GameItem item = filtered.get(i);
            boolean active = item.key().equals(g.key());
            View card = buildCarouselTile(c, item, active, tileDp);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, active ? tileDp + 10 : tileDp), ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) ilp.leftMargin = NxTheme.dp(c, 12);
            strip.addView(card, ilp);
        }
        hsv.addView(strip);
        root.addView(hsv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private FrameLayout buildHeroCoverPedestal(Context c, NxModels.GameItem g, int sizeDp) {
        FrameLayout frame = new FrameLayout(c);
        frame.setBackground(NxGlass.round(c, NxTheme.BG_ELEVATED, NxTheme.withAlpha(currentAccent, 140), 24));
        frame.setElevation(NxTheme.dpf(c, 16));
        frame.setClipToOutline(true);
        frame.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, 24));
            }
        });

        if (g.cover != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(g.cover);
            frame.addView(iv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView monogram = NxTheme.label(c, initials(g.name), 44f, currentAccent, 800);
            monogram.setGravity(Gravity.CENTER);
            frame.addView(monogram, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        if (g.buildPercent >= 0 && g.buildPercent < 100) {
            View dim = new View(c);
            dim.setBackgroundColor(0x9905060A);
            frame.addView(dim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            NxComponents.ProgressRingView ring = new NxComponents.ProgressRingView(c);
            ring.setProgress(g.buildPercent / 100f, currentAccent);
            int rsz = NxTheme.dp(c, Math.round(sizeDp * 0.56f));
            frame.addView(ring, new LayoutParams(rsz, rsz, Gravity.CENTER));
            TextView pct = NxTheme.mono(c, g.buildPercent + "%", 15f, NxTheme.TEXT_PRIMARY, 800);
            frame.addView(pct, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        }
        return frame;
    }

    private View buildCarouselTile(Context c, NxModels.GameItem item, boolean active, int sizeDp) {
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);

        int px = NxTheme.dp(c, active ? sizeDp + 8 : sizeDp);
        FrameLayout art = new FrameLayout(c);
        art.setBackground(NxGlass.round(c, NxTheme.BG_SURFACE,
                active ? item.accent : NxTheme.GLASS_STROKE, 18));
        art.setClipToOutline(true);
        art.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, 18));
            }
        });
        if (item.cover != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(item.cover);
            art.addView(iv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView init = NxTheme.label(c, initials(item.name), 26f, item.accent, 800);
            init.setGravity(Gravity.CENTER);
            art.addView(init, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // Small status dot top-right
        View dot = new View(c);
        dot.setBackground(NxGlass.round(c, statusColor(item.status), 0xFF05060A, 999));
        LayoutParams dlp = new LayoutParams(NxTheme.dp(c, 11), NxTheme.dp(c, 11), Gravity.TOP | Gravity.END);
        dlp.topMargin = NxTheme.dp(c, 7);
        dlp.rightMargin = NxTheme.dp(c, 7);
        art.addView(dot, dlp);

        wrap.addView(art, new LinearLayout.LayoutParams(px, px));

        TextView name = NxTheme.label(c, item.name, 11.5f, active ? NxTheme.TEXT_PRIMARY : NxTheme.TEXT_SECONDARY, active ? 700 : 500);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = NxTheme.dp(c, 6);
        wrap.addView(name, nlp);

        NxGlass.interactive(wrap, item.accent);
        wrap.setOnClickListener(v -> {
            if (active) {
                if (item.isScannedOnly) host.onOpenScannedFiles(item);
                else openHub.accept(item, 0);
            } else selectGame(item);
        });
        wrap.setOnLongClickListener(v -> {
            selectGame(item);
            if (item.isScannedOnly) host.onOpenScannedFiles(item);
            else openHub.accept(item, 0);
            return true;
        });
        return wrap;
    }

    /** Optional clean Grid View when user toggles the Grid icon. */
    private View buildGridStage(Context c) {
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, NxTheme.dp(c, 12), 0, NxTheme.dp(c, 16));

        int cols = landscape ? 4 : 2;
        LinearLayout row = null;
        for (int i = 0; i < filtered.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = NxTheme.dp(c, 12);
                col.addView(row, rlp);
            }
            NxModels.GameItem g = filtered.get(i);
            View card = buildGridCard(c, g);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % cols > 0) clp.leftMargin = NxTheme.dp(c, 12);
            row.addView(card, clp);
        }
        if (row != null) {
            int rem = filtered.size() % cols;
            if (rem > 0) {
                for (int k = rem; k < cols; k++) {
                    View sp = new View(c);
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, 1, 1f);
                    clp.leftMargin = NxTheme.dp(c, 12);
                    row.addView(sp, clp);
                }
            }
        }
        sv.addView(col);
        return sv;
    }

    private View buildGridCard(Context c, NxModels.GameItem g) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(NxGlass.card(c, NxTheme.R_TILE));
        card.setPadding(NxTheme.dp(c, 10), NxTheme.dp(c, 10), NxTheme.dp(c, 10), NxTheme.dp(c, 12));

        FrameLayout art = new FrameLayout(c);
        art.setBackground(NxGlass.round(c, NxTheme.BG_ELEVATED, NxTheme.withAlpha(g.accent, 90), 14));
        art.setClipToOutline(true);
        art.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, 14));
            }
        });
        if (g.cover != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(g.cover);
            art.addView(iv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView init = NxTheme.label(c, initials(g.name), 30f, g.accent, 800);
            init.setGravity(Gravity.CENTER);
            art.addView(init, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        card.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NxTheme.dp(c, 128)));

        TextView name = NxTheme.label(c, g.name, 13.5f, NxTheme.TEXT_PRIMARY, 700);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = NxTheme.dp(c, 8);
        card.addView(name, nlp);

        TextView pill = NxComponents.statusPill(c, g.statusLabel, statusColor(g.status));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = NxTheme.dp(c, 6);
        card.addView(pill, plp);

        NxGlass.interactive(card, g.accent);
        card.setOnClickListener(v -> {
            selectGame(g);
            if (g.isScannedOnly) host.onOpenScannedFiles(g);
            else openHub.accept(g, 0);
        });
        return card;
    }

    /** Clean Russian onboarding card when the library is empty. */
    private View buildEmptyOnboarding(Context c) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        LinearLayout center = new LinearLayout(c);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setPadding(NxTheme.dp(c, 8), NxTheme.dp(c, 16), NxTheme.dp(c, 8), NxTheme.dp(c, 16));

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(NxGlass.card(c, 26));
        card.setPadding(NxTheme.dp(c, 24), NxTheme.dp(c, 28), NxTheme.dp(c, 24), NxTheme.dp(c, 24));

        FrameLayout emblem = new FrameLayout(c);
        emblem.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 22));
        emblem.addView(NxIcons.view(c, NxIcons.Glyph.CHIP, NxTheme.TEXT_ON_ACCENT, 34),
                new LayoutParams(NxTheme.dp(c, 34), NxTheme.dp(c, 34), Gravity.CENTER));
        card.addView(emblem, new LinearLayout.LayoutParams(NxTheme.dp(c, 68), NxTheme.dp(c, 68)));

        TextView h = NxTheme.label(c, "Добро пожаловать в GalaxyNX Ultra", 21f, NxTheme.TEXT_PRIMARY, 800);
        h.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = NxTheme.dp(c, 16);
        card.addView(h, hlp);

        TextView p = NxTheme.label(c, "Оптимизировано для Samsung Galaxy S24 Ultra (Snapdragon 8 Gen 3 · Adreno 750). Выберите папку с играми (.nsp / .xci / .nsz / .nup) — все игры и обновления найдутся автоматически.",
                13.5f, NxTheme.TEXT_SECONDARY, 400);
        p.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = NxTheme.dp(c, 8);
        card.addView(p, plp);

        LinearLayout steps = new LinearLayout(c);
        steps.setOrientation(LinearLayout.HORIZONTAL);
        steps.setGravity(Gravity.CENTER);
        String[] st = {"1 · Ключи", "2 · Прошивка", "3 · Папка игр"};
        for (int i = 0; i < st.length; i++) {
            TextView chip = NxComponents.statusPill(c, st[i], i == 2 ? NxTheme.STATUS_OK : NxTheme.ACCENT);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.leftMargin = NxTheme.dp(c, 8);
            steps.addView(chip, clp);
        }
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = NxTheme.dp(c, 18);
        card.addView(steps, stlp);

        LinearLayout cta = NxComponents.heroPlayButton(c, NxIcons.Glyph.ADD, "ВЫБРАТЬ ПАПКУ С ИГРАМИ", NxTheme.ACCENT, v -> host.pickGamesFolder());
        LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctlp.topMargin = NxTheme.dp(c, 22);
        card.addView(cta, ctlp);

        TextView wizardBtn = NxComponents.outlineButton(c, "Запустить мастер настройки", NxTheme.TEXT_SECONDARY, v -> host.reopenSetupWizard());
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = NxTheme.dp(c, 12);
        card.addView(wizardBtn, wlp);

        center.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(center);
        return sv;
    }

    private void addMicroPill(Context c, LinearLayout row, String text) {
        if (text == null || text.isEmpty()) return;
        TextView tv = NxTheme.mono(c, text, 11f, NxTheme.TEXT_SECONDARY, 700);
        tv.setSingleLine(true);
        tv.setBackground(NxGlass.round(c, 0x260E1320, NxTheme.GLASS_STROKE, 999));
        tv.setPadding(NxTheme.dp(c, 9), NxTheme.dp(c, 4), NxTheme.dp(c, 9), NxTheme.dp(c, 4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = NxTheme.dp(c, 6);
        row.addView(tv, lp);
    }

    private static int statusColor(NxModels.GameStatus s) {
        switch (s) {
            case READY:
            case UPDATING:    return NxTheme.STATUS_OK;
            case BUILDING:
            case NEEDS_BUILD: return NxTheme.STATUS_WARN;
            default:          return NxTheme.STATUS_DANGER;
        }
    }

    private static String ctaLabelFor(NxModels.GameItem g) {
        if (g.status == NxModels.GameStatus.READY || g.status == NxModels.GameStatus.UPDATING) return "ИГРАТЬ";
        if (g.status == NxModels.GameStatus.BUILDING) return "СБОРКА " + (g.buildPercent >= 0 ? g.buildPercent + "%" : "…");
        if (g.canResume) return "ПРОДОЛЖИТЬ";
        if (g.canBuild) return "СОБРАТЬ";
        if (g.canRepick) return "ВЫБРАТЬ ФАЙЛ";
        if (g.hasSaveProblem) return "ИСПРАВИТЬ СЕЙВ";
        return "ИГРАТЬ";
    }

    private static String initials(String name) {
        if (name == null || name.isEmpty()) return "NX";
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2) {
            return ("" + Character.toUpperCase(parts[0].charAt(0)) + Character.toUpperCase(parts[1].charAt(0)));
        }
        return name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT);
    }

    /** Draws the obsidian vignette + luminous dynamic per-game radial ambient light. */
    private static final class AmbientGlowView extends View {
        private int accent = NxTheme.ACCENT;
        private final Paint pGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pVig = new Paint(Paint.ANTI_ALIAS_FLAG);

        AmbientGlowView(Context c) { super(c); }

        void setAccent(int color) {
            accent = color;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            pGlow.setShader(new RadialGradient(w * 0.28f, h * 0.22f, Math.max(w, h) * 0.78f,
                    new int[] {NxTheme.withAlpha(accent, 96), NxTheme.withAlpha(NxTheme.companionOf(accent), 36), 0x0005060A},
                    new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, pGlow);

            pVig.setShader(new LinearGradient(0, 0, 0, h,
                    new int[] {0x7805060A, 0x3A05060A, 0xE205060A, 0xFA05060A},
                    new float[] {0f, 0.28f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, pVig);
        }
    }
}
