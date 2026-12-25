package dev.galaxynx.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Samsung One UI 7 × Material Design 3 reusable components for GalaxyNX Ultra (S24 Ultra AMOLED).
 * Pure matte tonal hierarchy, custom M3 animated toggle switch, inset hairline dividers, zero gloss.
 */
public final class NxComponents {
    private NxComponents() {}

    /** Subtle One UI 7 section header aligned with card content. */
    public static TextView sectionHeader(Context c, String title) {
        TextView tv = NxTheme.label(c, title, 13f, NxTheme.TEXT_MUTED, 600);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 22);
        lp.bottomMargin = NxTheme.dp(c, 8);
        lp.leftMargin = NxTheme.dp(c, 16);
        tv.setLayoutParams(lp);
        return tv;
    }

    /** Samsung One UI 7 Focus Block card: matte #17191F, 22dp continuous corners, clipped edge-to-edge rows. */
    public static LinearLayout glassGroup(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, 0, NxTheme.R_CARD));
        box.setClipToOutline(true);
        box.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, NxTheme.R_CARD));
            }
        });
        return box;
    }

    /** Inset iOS / One UI hairline divider aligned cleanly beneath the text column. */
    public static View divider(Context c) {
        View d = new View(c);
        d.setBackgroundColor(NxTheme.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, NxTheme.dp(c, 0.7f)));
        lp.leftMargin = NxTheme.dp(c, 54);
        lp.rightMargin = NxTheme.dp(c, 16);
        d.setLayoutParams(lp);
        return d;
    }

    /** Soft-tinted flat M3 status badge (no harsh borders). */
    public static TextView statusPill(Context c, String text, int color) {
        TextView tv = NxTheme.mono(c, text, 11f, color, 700);
        tv.setBackground(NxGlass.round(c, NxTheme.withAlpha(color, 28), 0, 999));
        tv.setPadding(NxTheme.dp(c, 9), NxTheme.dp(c, 4), NxTheme.dp(c, 9), NxTheme.dp(c, 4));
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    /** Material 3 Filled primary action button (flat accent pill, crisp ripple). */
    public static LinearLayout heroPlayButton(Context c, NxIcons.Glyph icon, String label, int accent, View.OnClickListener onClick) {
        LinearLayout btn = new LinearLayout(c);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(NxGlass.heroButton(c, accent, 14));
        btn.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 12), NxTheme.dp(c, 16), NxTheme.dp(c, 12));
        btn.setMinimumHeight(NxTheme.dp(c, 46));
        if (icon != null) {
            ImageView iv = NxIcons.view(c, icon, NxTheme.TEXT_ON_ACCENT, 18);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 18), NxTheme.dp(c, 18));
            ilp.rightMargin = NxTheme.dp(c, 8);
            btn.addView(iv, ilp);
        }
        TextView tv = NxTheme.label(c, label, 14f, NxTheme.TEXT_ON_ACCENT, 700);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        btn.addView(tv);
        NxGlass.interactive(btn, accent);
        btn.setOnClickListener(onClick);
        return btn;
    }

    /** Material 3 Tonal secondary button (matte #222630 fill, no border noise). */
    public static LinearLayout glassButton(Context c, NxIcons.Glyph icon, String label, int tint, View.OnClickListener onClick) {
        LinearLayout btn = new LinearLayout(c);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int fill = tint == NxTheme.STATUS_DANGER ? 0x26F87171 : NxTheme.BG_SURFACE;
        btn.setBackground(NxGlass.pillButton(c, fill, 0, 14));
        btn.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 11), NxTheme.dp(c, 14), NxTheme.dp(c, 11));
        btn.setMinimumHeight(NxTheme.dp(c, 44));
        if (icon != null) {
            ImageView iv = NxIcons.view(c, icon, tint, 17);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 17), NxTheme.dp(c, 17));
            if (label != null && !label.isEmpty()) ilp.rightMargin = NxTheme.dp(c, 7);
            btn.addView(iv, ilp);
        }
        if (label != null && !label.isEmpty()) {
            TextView tv = NxTheme.label(c, label, 13.5f, tint, 600);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            btn.addView(tv);
        }
        NxGlass.interactive(btn, NxTheme.ACCENT);
        btn.setOnClickListener(onClick);
        return btn;
    }

    /** Clean flat tonal text button. */
    public static TextView outlineButton(Context c, String label, int tint, View.OnClickListener onClick) {
        TextView tv = NxTheme.label(c, label, 13.5f, tint, 600);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setBackground(NxGlass.pillButton(c, NxTheme.BG_SURFACE, 0, 14));
        tv.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 11), NxTheme.dp(c, 14), NxTheme.dp(c, 11));
        tv.setMinimumHeight(NxTheme.dp(c, 44));
        NxGlass.interactive(tv, tint == NxTheme.TEXT_SECONDARY ? NxTheme.ACCENT : tint);
        tv.setOnClickListener(onClick);
        return tv;
    }

    /** Balanced 50/50 horizontal button row — never overflows on narrow portrait screens. */
    public static LinearLayout rowPair(Context c, View left, View right) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = NxTheme.dp(c, 10);
        row.addView(right, rlp);
        return row;
    }

    /** Clean flat tonal icon button (no borders, pure M3 icon button). */
    public static FrameLayout iconCircle(Context c, NxIcons.Glyph icon, int tint, String desc, View.OnClickListener onClick) {
        FrameLayout f = new FrameLayout(c);
        int sz = NxTheme.dp(c, 42);
        f.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        f.setBackground(NxGlass.pillButton(c, NxTheme.BG_SURFACE, 0, 14));
        f.setContentDescription(desc);
        ImageView iv = NxIcons.view(c, icon, tint, 19);
        f.addView(iv, new FrameLayout.LayoutParams(NxTheme.dp(c, 19), NxTheme.dp(c, 19), Gravity.CENTER));
        NxGlass.interactive(f, NxTheme.ACCENT);
        f.setOnClickListener(onClick);
        return f;
    }

    /**
     * Flagship Samsung One UI 7 / Apple iOS Settings List Row:
     * <ul>
     *   <li>Completely transparent background with native Material ripple — ZERO boxed-in rows inside cards!</li>
     *   <li>Clean 22dp monochrome icon on the left (no heavy box container).</li>
     *   <li>Full-width title + subtitle; long values appear as clean One UI blue text under the title.</li>
     *   <li>Short values appear as clean right-aligned plain text + subtle chevron › (zero pill clutter!).</li>
     * </ul>
     */
    public static LinearLayout actionRow(Context c, NxIcons.Glyph icon, String title, String subtitle, String value, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 14), NxTheme.dp(c, 16), NxTheme.dp(c, 14));
        row.setMinimumHeight(NxTheme.dp(c, 56));
        row.setBackground(NxGlass.pillButton(c, 0, 0, 0));

        if (icon != null) {
            ImageView iv = NxIcons.view(c, icon, NxTheme.TEXT_SECONDARY, 21);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 22), NxTheme.dp(c, 22));
            ilp.rightMargin = NxTheme.dp(c, 16);
            row.addView(iv, ilp);
        }

        boolean hasVal = value != null && !value.isEmpty();
        boolean rightText = hasVal && value.length() <= 14;

        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);

        TextView t = NxTheme.label(c, title, 15.5f, NxTheme.TEXT_PRIMARY, 500);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(t);

        if (hasVal && !rightText) {
            TextView valLine = NxTheme.label(c, value, 13f, NxTheme.ACCENT, 500);
            valLine.setMaxLines(2);
            valLine.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams vllp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vllp.topMargin = NxTheme.dp(c, 3);
            mid.addView(valLine, vllp);
        }

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = NxTheme.label(c, subtitle, 12.5f, NxTheme.TEXT_SECONDARY, 400);
            sub.setMaxLines(2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = NxTheme.dp(c, 3);
            mid.addView(sub, slp);
        }
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (rightText) {
            int valColor = "Готово".equals(value) ? NxTheme.STATUS_OK
                    : ("Выбрать".equals(value) || "Поиск".equals(value) || "Открыть".equals(value)
                    || "Запуск".equals(value) || "Тест".equals(value) || "Отправить".equals(value)
                    || "Собрать".equals(value) || "Бэкап".equals(value))
                    ? NxTheme.ACCENT : NxTheme.TEXT_SECONDARY;
            TextView val = NxTheme.label(c, value, 13.5f, valColor, 500);
            val.setSingleLine(true);
            val.setMaxWidth(NxTheme.dp(c, 112));
            val.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.leftMargin = NxTheme.dp(c, 12);
            row.addView(val, vlp);
        }

        if (onClick != null) {
            TextView chev = NxTheme.label(c, "›", 19f, NxTheme.TEXT_MUTED, 400);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.leftMargin = NxTheme.dp(c, 8);
            row.addView(chev, clp);
            NxGlass.listRowInteractive(row);
            row.setOnClickListener(onClick);
        }
        return row;
    }

    /** Clean One UI 7 / Material 3 switch row with custom animated NxSwitch. */
    public static LinearLayout switchRow(Context c, NxIcons.Glyph icon, String title, String subtitle, boolean checked, java.util.function.Consumer<Boolean> onToggle) {
        LinearLayout row = actionRow(c, icon, title, subtitle, null, null);
        NxSwitch sw = new NxSwitch(c, checked);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(NxTheme.dp(c, 48), NxTheme.dp(c, 28));
        slp.leftMargin = NxTheme.dp(c, 12);
        row.addView(sw, slp);
        NxGlass.listRowInteractive(row);
        row.setOnClickListener(v -> {
            boolean next = !sw.isChecked();
            sw.setChecked(next, true);
            if (onToggle != null) onToggle.accept(next);
        });
        return row;
    }

    /** Horizontal scrollable filter / tab chip bar (clean flat M3 tonal chips). */
    public static LinearLayout chipBar(Context c, String[] labels, int selectedIndex, int accent, java.util.function.IntConsumer onPick) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean active = i == selectedIndex;
            TextView chip = NxTheme.label(c, labels[i], 13f, active ? NxTheme.TEXT_ON_ACCENT : NxTheme.TEXT_SECONDARY, active ? 700 : 500);
            chip.setSingleLine(true);
            chip.setBackground(active
                    ? NxGlass.heroButton(c, accent, 999)
                    : NxGlass.pillButton(c, NxTheme.BG_ELEVATED, 0, 999));
            chip.setPadding(NxTheme.dp(c, 15), NxTheme.dp(c, 8), NxTheme.dp(c, 15), NxTheme.dp(c, 8));
            NxGlass.interactive(chip, accent);
            chip.setOnClickListener(v -> { if (onPick != null) onPick.accept(idx); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = NxTheme.dp(c, 8);
            bar.addView(chip, lp);
        }
        return bar;
    }

    /**
     * Custom sleek Samsung One UI 7 / Material Design 3 animated toggle switch.
     * Replaces legacy unstyled OEM android.widget.Switch.
     */
    public static final class NxSwitch extends View {
        private boolean checked;
        private float pos;
        private ValueAnimator anim;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();

        public NxSwitch(Context c, boolean initial) {
            super(c);
            this.checked = initial;
            this.pos = initial ? 1f : 0f;
            setClickable(false);
            setFocusable(false);
        }

        public boolean isChecked() { return checked; }

        public void setChecked(boolean value, boolean animate) {
            if (checked == value) return;
            checked = value;
            if (anim != null) anim.cancel();
            if (!animate) {
                pos = checked ? 1f : 0f;
                invalidate();
                return;
            }
            anim = ValueAnimator.ofFloat(pos, checked ? 1f : 0f);
            anim.setDuration(165L);
            anim.setInterpolator(NxGlass.EASE_OUT);
            anim.addUpdateListener(a -> {
                pos = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float r = h * 0.5f;
            trackRect.set(0f, 0f, w, h);
            trackPaint.setColor(NxTheme.blend(0xFF343946, NxTheme.ACCENT, pos));
            canvas.drawRoundRect(trackRect, r, r, trackPaint);

            float pad = h * 0.14f;
            float thumbR = (h - pad * 2f) * 0.5f;
            float cx = pad + thumbR + pos * (w - (pad + thumbR) * 2f);
            thumbPaint.setColor(NxTheme.blend(0xFFD8DEE9, 0xFFFFFFFF, pos));
            canvas.drawCircle(cx, h * 0.5f, thumbR, thumbPaint);
        }
    }

    /** Clean circular progress ring for the Shader Compiler. */
    public static final class ProgressRingView extends View {
        private float progress = 0f;
        private int accent = NxTheme.ACCENT;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        public ProgressRingView(Context c) {
            super(c);
            track.setStyle(Paint.Style.STROKE);
            track.setColor(0xFF262B36);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
        }

        public void setProgress(float fraction, int accentColor) {
            progress = Math.max(0f, Math.min(1f, fraction));
            accent = accentColor;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float sw = Math.max(7f, Math.min(w, h) * 0.085f);
            float pad = sw * 0.8f;
            oval.set(pad, pad, w - pad, h - pad);
            track.setStrokeWidth(sw);
            c.drawArc(oval, 0f, 360f, false, track);
            if (progress > 0.001f) {
                arc.setStrokeWidth(sw);
                arc.setColor(accent);
                c.drawArc(oval, -90f, 360f * progress, false, arc);
            }
        }
    }
}
