package dev.galaxynx.ui;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Clean Zero-Overlap Samsung Galaxy S24 Ultra (Adreno 750) GPU Driver Hub.
 */
public final class NxDriversScreen extends FrameLayout {
    private final NxHostActions host;
    private final LinearLayout body;

    public NxDriversScreen(Context c, NxHostActions host) {
        super(c);
        this.host = host;
        setBackgroundColor(NxTheme.BG_VOID);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void applyInsets(int l, int t, int r, int b) {
        int h = NxTheme.dp(getContext(), 16);
        body.setPadding(l + h, t + NxTheme.dp(getContext(), 12), r + h, b + NxTheme.dp(getContext(), 20));
    }

    public void refresh() {
        Context c = getContext();
        List<NxModels.DriverItem> drivers = host.loadDrivers();
        body.removeAllViews();

        // Hardware Banner Card
        LinearLayout banner = new LinearLayout(c);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setBackground(NxGlass.card(c, 0xFF0E1629, NxTheme.withAlpha(NxTheme.ACCENT, 110), 20));
        banner.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 16), NxTheme.dp(c, 16), NxTheme.dp(c, 16));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout chipIcon = new FrameLayout(c);
        chipIcon.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 13));
        chipIcon.addView(NxIcons.view(c, NxIcons.Glyph.CHIP, NxTheme.TEXT_ON_ACCENT, 22),
                new LayoutParams(NxTheme.dp(c, 22), NxTheme.dp(c, 22), Gravity.CENTER));
        LinearLayout.LayoutParams cilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 42), NxTheme.dp(c, 42));
        cilp.rightMargin = NxTheme.dp(c, 12);
        head.addView(chipIcon, cilp);

        LinearLayout hCol = new LinearLayout(c);
        hCol.setOrientation(LinearLayout.VERTICAL);
        TextView hTitle = NxTheme.label(c, "Adreno 750 · Драйверы", 18.5f, NxTheme.TEXT_PRIMARY, 800);
        hTitle.setSingleLine(true);
        hTitle.setEllipsize(TextUtils.TruncateAt.END);
        TextView hSub = NxTheme.mono(c, "Snapdragon 8 Gen 3 · Vulkan 1.3", 11.5f, NxTheme.ACCENT, 700);
        hSub.setSingleLine(true);
        hSub.setEllipsize(TextUtils.TruncateAt.END);
        hCol.addView(hTitle);
        hCol.addView(hSub);
        head.addView(hCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        banner.addView(head);

        // Balanced 50/50 CTA pair — NEVER overflows!
        LinearLayout installBtn = NxComponents.heroPlayButton(c, NxIcons.Glyph.ADD, "Из .zip", NxTheme.ACCENT, v -> host.installDriverZip());
        LinearLayout fetchBtn = NxComponents.glassButton(c, NxIcons.Glyph.REFRESH, "Скачать", NxTheme.TEXT_PRIMARY, v -> host.downloadDriverOnline());
        LinearLayout ctaRow = NxComponents.rowPair(c, installBtn, fetchBtn);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crlp.topMargin = NxTheme.dp(c, 14);
        banner.addView(ctaRow, crlp);
        body.addView(banner);

        // Installed Drivers List
        body.addView(NxComponents.sectionHeader(c, "Установленные драйверы"));
        for (int i = 0; i < drivers.size(); i++) {
            NxModels.DriverItem d = drivers.get(i);
            View card = buildDriverCard(c, d);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) dlp.topMargin = NxTheme.dp(c, 10);
            body.addView(card, dlp);
        }

        // Diagnostics & Verification
        body.addView(NxComponents.sectionHeader(c, "Диагностика Vulkan"));
        LinearLayout diag = NxComponents.glassGroup(c);
        diag.addView(NxComponents.actionRow(c, NxIcons.Glyph.SHIELD, "Проверка готовности (Readiness)",
                "Расширения Vulkan, память и совместимость драйвера", "Запуск",
                v -> host.openReadinessCheck()));
        diag.addView(NxComponents.divider(c));
        diag.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Графический тест (Self-Test)",
                "Проверка рендера на Adreno 750 без запуска игры", "Тест",
                v -> host.openGraphicsSelftest()));
        body.addView(diag);
    }

    private View buildDriverCard(Context c, NxModels.DriverItem d) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(NxGlass.card(c,
                d.selected ? 0xFF101D32 : NxTheme.BG_ELEVATED,
                d.selected ? NxTheme.withAlpha(NxTheme.ACCENT, 170) : NxTheme.GLASS_STROKE,
                16));
        card.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 13), NxTheme.dp(c, 12), NxTheme.dp(c, 13));

        // Active radio check
        FrameLayout badge = new FrameLayout(c);
        badge.setBackground(NxGlass.round(c,
                d.selected ? NxTheme.ACCENT : 0x18FFFFFF,
                d.selected ? 0 : NxTheme.GLASS_STROKE, 999));
        if (d.selected) {
            badge.addView(NxIcons.view(c, NxIcons.Glyph.CHECK, NxTheme.TEXT_ON_ACCENT, 15),
                    new LayoutParams(NxTheme.dp(c, 15), NxTheme.dp(c, 15), Gravity.CENTER));
        }
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(NxTheme.dp(c, 26), NxTheme.dp(c, 26));
        blp.rightMargin = NxTheme.dp(c, 12);
        card.addView(badge, blp);

        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);

        // Full-width Driver Name (never crowded by side badge!)
        TextView name = NxTheme.label(c, d.name, 15f, NxTheme.TEXT_PRIMARY, 700);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(name);

        // Metadata line + Active badge cleanly below name
        LinearLayout metaRow = new LinearLayout(c);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        if (d.selected) {
            TextView act = NxComponents.statusPill(c, "АКТИВЕН", NxTheme.STATUS_OK);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.rightMargin = NxTheme.dp(c, 8);
            metaRow.addView(act, alp);
        }
        String sub = d.system
                ? "Системный Qualcomm (сток)"
                : (d.version.isEmpty() ? "Vulkan драйвер" : "v" + d.version) + (d.vendor.isEmpty() ? "" : " · " + d.vendor);
        TextView subTv = NxTheme.label(c, sub, 12f, NxTheme.TEXT_SECONDARY, 500);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        metaRow.addView(subTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ml.topMargin = NxTheme.dp(c, 5);
        info.addView(metaRow, ml);

        if (d.warning != null && !d.warning.isEmpty()) {
            TextView warn = NxTheme.label(c, "⚠ " + d.warning, 12f, NxTheme.STATUS_WARN, 600);
            warn.setMaxLines(2);
            warn.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.topMargin = NxTheme.dp(c, 5);
            info.addView(warn, wlp);
        }
        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!d.system) {
            FrameLayout del = NxComponents.iconCircle(c, NxIcons.Glyph.TRASH, NxTheme.STATUS_DANGER, "Удалить драйвер",
                    v -> host.removeDriver(d, this::refresh));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(NxTheme.dp(c, 38), NxTheme.dp(c, 38));
            dlp.leftMargin = NxTheme.dp(c, 8);
            card.addView(del, dlp);
        }

        NxGlass.interactive(card, NxTheme.ACCENT);
        card.setOnClickListener(v -> host.selectGlobalDriver(d, this::refresh));
        return card;
    }
}
