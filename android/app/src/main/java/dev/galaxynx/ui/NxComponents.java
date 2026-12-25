package dev.galaxynx.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Reusable Console Hero UI widgets for GalaxyNX Ultra (Russian-first, S24 Ultra AMOLED).
 */
public final class NxComponents {
    private NxComponents() {}

    public static TextView sectionHeader(Context c, String title) {
        TextView tv = NxTheme.label(c, title.toUpperCase(java.util.Locale.ROOT), 11.5f, NxTheme.TEXT_MUTED, 700);
        tv.setLetterSpacing(0.10f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 18);
        lp.bottomMargin = NxTheme.dp(c, 8);
        lp.leftMargin = NxTheme.dp(c, 4);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static LinearLayout glassGroup(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(NxGlass.card(c, NxTheme.R_CARD));
        int p = NxTheme.dp(c, 6);
        box.setPadding(p, p, p, p);
        return box;
    }

    public static View divider(Context c) {
        View d = new View(c);
        d.setBackgroundColor(0x18FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, NxTheme.dp(c, 0.8f)));
        lp.leftMargin = NxTheme.dp(c, 14);
        lp.rightMargin = NxTheme.dp(c, 14);
        d.setLayoutParams(lp);
        return d;
    }

    public static TextView statusPill(Context c, String text, int color) {
        TextView tv = NxTheme.mono(c, text, 11.5f, color, 700);
        tv.setBackground(NxGlass.round(c, NxTheme.withAlpha(color, 34), NxTheme.withAlpha(color, 95), 999));
        tv.setPadding(NxTheme.dp(c, 10), NxTheme.dp(c, 5), NxTheme.dp(c, 10), NxTheme.dp(c, 5));
        tv.setSingleLine(true);
        return tv;
    }

    /** Primary glowing Console Hero button ("▶ ИГРАТЬ" / "⚡ СОБРАТЬ"). */
    public static LinearLayout heroPlayButton(Context c, NxIcons.Glyph icon, String label, int accent, View.OnClickListener onClick) {
        LinearLayout btn = new LinearLayout(c);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(NxGlass.heroButton(c, accent, 999));
        btn.setPadding(NxTheme.dp(c, 26), NxTheme.dp(c, 15), NxTheme.dp(c, 28), NxTheme.dp(c, 15));
        btn.setMinimumHeight(NxTheme.dp(c, 54));
        if (icon != null) {
            ImageView iv = NxIcons.view(c, icon, NxTheme.TEXT_ON_ACCENT, 20);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 20), NxTheme.dp(c, 20));
            ilp.rightMargin = NxTheme.dp(c, 10);
            btn.addView(iv, ilp);
        }
        TextView tv = NxTheme.label(c, label, 15.5f, NxTheme.TEXT_ON_ACCENT, 800);
        tv.setLetterSpacing(0.04f);
        tv.setSingleLine(true);
        btn.addView(tv);
        NxGlass.interactive(btn, accent);
        btn.setOnClickListener(onClick);
        return btn;
    }

    /** Secondary frosted-glass pill button. */
    public static LinearLayout glassButton(Context c, NxIcons.Glyph icon, String label, int tint, View.OnClickListener onClick) {
        LinearLayout btn = new LinearLayout(c);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int fill = tint == NxTheme.STATUS_DANGER ? 0x33F87171 : NxTheme.GLASS_PILL;
        int stroke = tint == NxTheme.STATUS_DANGER ? 0x66F87171 : NxTheme.GLASS_STROKE;
        btn.setBackground(NxGlass.pillButton(c, fill, stroke, 999));
        btn.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 12), NxTheme.dp(c, 18), NxTheme.dp(c, 12));
        btn.setMinimumHeight(NxTheme.dp(c, 48));
        if (icon != null) {
            ImageView iv = NxIcons.view(c, icon, tint, 18);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 18), NxTheme.dp(c, 18));
            if (label != null && !label.isEmpty()) ilp.rightMargin = NxTheme.dp(c, 8);
            btn.addView(iv, ilp);
        }
        if (label != null && !label.isEmpty()) {
            TextView tv = NxTheme.label(c, label, 13.5f, tint, 700);
            tv.setSingleLine(true);
            btn.addView(tv);
        }
        NxGlass.interactive(btn, NxTheme.ACCENT);
        btn.setOnClickListener(onClick);
        return btn;
    }

    /** Clean frosted outline pill text button. */
    public static TextView outlineButton(Context c, String label, int tint, View.OnClickListener onClick) {
        TextView tv = NxTheme.label(c, label, 13f, tint, 700);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setBackground(NxGlass.pillButton(c, NxTheme.GLASS_PILL, NxTheme.GLASS_STROKE, 999));
        tv.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 11), NxTheme.dp(c, 16), NxTheme.dp(c, 11));
        tv.setMinimumHeight(NxTheme.dp(c, 44));
        NxGlass.interactive(tv, tint == NxTheme.TEXT_SECONDARY ? NxTheme.ACCENT : tint);
        tv.setOnClickListener(onClick);
        return tv;
    }

    /** Square/circular glass icon button. */
    public static FrameLayout iconCircle(Context c, NxIcons.Glyph icon, int tint, String desc, View.OnClickListener onClick) {
        FrameLayout f = new FrameLayout(c);
        int sz = NxTheme.dp(c, 44);
        f.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        f.setBackground(NxGlass.pillButton(c, NxTheme.GLASS_PILL, NxTheme.GLASS_STROKE, 999));
        f.setContentDescription(desc);
        ImageView iv = NxIcons.view(c, icon, tint, 20);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(NxTheme.dp(c, 20), NxTheme.dp(c, 20), Gravity.CENTER);
        f.addView(iv, lp);
        NxGlass.interactive(f, NxTheme.ACCENT);
        f.setOnClickListener(onClick);
        return f;
    }

    /** Clean setting action row with icon, title, subtitle, value badge. */
    public static LinearLayout actionRow(Context c, NxIcons.Glyph icon, String title, String subtitle, String value, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 13), NxTheme.dp(c, 14), NxTheme.dp(c, 13));
        row.setBackground(NxGlass.pillButton(c, 0x00000000, 0, 14));
        if (icon != null) {
            FrameLayout icWrap = new FrameLayout(c);
            icWrap.setBackground(NxGlass.round(c, 0x1A38BDF8, 0, 11));
            int bsz = NxTheme.dp(c, 36);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(bsz, bsz);
            ilp.rightMargin = NxTheme.dp(c, 13);
            icWrap.addView(NxIcons.view(c, icon, NxTheme.ACCENT, 18), new FrameLayout.LayoutParams(NxTheme.dp(c, 18), NxTheme.dp(c, 18), Gravity.CENTER));
            row.addView(icWrap, ilp);
        }
        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView t = NxTheme.label(c, title, 14.5f, NxTheme.TEXT_PRIMARY, 600);
        t.setMaxLines(2);
        mid.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = NxTheme.label(c, subtitle, 12f, NxTheme.TEXT_SECONDARY, 400);
            sub.setMaxLines(2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = NxTheme.dp(c, 3);
            mid.addView(sub, slp);
        }
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && !value.isEmpty()) {
            TextView val = NxTheme.mono(c, value, 12.5f, NxTheme.ACCENT, 700);
            val.setPadding(NxTheme.dp(c, 10), NxTheme.dp(c, 5), NxTheme.dp(c, 10), NxTheme.dp(c, 5));
            val.setBackground(NxGlass.round(c, 0x1E38BDF8, 0x3A38BDF8, 10));
            val.setSingleLine(true);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.leftMargin = NxTheme.dp(c, 10);
            row.addView(val, vlp);
        }
        if (onClick != null) {
            NxGlass.interactive(row, NxTheme.ACCENT);
            row.setOnClickListener(onClick);
        }
        return row;
    }

    /** Clean setting toggle switch row. */
    public static LinearLayout switchRow(Context c, NxIcons.Glyph icon, String title, String subtitle, boolean checked, java.util.function.Consumer<Boolean> onToggle) {
        LinearLayout row = actionRow(c, icon, title, subtitle, null, null);
        Switch sw = new Switch(c);
        sw.setChecked(checked);
        sw.setClickable(false);
        sw.setFocusable(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = NxTheme.dp(c, 10);
        row.addView(sw, slp);
        NxGlass.interactive(row, NxTheme.ACCENT);
        row.setOnClickListener(v -> {
            boolean next = !sw.isChecked();
            sw.setChecked(next);
            if (onToggle != null) onToggle.accept(next);
        });
        return row;
    }

    /** Horizontal wrap/scroll chip selector row. */
    public static LinearLayout chipBar(Context c, String[] labels, int selectedIndex, int accent, java.util.function.IntConsumer onPick) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean active = i == selectedIndex;
            TextView chip = NxTheme.label(c, labels[i], 12.5f, active ? NxTheme.TEXT_ON_ACCENT : NxTheme.TEXT_PRIMARY, active ? 800 : 600);
            chip.setSingleLine(true);
            chip.setBackground(active
                    ? NxGlass.heroButton(c, accent, 999)
                    : NxGlass.pillButton(c, 0x1AFFFFFF, NxTheme.GLASS_STROKE, 999));
            chip.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 8), NxTheme.dp(c, 14), NxTheme.dp(c, 8));
            NxGlass.interactive(chip, accent);
            chip.setOnClickListener(v -> { if (onPick != null) onPick.accept(idx); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = NxTheme.dp(c, 8);
            bar.addView(chip, lp);
        }
        return bar;
    }

    /** Animated luminous circular progress ring for the Shader Compiler Command Center. */
    public static final class ProgressRingView extends View {
        private float progress = 0f;
        private int accent = NxTheme.ACCENT;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        public ProgressRingView(Context c) {
            super(c);
            track.setStyle(Paint.Style.STROKE);
            track.setColor(0x1EFFFFFF);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
            glow.setStyle(Paint.Style.STROKE);
            glow.setStrokeCap(Paint.Cap.ROUND);
        }

        public void setProgress(float fraction, int accentColor) {
            progress = Math.max(0f, Math.min(1f, fraction));
            accent = accentColor;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float sw = Math.max(8f, Math.min(w, h) * 0.075f);
            float pad = sw * 1.15f;
            oval.set(pad, pad, w - pad, h - pad);
            track.setStrokeWidth(sw);
            c.drawArc(oval, 0f, 360f, false, track);
            if (progress > 0.001f) {
                float sweep = 360f * progress;
                glow.setStrokeWidth(sw * 1.9f);
                glow.setColor(NxTheme.withAlpha(accent, 42));
                c.drawArc(oval, -90f, sweep, false, glow);
                arc.setStrokeWidth(sw);
                arc.setShader(new SweepGradient(w * 0.5f, h * 0.5f,
                        new int[] {accent, NxTheme.companionOf(accent), accent}, null));
                c.drawArc(oval, -90f, sweep, false, arc);
            }
        }
    }
}
