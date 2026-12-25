package dev.peanuts.ingame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import dev.galaxynx.ui.NxComponents;
import dev.galaxynx.ui.NxGlass;
import dev.galaxynx.ui.NxIcons;
import dev.galaxynx.ui.NxInGameMenu;
import dev.galaxynx.ui.NxTheme;
import dev.peanuts.overlay.Hud;
import dev.peanuts.overlay.SocTemp;
import dev.peanuts.ui.MenuFeel;

import java.util.ArrayList;
import java.util.List;

/**
 * GalaxyNX Ultra Centered Frosted Obsidian Command Deck (In-Game Pause Menu).
 * Replaces the legacy Peanuts left-sliding grey drawer with a centered translucent console card:
 * live S24 Ultra telemetry strip (SoC °C / RAM / GPU), dynamic cover accent glow, glowing Resume CTA,
 * 2-column frosted glass action tiles, Russian inline Exit confirmation, and full gamepad D-pad/A/B control.
 */
public final class GameMenu extends FrameLayout {

    public static final class Item {
        final String icon, title;
        final boolean chevron;
        final Runnable run;
        View row;
        final List<TextView> values = new ArrayList<>();
        String valueText;
        boolean valueBad;

        public Item(String icon, String title, boolean chevron, Runnable run) {
            this.icon = icon;
            this.title = title;
            this.chevron = chevron;
            this.run = run;
        }

        public String icon() { return icon; }
        public String title() { return title; }
        public boolean chevron() { return chevron; }
        public void run() { if (run != null) run.run(); }
        public void bind(TextView v) { values.add(v); value(valueText, valueBad); }
        public String valueText() { return valueText; }

        public void value(String v, boolean bad) {
            valueText = v;
            valueBad = bad;
            for (TextView value : values) {
                value.setText(v == null ? "" : v);
                value.setTextColor(bad ? NxTheme.STATUS_WARN : NxTheme.TEXT_SECONDARY);
                value.setVisibility(v == null || v.isEmpty() ? GONE : VISIBLE);
            }
        }
    }

    private final View scrim;
    private final LinearLayout deck, gridHost, telemetryStrip;
    private final ScrollView scroll;
    private final ImageView cover;
    private final TextView name, version, time, note;
    private final FrameLayout bottom;
    private final List<Item> items = new ArrayList<>();
    private final int rowPx;
    private final float text;
    private int accent = NxTheme.ACCENT;
    private Item stop;
    private View stopRow;
    private LinearLayout ask;
    private TextView keep, stopNow;
    private int sel;
    private int askSel;
    private boolean open, asking, pad;
    private java.util.function.LongSupplier startedAt = () -> 0;
    public Runnable onClosed;

    public GameMenu(Context c, int widthPx, int rowPx, float text) {
        super(c);
        this.rowPx = Math.max(rowPx, NxTheme.dp(c, 46));
        this.text = text;

        scrim = new View(c);
        scrim.setBackgroundColor(Look.SCRIM);
        scrim.setOnClickListener(v -> close(null));
        scrim.setContentDescription("Вернуться в игру");
        addView(scrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Centered Frosted Obsidian Command Deck Card (bounded max-height so ScrollView never collapses)
        int maxH = Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.86f);
        deck = new LinearLayout(c) {
            @Override protected void onMeasure(int wSpec, int hSpec) {
                int cap = MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST);
                super.onMeasure(wSpec, cap);
            }
        };
        deck.setOrientation(LinearLayout.VERTICAL);
        deck.setBackground(NxGlass.card(c, 0xF514171F, 0x16FFFFFF, 24));
        deck.setElevation(NxTheme.dpf(c, 20));
        int p = NxTheme.dp(c, 16);
        deck.setPadding(p, NxTheme.dp(c, 14), p, NxTheme.dp(c, 14));
        deck.setClickable(true);

        int maxW = Math.min(NxTheme.dp(c, 500), Math.round(c.getResources().getDisplayMetrics().widthPixels * 0.90f));
        LayoutParams dlp = new LayoutParams(Math.max(NxTheme.dp(c, 300), maxW), LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        dlp.topMargin = NxTheme.dp(c, 10);
        dlp.bottomMargin = NxTheme.dp(c, 10);
        addView(deck, dlp);

        // Header: cover + title + version + session time + brand badge
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        cover = new ImageView(c);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(NxGlass.round(c, NxTheme.BG_SURFACE, NxTheme.GLASS_STROKE, 14));
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, 14));
            }
        });
        cover.setClipToOutline(true);
        int cs = NxTheme.dp(c, 50);
        head.addView(cover, new LinearLayout.LayoutParams(cs, cs));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(NxTheme.dp(c, 13), 0, 0, 0);
        name = label(c, 17, NxTheme.TEXT_PRIMARY, Typeface.BOLD);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(name);

        LinearLayout subLine = new LinearLayout(c);
        subLine.setOrientation(LinearLayout.HORIZONTAL);
        subLine.setGravity(Gravity.CENTER_VERTICAL);
        subLine.setPadding(0, NxTheme.dp(c, 4), 0, 0);
        version = label(c, 11, NxTheme.ACCENT, Typeface.BOLD);
        version.setBackground(NxGlass.round(c, 0x2238BDF8, 0x4438BDF8, 999));
        version.setPadding(NxTheme.dp(c, 8), NxTheme.dp(c, 2), NxTheme.dp(c, 8), NxTheme.dp(c, 2));
        version.setVisibility(GONE);
        subLine.addView(version);
        time = label(c, 12, NxTheme.TEXT_SECONDARY, Typeface.NORMAL);
        time.setSingleLine(true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.leftMargin = NxTheme.dp(c, 8);
        subLine.addView(time, tl);
        col.addView(subLine);
        head.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        deck.addView(head);

        // Live S24 Ultra Telemetry strip (horizontally scrollable so long driver names never clip!)
        HorizontalScrollView telScroll = new HorizontalScrollView(c);
        telScroll.setHorizontalScrollBarEnabled(false);
        telemetryStrip = new LinearLayout(c);
        telemetryStrip.setOrientation(LinearLayout.HORIZONTAL);
        telemetryStrip.setGravity(Gravity.CENTER_VERTICAL);
        telScroll.addView(telemetryStrip);
        LinearLayout.LayoutParams telLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        telLp.topMargin = NxTheme.dp(c, 10);
        telLp.bottomMargin = NxTheme.dp(c, 10);
        deck.addView(telScroll, telLp);

        // Scrollable action tiles (1st item = glowing Resume CTA, remaining = 2-column frosted grid)
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        gridHost = new LinearLayout(c);
        gridHost.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(gridHost, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        deck.addView(scroll, slp);

        note = label(c, 12, NxTheme.STATUS_WARN, Typeface.NORMAL);
        note.setPadding(NxTheme.dp(c, 4), NxTheme.dp(c, 6), NxTheme.dp(c, 4), NxTheme.dp(c, 2));
        note.setVisibility(GONE);
        deck.addView(note);

        View hair = new View(c);
        hair.setBackgroundColor(0x22FFFFFF);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, NxTheme.dp(c, 1)));
        hl.topMargin = NxTheme.dp(c, 10);
        hl.bottomMargin = NxTheme.dp(c, 10);
        deck.addView(hair, hl);

        bottom = new FrameLayout(c);
        deck.addView(bottom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.setFocusable(false);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
        setVisibility(GONE);
    }

    TextView label(Context c, float sp, int color, int style) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * text);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(Typeface.SANS_SERIF, style == Typeface.BOLD ? 700 : 500, false));
        t.setIncludeFontPadding(false);
        return t;
    }

    public void game(String gameName, String ver, java.util.function.LongSupplier started) {
        name.setText(gameName == null ? "" : gameName);
        version(ver);
        startedAt = started == null ? () -> 0 : started;
    }

    public void version(String ver) {
        version.setText(ver == null ? "" : "v" + ver);
        version.setVisibility(ver == null || ver.isEmpty() ? GONE : VISIBLE);
    }

    public void cover(Bitmap b) {
        if (b != null) {
            cover.setImageBitmap(b);
            accent = NxTheme.accentFromCover(b);
            paint();
        }
    }

    public void items(List<Item> rows, Item stopItem) {
        Context c = getContext();
        items.clear();
        gridHost.removeAllViews();
        items.addAll(rows);

        if (!items.isEmpty()) {
            // Item 0: Hero glowing Resume button
            Item resume = items.get(0);
            resume.row = buildHeroRow(c, resume);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = NxTheme.dp(c, 10);
            gridHost.addView(resume.row, rlp);

            // Remaining items in sleek 2-column grid
            LinearLayout pair = null;
            for (int i = 1; i < items.size(); i++) {
                Item it = items.get(i);
                it.row = buildTileRow(c, it);
                if ((i - 1) % 2 == 0) {
                    pair = new LinearLayout(c);
                    pair.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 1) plp.topMargin = NxTheme.dp(c, 8);
                    gridHost.addView(pair, plp);
                }
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if ((i - 1) % 2 == 1) tlp.leftMargin = NxTheme.dp(c, 8);
                pair.addView(it.row, tlp);
            }
            if (pair != null && (items.size() - 1) % 2 == 1) {
                View sp = new View(c);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, 1, 1f);
                slp.leftMargin = NxTheme.dp(c, 8);
                pair.addView(sp, slp);
            }
        }

        stop = stopItem;
        stopRow = buildStopRow(c, stopItem);
        bottom.removeAllViews();
        bottom.addView(stopRow);
        sel = 0;
        paint();
    }

    private View buildHeroRow(Context c, Item it) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        r.setMinimumHeight(NxTheme.dp(c, 50));
        r.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 12), NxTheme.dp(c, 16), NxTheme.dp(c, 12));
        ImageView ic = NxIcons.view(c, NxInGameMenu.glyphFor(it.icon), NxTheme.TEXT_ON_ACCENT, 20);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 20), NxTheme.dp(c, 20));
        ilp.rightMargin = NxTheme.dp(c, 10);
        r.addView(ic, ilp);
        TextView t = label(c, 15.5f, NxTheme.TEXT_ON_ACCENT, Typeface.BOLD);
        t.setText(it.title);
        t.setSingleLine(true);
        r.addView(t);
        r.setClickable(true);
        r.setContentDescription(it.title);
        r.setOnClickListener(v -> { pad = false; sel = indexOf(it); paint(); press(it); });
        return r;
    }

    private View buildTileRow(Context c, Item it) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(rowPx);
        r.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 10), NxTheme.dp(c, 12), NxTheme.dp(c, 10));

        ImageView ic = NxIcons.view(c, NxInGameMenu.glyphFor(it.icon), NxTheme.ACCENT, 19);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 19), NxTheme.dp(c, 19));
        ilp.rightMargin = NxTheme.dp(c, 10);
        r.addView(ic, ilp);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = label(c, 13.5f, NxTheme.TEXT_PRIMARY, Typeface.BOLD);
        t.setText(it.title);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);

        TextView value = label(c, 11f, NxTheme.TEXT_SECONDARY, Typeface.NORMAL);
        value.setSingleLine(true);
        value.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = NxTheme.dp(c, 2);
        col.addView(value, vlp);
        it.bind(value);

        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setClickable(true);
        r.setContentDescription(it.title);
        r.setOnClickListener(v -> { pad = false; sel = indexOf(it); paint(); press(it); });
        return r;
    }

    private View buildStopRow(Context c, Item it) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        r.setMinimumHeight(NxTheme.dp(c, 46));
        r.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 10), NxTheme.dp(c, 14), NxTheme.dp(c, 10));
        ImageView ic = NxIcons.view(c, NxIcons.Glyph.STOP, NxTheme.STATUS_DANGER, 18);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 18), NxTheme.dp(c, 18));
        ilp.rightMargin = NxTheme.dp(c, 8);
        r.addView(ic, ilp);
        TextView t = label(c, 14f, NxTheme.STATUS_DANGER, Typeface.BOLD);
        t.setText(it.title);
        r.addView(t);
        r.setClickable(true);
        r.setContentDescription(it.title);
        r.setOnClickListener(v -> { pad = false; sel = items.size(); paint(); press(it); });
        return r;
    }

    private int indexOf(Item it) { int i = items.indexOf(it); return i >= 0 ? i : items.size(); }

    private void press(Item it) {
        if (it == stop) { askStop(); return; }
        if (it.run != null) it.run.run();
    }

    private void askStop() {
        Context c = getContext();
        asking = true;
        askSel = 0;
        ask = new LinearLayout(c);
        ask.setOrientation(LinearLayout.VERTICAL);
        ask.setPadding(NxTheme.dp(c, 4), NxTheme.dp(c, 2), NxTheme.dp(c, 4), NxTheme.dp(c, 2));
        TextView q = label(c, 15, NxTheme.TEXT_PRIMARY, Typeface.BOLD);
        q.setText("Выйти из игры?");
        ask.addView(q);
        TextView w = label(c, 12.5f, NxTheme.TEXT_SECONDARY, Typeface.NORMAL);
        w.setText("Несохранённый прогресс будет потерян. Лог сохранится для отправки.");
        w.setPadding(0, NxTheme.dp(c, 4), 0, NxTheme.dp(c, 10));
        ask.addView(w);
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.HORIZONTAL);
        keep = button(c, "Остаться", v -> { pad = false; cancelStop(); });
        stopNow = button(c, "Выйти", v -> { pad = false; if (stop.run != null) stop.run.run(); });
        stopNow.setTextColor(NxTheme.STATUS_DANGER);
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, NxTheme.dp(c, 44), 1);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, NxTheme.dp(c, 44), 1);
        sl.leftMargin = NxTheme.dp(c, 10);
        b.addView(keep, kl);
        b.addView(stopNow, sl);
        ask.addView(b);
        bottom.removeAllViews();
        bottom.addView(ask);
        ask.setAlpha(0f);
        ask.animate().alpha(1f).setDuration(Look.TAB_IN_MS).setInterpolator(Look.OUT);
        paint();
    }

    private TextView button(Context c, String s, View.OnClickListener l) {
        TextView t = label(c, 14, NxTheme.TEXT_PRIMARY, Typeface.BOLD);
        t.setText(s);
        t.setGravity(Gravity.CENTER);
        t.setBackground(NxGlass.round(c, NxTheme.BG_SURFACE, NxTheme.GLASS_STROKE, 14));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private void cancelStop() {
        asking = false;
        bottom.removeAllViews();
        bottom.addView(stopRow);
        paint();
    }

    private void paint() {
        Context c = getContext();
        for (int i = 0; i <= items.size(); i++) {
            View r = i < items.size() ? items.get(i).row : stopRow;
            if (r == null) continue;
            boolean focused = pad && !asking && i == sel;
            if (i == 0 && !items.isEmpty()) {
                r.setBackground(NxGlass.heroButton(c, accent, 16));
                r.setScaleX(focused ? 1.025f : 1f);
                r.setScaleY(focused ? 1.025f : 1f);
            } else if (i == items.size()) {
                r.setBackground(focused
                        ? NxGlass.round(c, 0x44F87171, NxTheme.STATUS_DANGER, 14)
                        : NxGlass.round(c, 0x24F87171, 0x55F87171, 14));
            } else {
                r.setBackground(focused
                        ? Look.focus(c, 14)
                        : NxGlass.pillButton(c, 0x22FFFFFF, NxTheme.GLASS_STROKE, 14));
            }
        }
        if (asking && keep != null) {
            keep.setBackground(pad && askSel == 0 ? Look.focus(c, 12) : NxGlass.round(c, NxTheme.BG_SURFACE, NxTheme.GLASS_STROKE, 12));
            stopNow.setBackground(pad && askSel == 1 ? Look.focus(c, 12) : NxGlass.round(c, 0x24F87171, 0x55F87171, 12));
        }
    }

    private void reveal() {
        View r = sel < items.size() ? items.get(sel).row : null;
        if (r == null) return;
        r.post(() -> r.requestRectangleOnScreen(new Rect(0, -NxTheme.dp(getContext(), 8), r.getWidth(), r.getHeight() + NxTheme.dp(getContext(), 8)), false));
    }

    public void move(boolean up, boolean down, boolean left, boolean right) {
        boolean was = pad;
        pad = true;
        if (!was) { paint(); return; }
        if (asking) {
            int was2 = askSel;
            if (left) askSel = 0; else if (right) askSel = 1;
            if (askSel != was2) MenuFeel.move(this); else if (left || right) MenuFeel.edge(this);
            paint();
            return;
        }
        int from = sel;
        if (up && sel > 0) sel--;
        else if (down && sel < items.size()) sel++;
        else if (left && sel > 1 && sel < items.size()) sel--;
        else if (right && sel >= 1 && sel < items.size() - 1) sel++;
        if (sel != from) MenuFeel.move(this); else if (up || down || left || right) MenuFeel.edge(this);
        paint();
        reveal();
    }

    public void confirm() {
        boolean was = pad;
        pad = true;
        if (!was) { paint(); return; }
        MenuFeel.select(this);
        if (asking) {
            if (askSel == 0) cancelStop(); else if (stop.run != null) stop.run.run();
            return;
        }
        press(sel < items.size() ? items.get(sel) : stop);
    }

    public void back() {
        MenuFeel.back(this);
        if (asking) { cancelStop(); return; }
        close(null);
    }

    public void note(String s, boolean bad) {
        note.setText(s == null ? "" : s);
        note.setTextColor(bad ? NxTheme.STATUS_WARN : NxTheme.ACCENT);
        note.setVisibility(s == null ? GONE : VISIBLE);
    }

    public boolean isOpen() { return open; }

    public void at(Item it) {
        int i = items.indexOf(it);
        if (i < 0 || !open) return;
        sel = i;
        paint();
    }

    public void open(boolean withPad) {
        if (open) return;
        open = true;
        pad = withPad;
        MenuFeel.open(this);
        asking = false;
        if (stopRow != null && stopRow.getParent() == null) { bottom.removeAllViews(); bottom.addView(stopRow); }
        sel = 0;
        note(null, false);
        time.setText(played());
        NxInGameMenu.populateTelemetry(getContext(), telemetryStrip, SocTemp.celsius(), Hud.driverName());
        paint();
        scroll.scrollTo(0, 0);
        setVisibility(VISIBLE);
        if (withPad) post(() -> { if (open) requestFocusFromTouch(); });

        deck.animate().cancel();
        scrim.animate().cancel();
        deck.setAlpha(0f);
        deck.setScaleX(0.92f);
        deck.setScaleY(0.92f);
        scrim.setAlpha(0f);
        deck.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Look.OPEN_MS).setInterpolator(NxGlass.EASE_OUT).withLayer().start();
        scrim.animate().alpha(1f).setDuration(Look.OPEN_MS).setInterpolator(NxGlass.EASE_OUT).start();
    }

    public void width(int px) {
        // Centered Command Deck adapts automatically to screen bounds
        int maxW = Math.min(NxTheme.dp(getContext(), 520), Math.round(getContext().getResources().getDisplayMetrics().widthPixels * 0.88f));
        ViewGroup.LayoutParams lp = deck.getLayoutParams();
        lp.width = Math.max(NxTheme.dp(getContext(), 320), maxW);
        deck.setLayoutParams(lp);
    }

    public void close(Runnable then) {
        if (!open) { if (then != null) then.run(); return; }
        open = false;
        clearFocus();
        deck.animate().cancel();
        scrim.animate().cancel();
        scrim.animate().alpha(0f).setDuration(Look.CLOSE_MS).setInterpolator(Look.IN).start();
        deck.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f).setDuration(Look.CLOSE_MS).setInterpolator(Look.IN).withLayer().withEndAction(() -> {
            if (!open) setVisibility(GONE);
            if (then != null) then.run();
            if (onClosed != null) onClosed.run();
        }).start();
    }

    private String played() {
        long t = startedAt.getAsLong();
        if (t <= 0) return "";
        long min = (android.os.SystemClock.elapsedRealtime() - t) / 60000;
        if (min < 1) return "Только что запущена";
        if (min < 60) return "В игре " + min + " мин";
        return "В игре " + (min / 60) + " ч" + (min % 60 > 0 ? " " + (min % 60) + " мин" : "");
    }
}
