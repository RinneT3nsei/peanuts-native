package dev.galaxynx.ui;

import android.content.Context;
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
 * Clean One UI Dark / Steam Deck Game Library Screen for Samsung Galaxy S24 Ultra.
 * <ul>
 *   <li>Clean non-crowded header (Title + Search / View toggle / Add).</li>
 *   <li>Horizontally scrollable filter strip (Все · Готовые · Собрать · active GPU chip).</li>
 *   <li>Default spacious Obsidian Game Cards (1-col portrait / 2-col landscape) with crisp covers,
 *       full 2-line titles, clear status badges, and balanced 1-tap action buttons.</li>
 *   <li>Optional 2-col (4-col landscape) Cover Grid mode via top-bar toggle.</li>
 * </ul>
 */
public final class NxLibraryScreen extends FrameLayout {
    private static final int FILTER_ALL   = 0;
    private static final int FILTER_READY = 1;
    private static final int FILTER_BUILD = 2;

    private final NxHostActions host;
    private final BiConsumer<NxModels.GameItem, Integer> openHub;
    private final IntConsumer onAccent;
    private final Runnable openDrivers;

    private final LinearLayout mainColumn;
    private final LinearLayout searchBox;
    private final EditText searchInput;
    private final ImageView viewToggleIcon;
    private final LinearLayout filterStrip;
    private final LinearLayout accessBanner;
    private final FrameLayout listHost;

    private final List<NxModels.GameItem> allGames = new ArrayList<>();
    private final List<NxModels.GameItem> filtered = new ArrayList<>();
    private String selectedKey;
    private int activeFilter = FILTER_ALL;
    private boolean gridMode;
    private boolean searchOpen;
    private boolean landscape;
    private String searchQuery = "";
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

        mainColumn = new LinearLayout(c);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        addView(mainColumn, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 1. Clean Top Header (Title + 3 compact icon buttons — never crowds!)
        LinearLayout topBar = new LinearLayout(c);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brandCol = new LinearLayout(c);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        TextView brand = NxTheme.label(c, "GalaxyNX Ultra", 20f, NxTheme.TEXT_PRIMARY, 800);
        brand.setSingleLine(true);
        brand.setEllipsize(TextUtils.TruncateAt.END);
        TextView sub = NxTheme.mono(c, "S24 ULTRA · ADRENO 750", 10f, NxTheme.TEXT_MUTED, 700);
        sub.setSingleLine(true);
        sub.setLetterSpacing(0.06f);
        brandCol.addView(brand);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = NxTheme.dp(c, 2);
        brandCol.addView(sub, slp);
        topBar.addView(brandCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout searchBtn = NxComponents.iconCircle(c, NxIcons.Glyph.SEARCH, NxTheme.TEXT_PRIMARY, "Поиск", v -> toggleSearch());
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
        blp1.leftMargin = NxTheme.dp(c, 8);
        topBar.addView(searchBtn, blp1);

        FrameLayout viewBtn = NxComponents.iconCircle(c, NxIcons.Glyph.GRID, NxTheme.TEXT_PRIMARY, "Вид библиотеки", v -> {
            gridMode = !gridMode;
            updateViewToggleIcon();
            renderContent();
        });
        viewToggleIcon = (ImageView) viewBtn.getChildAt(0);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
        blp2.leftMargin = NxTheme.dp(c, 6);
        topBar.addView(viewBtn, blp2);

        FrameLayout addBtn = NxComponents.iconCircle(c, NxIcons.Glyph.ADD, NxTheme.ACCENT, "Добавить игры", v -> host.onAddGame());
        LinearLayout.LayoutParams blp3 = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
        blp3.leftMargin = NxTheme.dp(c, 6);
        topBar.addView(addBtn, blp3);

        mainColumn.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 2. Collapsible Search Box
        searchBox = new LinearLayout(c);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(NxGlass.card(c, NxTheme.GLASS_PILL, NxTheme.GLASS_STROKE, 14));
        searchBox.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 3), NxTheme.dp(c, 8), NxTheme.dp(c, 3));
        searchBox.setVisibility(GONE);

        searchInput = new EditText(c);
        searchInput.setHint("Поиск по названию или Title ID…");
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
        searchBox.addView(searchInput, new LinearLayout.LayoutParams(0, NxTheme.dp(c, 38), 1f));
        FrameLayout clearSearch = NxComponents.iconCircle(c, NxIcons.Glyph.CLOSE, NxTheme.TEXT_SECONDARY, "Закрыть поиск", v -> {
            searchInput.setText("");
            toggleSearch();
        });
        searchBox.addView(clearSearch, new LinearLayout.LayoutParams(NxTheme.dp(c, 34), NxTheme.dp(c, 34)));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sblp.topMargin = NxTheme.dp(c, 10);
        mainColumn.addView(searchBox, sblp);

        // 3. Horizontally Scrollable Filter & Active GPU Strip (never overflows!)
        HorizontalScrollView filterScroll = new HorizontalScrollView(c);
        filterScroll.setHorizontalScrollBarEnabled(false);
        filterStrip = new LinearLayout(c);
        filterStrip.setOrientation(LinearLayout.HORIZONTAL);
        filterStrip.setGravity(Gravity.CENTER_VERTICAL);
        filterScroll.addView(filterStrip);
        LinearLayout.LayoutParams fslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fslp.topMargin = NxTheme.dp(c, 10);
        fslp.bottomMargin = NxTheme.dp(c, 6);
        mainColumn.addView(filterScroll, fslp);

        // 4. Optional All-Files-Access Warning Banner
        accessBanner = new LinearLayout(c);
        accessBanner.setOrientation(LinearLayout.HORIZONTAL);
        accessBanner.setGravity(Gravity.CENTER_VERTICAL);
        accessBanner.setBackground(NxGlass.card(c, 0xCC2A1F0D, 0x66FBBF24, 14));
        accessBanner.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 10), NxTheme.dp(c, 12), NxTheme.dp(c, 10));
        accessBanner.setVisibility(GONE);
        TextView accTxt = NxTheme.label(c, "Нужен доступ ко всем файлам для чтения игр", 12.5f, NxTheme.STATUS_WARN, 600);
        accTxt.setMaxLines(2);
        accessBanner.addView(accTxt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView accBtn = NxTheme.label(c, "Разрешить", 12f, NxTheme.TEXT_ON_ACCENT, 800);
        accBtn.setSingleLine(true);
        accBtn.setBackground(NxGlass.round(c, NxTheme.STATUS_WARN, 0, 10));
        accBtn.setPadding(NxTheme.dp(c, 10), NxTheme.dp(c, 6), NxTheme.dp(c, 10), NxTheme.dp(c, 6));
        NxGlass.interactive(accBtn, NxTheme.STATUS_WARN);
        accBtn.setOnClickListener(v -> host.openAllFilesAccess());
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ablp.leftMargin = NxTheme.dp(c, 10);
        accessBanner.addView(accBtn, ablp);
        LinearLayout.LayoutParams banLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        banLp.bottomMargin = NxTheme.dp(c, 8);
        mainColumn.addView(accessBanner, banLp);

        // 5. Scrollable Game Cards / Grid Host
        listHost = new FrameLayout(c);
        mainColumn.addView(listHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public void applyInsets(int left, int top, int right, int bottom, boolean isLandscape) {
        padL = left;
        padT = top;
        padR = right;
        padB = bottom;
        landscape = isLandscape;
        int h = NxTheme.dp(getContext(), 16);
        int v = NxTheme.dp(getContext(), 10);
        mainColumn.setPadding(padL + h, padT + v, padR + h, padB);
        renderContent();
    }

    public void onLayoutModeChanged(boolean isLandscape) {
        landscape = isLandscape;
        renderContent();
    }

    public void refresh() {
        accessBanner.setVisibility(host.hasAllFilesAccess() ? GONE : VISIBLE);
        renderFilterStrip();
        host.loadLibraryAsync(items -> {
            allGames.clear();
            if (items != null) allGames.addAll(items);
            applyFilterAndRender();
        });
    }

    public void openSelectedHub() {
        NxModels.GameItem sel = selectedItem();
        if (sel == null) return;
        if (sel.isScannedOnly) host.onOpenScannedFiles(sel);
        else openHub.accept(sel, 0);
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

    private void renderFilterStrip() {
        Context c = getContext();
        filterStrip.removeAllViews();

        int readyCnt = 0, buildCnt = 0;
        for (NxModels.GameItem g : allGames) {
            if (g.status == NxModels.GameStatus.READY || g.status == NxModels.GameStatus.UPDATING) readyCnt++;
            else if (g.status == NxModels.GameStatus.NEEDS_BUILD || g.status == NxModels.GameStatus.BUILDING) buildCnt++;
        }

        addFilterChip(c, "Все (" + allGames.size() + ")", FILTER_ALL);
        if (readyCnt > 0) addFilterChip(c, "Готовые (" + readyCnt + ")", FILTER_READY);
        if (buildCnt > 0) addFilterChip(c, "Собрать (" + buildCnt + ")", FILTER_BUILD);

        // Active GPU driver pill (tappable -> jumps to Drivers tab)
        String drv = host.activeDriverShort();
        if (drv != null && drv.length() > 18) drv = drv.substring(0, 17) + "…";
        TextView gpuChip = NxTheme.mono(c, "GPU: " + drv + " ›", 11.5f, NxTheme.ACCENT, 700);
        gpuChip.setSingleLine(true);
        gpuChip.setBackground(NxGlass.pillButton(c, 0x1A38BDF8, 0x4438BDF8, 999));
        gpuChip.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 7), NxTheme.dp(c, 12), NxTheme.dp(c, 7));
        NxGlass.interactive(gpuChip, NxTheme.ACCENT);
        gpuChip.setOnClickListener(v -> { if (openDrivers != null) openDrivers.run(); });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = NxTheme.dp(c, 8);
        filterStrip.addView(gpuChip, glp);
    }

    private void addFilterChip(Context c, String label, int filterId) {
        boolean active = activeFilter == filterId;
        TextView chip = NxTheme.label(c, label, 12f, active ? NxTheme.TEXT_ON_ACCENT : NxTheme.TEXT_PRIMARY, active ? 800 : 600);
        chip.setSingleLine(true);
        chip.setBackground(active
                ? NxGlass.heroButton(c, NxTheme.ACCENT, 999)
                : NxGlass.pillButton(c, NxTheme.GLASS_PILL, NxTheme.GLASS_STROKE, 999));
        chip.setPadding(NxTheme.dp(c, 13), NxTheme.dp(c, 7), NxTheme.dp(c, 13), NxTheme.dp(c, 7));
        NxGlass.interactive(chip, NxTheme.ACCENT);
        chip.setOnClickListener(v -> {
            activeFilter = filterId;
            applyFilterAndRender();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (filterStrip.getChildCount() > 0) lp.leftMargin = NxTheme.dp(c, 7);
        filterStrip.addView(chip, lp);
    }

    private void applyFilterAndRender() {
        filtered.clear();
        for (NxModels.GameItem g : allGames) {
            if (activeFilter == FILTER_READY
                    && g.status != NxModels.GameStatus.READY && g.status != NxModels.GameStatus.UPDATING) continue;
            if (activeFilter == FILTER_BUILD
                    && g.status != NxModels.GameStatus.NEEDS_BUILD && g.status != NxModels.GameStatus.BUILDING) continue;
            if (searchQuery.isEmpty()
                    || g.name.toLowerCase(Locale.ROOT).contains(searchQuery)
                    || g.titleId.toLowerCase(Locale.ROOT).contains(searchQuery)) {
                filtered.add(g);
            }
        }
        if (selectedKey == null && !filtered.isEmpty()) selectedKey = filtered.get(0).key();
        if (onAccent != null) onAccent.accept(NxTheme.ACCENT);
        renderFilterStrip();
        renderContent();
    }

    private NxModels.GameItem selectedItem() {
        for (NxModels.GameItem g : filtered) if (g.key().equals(selectedKey)) return g;
        return filtered.isEmpty() ? null : filtered.get(0);
    }

    private void renderContent() {
        Context c = getContext();
        listHost.removeAllViews();

        if (allGames.isEmpty()) {
            listHost.addView(buildEmptyState(c), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }
        if (filtered.isEmpty()) {
            TextView empty = NxTheme.label(c, "В этом разделе пока нет игр", 14.5f, NxTheme.TEXT_SECONDARY, 600);
            empty.setGravity(Gravity.CENTER);
            listHost.addView(empty, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, NxTheme.dp(c, 6), 0, NxTheme.dp(c, 18));

        if (gridMode) {
            buildGridInto(c, col);
        } else {
            buildCardsInto(c, col);
        }

        sv.addView(col, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listHost.addView(sv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Default Mode: Spacious, readable Obsidian Game Cards (1 col portrait / 2 col landscape). */
    private void buildCardsInto(Context c, LinearLayout col) {
        int cols = landscape ? 2 : 1;
        LinearLayout row = null;
        for (int i = 0; i < filtered.size(); i++) {
            NxModels.GameItem g = filtered.get(i);
            View card = buildGameCard(c, g);
            if (cols == 1) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.topMargin = NxTheme.dp(c, 10);
                col.addView(card, lp);
            } else {
                if (i % cols == 0) {
                    row = new LinearLayout(c);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 0) rlp.topMargin = NxTheme.dp(c, 10);
                    col.addView(row, rlp);
                }
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i % cols > 0) clp.leftMargin = NxTheme.dp(c, 10);
                row.addView(card, clp);
            }
        }
        if (cols == 2 && row != null && filtered.size() % 2 == 1) {
            View sp = new View(c);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, 1, 1f);
            clp.leftMargin = NxTheme.dp(c, 10);
            row.addView(sp, clp);
        }
    }

    private View buildGameCard(Context c, NxModels.GameItem g) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        int stColor = statusColor(g.status);
        int stroke = g.status == NxModels.GameStatus.BUILDING
                ? NxTheme.withAlpha(NxTheme.STATUS_WARN, 130)
                : NxTheme.GLASS_STROKE;
        card.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, stroke, 18));
        card.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 12), NxTheme.dp(c, 12), NxTheme.dp(c, 12));

        // Top row: Cover (74dp) + Full Title & Meta (weight=1)
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout cover = buildCoverBox(c, g, 74, 14);
        LinearLayout.LayoutParams cvlp = new LinearLayout.LayoutParams(NxTheme.dp(c, 74), NxTheme.dp(c, 74));
        cvlp.rightMargin = NxTheme.dp(c, 12);
        top.addView(cover, cvlp);

        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);

        TextView title = NxTheme.label(c, g.name, 16f, NxTheme.TEXT_PRIMARY, 800);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title);

        // Status pill + version
        LinearLayout statusRow = new LinearLayout(c);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.addView(NxComponents.statusPill(c, g.statusLabel, stColor));
        if (g.version != null && !g.version.isEmpty()) {
            String vStr = g.version.startsWith("v") ? g.version : "v" + g.version;
            TextView vTv = NxTheme.mono(c, vStr, 11.5f, NxTheme.TEXT_MUTED, 700);
            vTv.setSingleLine(true);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.leftMargin = NxTheme.dp(c, 8);
            statusRow.addView(vTv, vlp);
        }
        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srlp.topMargin = NxTheme.dp(c, 6);
        info.addView(statusRow, srlp);

        // Single clean metadata/reason line
        String subLine = detailLineFor(g);
        if (!subLine.isEmpty()) {
            TextView sub = NxTheme.label(c, subLine, 12f,
                    g.status == NxModels.GameStatus.PROBLEM ? NxTheme.STATUS_DANGER : NxTheme.TEXT_SECONDARY, 500);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = NxTheme.dp(c, 5);
            info.addView(sub, subLp);
        }

        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        NxGlass.interactive(top, g.accent);
        top.setOnClickListener(v -> {
            selectedKey = g.key();
            if (g.isScannedOnly) host.onOpenScannedFiles(g);
            else openHub.accept(g, 0);
        });
        card.addView(top);

        // Bottom Action Row: Primary CTA (weight=1) + compact square icon buttons (44dp) — ZERO overlap!
        LinearLayout actions = new LinearLayout(c);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        View primaryBtn;
        if (g.status == NxModels.GameStatus.UNSUPPORTED) {
            primaryBtn = NxComponents.glassButton(c, NxIcons.Glyph.SHIELD, "Не поддерживается", NxTheme.TEXT_MUTED,
                    v -> host.onPrimaryAction(g));
        } else {
            NxIcons.Glyph icon = (g.status == NxModels.GameStatus.NEEDS_BUILD || g.status == NxModels.GameStatus.BUILDING)
                    ? NxIcons.Glyph.BOLT : NxIcons.Glyph.PLAY;
            int ctaColor = g.status == NxModels.GameStatus.READY || g.status == NxModels.GameStatus.UPDATING
                    ? NxTheme.ACCENT
                    : g.status == NxModels.GameStatus.NEEDS_BUILD || g.status == NxModels.GameStatus.BUILDING
                    ? NxTheme.STATUS_WARN : NxTheme.STATUS_DANGER;
            primaryBtn = NxComponents.heroPlayButton(c, icon, ctaLabelFor(g), ctaColor, v -> {
                selectedKey = g.key();
                host.onPrimaryAction(g);
            });
        }
        actions.addView(primaryBtn, new LinearLayout.LayoutParams(0, NxTheme.dp(c, 44), 1f));

        if (g.isScannedOnly) {
            FrameLayout filesBtn = NxComponents.iconCircle(c, NxIcons.Glyph.LIBRARY, NxTheme.TEXT_PRIMARY, "Файлы игры",
                    v -> { selectedKey = g.key(); host.onOpenScannedFiles(g); });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(NxTheme.dp(c, 44), NxTheme.dp(c, 44));
            flp.leftMargin = NxTheme.dp(c, 8);
            actions.addView(filesBtn, flp);
        } else {
            FrameLayout cfgBtn = NxComponents.iconCircle(c, NxIcons.Glyph.SLIDERS, NxTheme.TEXT_PRIMARY, "Настройки игры",
                    v -> { selectedKey = g.key(); openHub.accept(g, 0); });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(NxTheme.dp(c, 44), NxTheme.dp(c, 44));
            clp.leftMargin = NxTheme.dp(c, 8);
            actions.addView(cfgBtn, clp);

            FrameLayout saveBtn = NxComponents.iconCircle(c, NxIcons.Glyph.SAVES, NxTheme.TEXT_PRIMARY, "Сохранения",
                    v -> { selectedKey = g.key(); openHub.accept(g, 2); });
            LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(NxTheme.dp(c, 44), NxTheme.dp(c, 44));
            svlp.leftMargin = NxTheme.dp(c, 8);
            actions.addView(saveBtn, svlp);
        }

        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = NxTheme.dp(c, 11);
        card.addView(actions, alp);

        return card;
    }

    /** Optional Cover Grid Mode (2 cols portrait / 4 cols landscape). */
    private void buildGridInto(Context c, LinearLayout col) {
        int cols = landscape ? 4 : 2;
        LinearLayout row = null;
        for (int i = 0; i < filtered.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = NxTheme.dp(c, 10);
                col.addView(row, rlp);
            }
            NxModels.GameItem g = filtered.get(i);
            View tile = buildGridTile(c, g);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % cols > 0) clp.leftMargin = NxTheme.dp(c, 10);
            row.addView(tile, clp);
        }
        if (row != null) {
            int rem = filtered.size() % cols;
            if (rem > 0) {
                for (int k = rem; k < cols; k++) {
                    View sp = new View(c);
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, 1, 1f);
                    clp.leftMargin = NxTheme.dp(c, 10);
                    row.addView(sp, clp);
                }
            }
        }
    }

    private View buildGridTile(Context c, NxModels.GameItem g) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, NxTheme.GLASS_STROKE, 16));
        card.setPadding(NxTheme.dp(c, 9), NxTheme.dp(c, 9), NxTheme.dp(c, 9), NxTheme.dp(c, 10));

        FrameLayout cover = buildCoverBox(c, g, 0, 12);
        card.addView(cover, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NxTheme.dp(c, 132)));

        TextView name = NxTheme.label(c, g.name, 13.5f, NxTheme.TEXT_PRIMARY, 700);
        name.setMaxLines(2);
        name.setMinLines(2);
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
            selectedKey = g.key();
            if (g.status == NxModels.GameStatus.READY || g.status == NxModels.GameStatus.UPDATING) {
                host.onLaunchGame(g);
            } else if (g.isScannedOnly) {
                host.onOpenScannedFiles(g);
            } else {
                openHub.accept(g, 0);
            }
        });
        card.setOnLongClickListener(v -> {
            selectedKey = g.key();
            if (g.isScannedOnly) host.onOpenScannedFiles(g);
            else openHub.accept(g, 0);
            return true;
        });
        return card;
    }

    private FrameLayout buildCoverBox(Context c, NxModels.GameItem g, int sizeDp, int radiusDp) {
        FrameLayout art = new FrameLayout(c);
        art.setBackground(NxGlass.round(c, NxTheme.BG_SURFACE, NxTheme.withAlpha(g.accent, 80), radiusDp));
        art.setClipToOutline(true);
        art.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, radiusDp));
            }
        });
        if (g.cover != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(g.cover);
            art.addView(iv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView init = NxTheme.label(c, initials(g.name), sizeDp > 0 ? 22f : 28f, g.accent, 800);
            init.setGravity(Gravity.CENTER);
            art.addView(init, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return art;
    }

    private View buildEmptyState(Context c) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        LinearLayout center = new LinearLayout(c);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setPadding(NxTheme.dp(c, 4), NxTheme.dp(c, 16), NxTheme.dp(c, 4), NxTheme.dp(c, 16));

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, NxTheme.GLASS_STROKE, 22));
        card.setPadding(NxTheme.dp(c, 22), NxTheme.dp(c, 26), NxTheme.dp(c, 22), NxTheme.dp(c, 22));

        FrameLayout emblem = new FrameLayout(c);
        emblem.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 18));
        emblem.addView(NxIcons.view(c, NxIcons.Glyph.LIBRARY, NxTheme.TEXT_ON_ACCENT, 28),
                new LayoutParams(NxTheme.dp(c, 28), NxTheme.dp(c, 28), Gravity.CENTER));
        card.addView(emblem, new LinearLayout.LayoutParams(NxTheme.dp(c, 60), NxTheme.dp(c, 60)));

        TextView h = NxTheme.label(c, "Библиотека пуста", 20f, NxTheme.TEXT_PRIMARY, 800);
        h.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = NxTheme.dp(c, 14);
        card.addView(h, hlp);

        TextView p = NxTheme.label(c, "Выберите папку с файлами игр (.nsp, .xci, .nsz, .nup) — все игры, обновления и DLC найдутся автоматически.",
                13.5f, NxTheme.TEXT_SECONDARY, 400);
        p.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = NxTheme.dp(c, 8);
        card.addView(p, plp);

        LinearLayout cta = NxComponents.heroPlayButton(c, NxIcons.Glyph.ADD, "Выбрать папку с играми", NxTheme.ACCENT, v -> host.pickGamesFolder());
        LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctlp.topMargin = NxTheme.dp(c, 20);
        card.addView(cta, ctlp);

        TextView wizard = NxComponents.outlineButton(c, "Открыть мастер настройки", NxTheme.TEXT_SECONDARY, v -> host.reopenSetupWizard());
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = NxTheme.dp(c, 10);
        card.addView(wizard, wlp);

        center.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(center);
        return sv;
    }

    private static String detailLineFor(NxModels.GameItem g) {
        if (g.status == NxModels.GameStatus.READY || g.status == NxModels.GameStatus.UPDATING) {
            StringBuilder sb = new StringBuilder();
            if (g.resLabel != null && !g.resLabel.isEmpty()) sb.append(g.resLabel);
            if (g.fpsLabel != null && !g.fpsLabel.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(g.fpsLabel);
            }
            if (g.playedText != null && !g.playedText.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(g.playedText);
            } else if (g.driverLabel != null && !g.driverLabel.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(g.driverLabel);
            }
            return sb.toString();
        }
        if (g.statusReason != null && !g.statusReason.isEmpty()) return g.statusReason;
        if (g.filesSummary != null && !g.filesSummary.isEmpty()) return g.filesSummary;
        return g.titleId;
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
        if (g.status == NxModels.GameStatus.READY || g.status == NxModels.GameStatus.UPDATING) return "Играть";
        if (g.status == NxModels.GameStatus.BUILDING) return "Сборка " + (g.buildPercent >= 0 ? g.buildPercent + "%" : "…");
        if (g.canResume) return "Продолжить сборку";
        if (g.canBuild) return "Собрать";
        if (g.canRepick) return "Выбрать файл";
        if (g.hasSaveProblem) return "Исправить сейв";
        return "Открыть";
    }

    private static String initials(String name) {
        if (name == null || name.isEmpty()) return "NX";
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2) {
            return ("" + Character.toUpperCase(parts[0].charAt(0)) + Character.toUpperCase(parts[1].charAt(0)));
        }
        return name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT);
    }
}
