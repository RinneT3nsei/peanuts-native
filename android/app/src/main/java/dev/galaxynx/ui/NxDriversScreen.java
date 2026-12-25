package dev.galaxynx.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Dedicated Samsung Galaxy S24 Ultra (Snapdragon 8 Gen 3 · Adreno 750) GPU Driver Hub in Russian.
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
        sv.addView(body);
        addView(sv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void applyInsets(int l, int t, int r, int b) {
        int h = NxTheme.dp(getContext(), 18);
        body.setPadding(l + h, t + NxTheme.dp(getContext(), 14), r + h, b + NxTheme.dp(getContext(), 20));
    }

    public void refresh() {
        Context c = getContext();
        List<NxModels.DriverItem> drivers = host.loadDrivers();
        body.removeAllViews();

        // Hardware Hero Banner
        LinearLayout banner = new LinearLayout(c);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setBackground(NxGlass.card(c, 0xCC0E1528, NxTheme.withAlpha(NxTheme.ACCENT, 120), NxTheme.R_CARD));
        banner.setPadding(NxTheme.dp(c, 20), NxTheme.dp(c, 18), NxTheme.dp(c, 20), NxTheme.dp(c, 18));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout chipIcon = new FrameLayout(c);
        chipIcon.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 14));
        chipIcon.addView(NxIcons.view(c, NxIcons.Glyph.CHIP, NxTheme.TEXT_ON_ACCENT, 24),
                new LayoutParams(NxTheme.dp(c, 24), NxTheme.dp(c, 24), Gravity.CENTER));
        LinearLayout.LayoutParams cilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 46), NxTheme.dp(c, 46));
        cilp.rightMargin = NxTheme.dp(c, 14);
        head.addView(chipIcon, cilp);

        LinearLayout hCol = new LinearLayout(c);
        hCol.setOrientation(LinearLayout.VERTICAL);
        hCol.addView(NxTheme.label(c, "Adreno 750 · GPU Драйверы", 19f, NxTheme.TEXT_PRIMARY, 800));
        hCol.addView(NxTheme.mono(c, "Snapdragon 8 Gen 3 · libadrenotools Vulkan 1.3", 11.5f, NxTheme.ACCENT, 700));
        head.addView(hCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        banner.addView(head);

        LinearLayout ctaRow = new LinearLayout(c);
        ctaRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crlp.topMargin = NxTheme.dp(c, 16);

        LinearLayout installBtn = NxComponents.heroPlayButton(c, NxIcons.Glyph.ADD, "Установить .zip", NxTheme.ACCENT, v -> host.installDriverZip());
        installBtn.setMinimumHeight(NxTheme.dp(c, 46));
        installBtn.setPadding(NxTheme.dp(c, 18), NxTheme.dp(c, 10), NxTheme.dp(c, 20), NxTheme.dp(c, 10));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.rightMargin = NxTheme.dp(c, 10);
        ctaRow.addView(installBtn, ilp);

        ctaRow.addView(NxComponents.glassButton(c, NxIcons.Glyph.REFRESH, "Скачать онлайн", NxTheme.TEXT_PRIMARY, v -> host.downloadDriverOnline()));
        banner.addView(ctaRow, crlp);
        body.addView(banner);

        // Installed Drivers List
        body.addView(NxComponents.sectionHeader(c, "Установленные драйверы (по умолчанию для всех игр)"));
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
                "Проверяет расширения Vulkan, память и совместимость драйвера", "Запустить",
                v -> host.openReadinessCheck()));
        diag.addView(NxComponents.divider(c));
        diag.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Графический тест (Self-Test)",
                "Тест рендера Vulkan на Adreno 750 без запуска игры", "Тест",
                v -> host.openGraphicsSelftest()));
        body.addView(diag);
    }

    private View buildDriverCard(Context c, NxModels.DriverItem d) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(NxGlass.card(c,
                d.selected ? 0xCC101E33 : NxTheme.GLASS_CARD,
                d.selected ? NxTheme.withAlpha(NxTheme.ACCENT, 175) : NxTheme.GLASS_STROKE,
                NxTheme.R_TILE));
        card.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 14), NxTheme.dp(c, 14), NxTheme.dp(c, 14));

        // Radio / Active Check indicator
        FrameLayout badge = new FrameLayout(c);
        badge.setBackground(NxGlass.round(c,
                d.selected ? NxTheme.ACCENT : 0x18FFFFFF,
                d.selected ? 0 : NxTheme.GLASS_STROKE, 999));
        if (d.selected) {
            badge.addView(NxIcons.view(c, NxIcons.Glyph.CHECK, NxTheme.TEXT_ON_ACCENT, 16),
                    new LayoutParams(NxTheme.dp(c, 16), NxTheme.dp(c, 16), Gravity.CENTER));
        }
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(NxTheme.dp(c, 28), NxTheme.dp(c, 28));
        blp.rightMargin = NxTheme.dp(c, 14);
        card.addView(badge, blp);

        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(c);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = NxTheme.label(c, d.name, 15f, NxTheme.TEXT_PRIMARY, 700);
        titleRow.addView(name);
        if (d.selected) {
            TextView act = NxComponents.statusPill(c, "АКТИВЕН", NxTheme.STATUS_OK);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = NxTheme.dp(c, 8);
            titleRow.addView(act, alp);
        }
        info.addView(titleRow);

        String sub = d.system
                ? "Системный драйвер Qualcomm Adreno 750 (сток)"
                : (d.version.isEmpty() ? "Пользовательский Vulkan драйвер" : "Версия " + d.version) + (d.vendor.isEmpty() ? "" : " · " + d.vendor);
        TextView subTv = NxTheme.label(c, sub, 12.5f, NxTheme.TEXT_SECONDARY, 400);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = NxTheme.dp(c, 3);
        info.addView(subTv, slp);

        if (d.warning != null && !d.warning.isEmpty()) {
            TextView warn = NxTheme.label(c, "⚠ " + d.warning, 12f, NxTheme.STATUS_WARN, 600);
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
