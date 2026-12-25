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
 * 4-Step First-Run Onboarding Wizard for GalaxyNX Ultra (Obsidian AMOLED + Electric Ice):
 * <ol>
 *   <li>Доступ ко всем файлам (All files access)</li>
 *   <li>Ключи консоли (prod.keys)</li>
 *   <li>Прошивка (Firmware folder or .zip)</li>
 *   <li>Папка с играми (+ необязательная папка обновлений и DLC)</li>
 * </ol>
 */
public final class NxSetupOverlay extends FrameLayout {
    private static final String[] STEP_TITLES = {"1 · Файлы", "2 · Ключи", "3 · Прошивка", "4 · Игры"};

    private final NxHostActions host;
    private final Runnable onCompleted;
    private final boolean manualReopen;

    private final LinearLayout rootCol;
    private final LinearLayout stepperRow;
    private final LinearLayout cardHost;

    private int step = 0; // 0=Access, 1=Keys, 2=Firmware, 3=Games
    private boolean prevAccess, prevKeys, prevFonts;
    private boolean initialized;

    public NxSetupOverlay(Context c, NxHostActions host, boolean manualReopen, Runnable onCompleted) {
        super(c);
        this.host = host;
        this.manualReopen = manualReopen;
        this.onCompleted = onCompleted;

        setBackgroundColor(0xFA05060A);
        setClickable(true);
        setFocusable(true);

        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);

        rootCol = new LinearLayout(c);
        rootCol.setOrientation(LinearLayout.VERTICAL);
        rootCol.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(rootCol, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header emblem + title
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout emblem = new FrameLayout(c);
        emblem.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 20));
        emblem.addView(NxIcons.view(c, NxIcons.Glyph.CHIP, NxTheme.TEXT_ON_ACCENT, 30),
                new LayoutParams(NxTheme.dp(c, 30), NxTheme.dp(c, 30), Gravity.CENTER));
        header.addView(emblem, new LinearLayout.LayoutParams(NxTheme.dp(c, 60), NxTheme.dp(c, 60)));

        TextView brand = NxTheme.label(c, "GALAXYNX ULTRA", 18f, NxTheme.TEXT_PRIMARY, 800);
        brand.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = NxTheme.dp(c, 12);
        header.addView(brand, blp);

        TextView sub = NxTheme.mono(c, "НАСТРОЙКА · SAMSUNG GALAXY S24 ULTRA", 10.5f, NxTheme.ACCENT, 700);
        sub.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = NxTheme.dp(c, 4);
        header.addView(sub, slp);

        rootCol.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4-step progress strip
        stepperRow = new LinearLayout(c);
        stepperRow.setOrientation(LinearLayout.HORIZONTAL);
        stepperRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = NxTheme.dp(c, 20);
        stlp.bottomMargin = NxTheme.dp(c, 16);
        rootCol.addView(stepperRow, stlp);

        // Main step card host
        cardHost = new LinearLayout(c);
        cardHost.setOrientation(LinearLayout.VERTICAL);
        rootCol.addView(cardHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refresh();
    }

    public void applyInsets(int l, int t, int r, int b) {
        Context c = getContext();
        int h = NxTheme.dp(c, 20);
        rootCol.setPadding(l + h, t + NxTheme.dp(c, 22), r + h, b + NxTheme.dp(c, 28));
    }

    public void refresh() {
        NxModels.SetupSnapshot st = host.loadSetupState();

        if (!initialized) {
            initialized = true;
            if (!manualReopen) {
                if (!st.hasAccess) step = 0;
                else if (!st.hasKeys) step = 1;
                else if (!st.hasFonts) step = 2;
                else step = 3;
            } else {
                step = 0;
            }
        } else {
            // Smooth auto-advance when user completes the current step
            if (step == 0 && !prevAccess && st.hasAccess) step = 1;
            else if (step == 1 && !prevKeys && st.hasKeys) step = 2;
            else if (step == 2 && !prevFonts && st.hasFonts) step = 3;
        }
        prevAccess = st.hasAccess;
        prevKeys = st.hasKeys;
        prevFonts = st.hasFonts;

        renderStepper(st);
        renderStepCard(st);
    }

    private void renderStepper(NxModels.SetupSnapshot st) {
        Context c = getContext();
        stepperRow.removeAllViews();
        boolean[] done = {st.hasAccess, st.hasKeys, st.hasFonts, !st.gameDirs.isEmpty()};

        for (int i = 0; i < STEP_TITLES.length; i++) {
            final int idx = i;
            boolean active = i == step;
            boolean ok = done[i];
            int fg = active ? NxTheme.TEXT_PRIMARY : ok ? NxTheme.STATUS_OK : NxTheme.TEXT_MUTED;
            int bg = active ? NxTheme.withAlpha(NxTheme.ACCENT, 40)
                    : ok ? NxTheme.withAlpha(NxTheme.STATUS_OK, 26) : NxTheme.GLASS_PILL;
            int stroke = active ? NxTheme.ACCENT
                    : ok ? NxTheme.withAlpha(NxTheme.STATUS_OK, 120) : NxTheme.GLASS_STROKE;

            TextView pill = NxTheme.label(c, (ok ? "✓ " : "") + STEP_TITLES[i], 10.5f, fg, active ? 800 : 700);
            pill.setSingleLine(true);
            pill.setGravity(Gravity.CENTER);
            pill.setBackground(NxGlass.round(c, bg, stroke, 999));
            pill.setPadding(NxTheme.dp(c, 8), NxTheme.dp(c, 7), NxTheme.dp(c, 8), NxTheme.dp(c, 7));
            NxGlass.interactive(pill, active ? NxTheme.ACCENT : NxTheme.STATUS_OK);
            pill.setOnClickListener(v -> {
                step = idx;
                renderStepper(host.loadSetupState());
                renderStepCard(host.loadSetupState());
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = NxTheme.dp(c, 6);
            stepperRow.addView(pill, lp);
        }
    }

    private void renderStepCard(NxModels.SetupSnapshot st) {
        Context c = getContext();
        cardHost.removeAllViews();

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(NxGlass.card(c, 26));
        card.setPadding(NxTheme.dp(c, 22), NxTheme.dp(c, 24), NxTheme.dp(c, 22), NxTheme.dp(c, 22));

        if (step == 0) buildAccessStep(c, card, st);
        else if (step == 1) buildKeysStep(c, card, st);
        else if (step == 2) buildFirmwareStep(c, card, st);
        else buildGamesStep(c, card, st);

        cardHost.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Footer row (Back / Close)
        LinearLayout footer = new LinearLayout(c);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = NxTheme.dp(c, 14);

        if (step > 0) {
            TextView back = NxComponents.outlineButton(c, "← Назад", NxTheme.TEXT_SECONDARY, v -> {
                step--;
                refresh();
            });
            footer.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        View spacer = new View(c);
        footer.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        if (manualReopen) {
            TextView close = NxComponents.outlineButton(c, "Закрыть", NxTheme.TEXT_SECONDARY, v -> {
                if (onCompleted != null) onCompleted.run();
            });
            footer.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        cardHost.addView(footer, flp);
    }

    // ---- Step 1: All files access ----

    private void buildAccessStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Шаг 1 из 4", "Доступ ко всем файлам",
                "Нужен для чтения ваших папок с играми (.nsp, .xci, .nsz, .nup), обновлений, DLC и кэша шейдеров напрямую с памяти телефона.");

        if (st.hasAccess) {
            addStatusBox(c, card, "✓ Доступ ко всем файлам разрешён", NxTheme.STATUS_OK);
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "ДАЛЕЕ К КЛЮЧАМ", NxTheme.STATUS_OK, v -> {
                step = 1;
                refresh();
            });
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.SHIELD, "РАЗРЕШИТЬ ДОСТУП", NxTheme.ACCENT, v -> host.openAllFilesAccess());
            addSecondaryAction(c, card, "Пропустить пока", v -> {
                step = 1;
                refresh();
            });
        }
    }

    // ---- Step 2: prod.keys ----

    private void buildKeysStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Шаг 2 из 4", "Ключи консоли (prod.keys)",
                "Укажите файл prod.keys с вашей консоли. Он используется для расшифровки NSP / XCI / NSZ и извлечения шрифтов прошивки.");

        if (st.keysRejected) {
            addStatusBox(c, card, "Выбранный файл не является корректным prod.keys. Выберите другой файл.", NxTheme.STATUS_DANGER);
        }

        if (st.hasKeys) {
            addStatusBox(c, card, "✓ Ключи prod.keys загружены и проверены", NxTheme.STATUS_OK);
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "ДАЛЕЕ К ПРОШИВКЕ", NxTheme.STATUS_OK, v -> {
                step = 2;
                refresh();
            });
            addSecondaryAction(c, card, "Выбрать другой файл prod.keys", v -> host.pickProdKeys());
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.SHIELD, "ВЫБРАТЬ PROD.KEYS", NxTheme.ACCENT, v -> host.pickProdKeys());
            addSecondaryAction(c, card, "Позже", v -> {
                step = 2;
                refresh();
            });
        }
    }

    // ---- Step 3: Firmware ----

    private void buildFirmwareStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Шаг 3 из 4", "Прошивка (Firmware)",
                "Выберите папку с файлами прошивки или архив firmware.zip (версия должна совпадать с prod.keys). Из неё извлекаются системные шрифты игр.");

        if (st.firmwareBusy) {
            addStatusBox(c, card, st.firmwareState.isEmpty() ? "Чтение прошивки…" : st.firmwareState, NxTheme.ACCENT);
        } else if (st.hasFonts) {
            addStatusBox(c, card, "✓ Прошивка и системные шрифты установлены", NxTheme.STATUS_OK);
        } else if (!st.firmwareState.isEmpty()) {
            addStatusBox(c, card, st.firmwareState, NxTheme.STATUS_WARN);
        }

        if (st.hasFonts) {
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "ДАЛЕЕ К ПАПКЕ ИГР", NxTheme.STATUS_OK, v -> {
                step = 3;
                refresh();
            });
            addSecondaryAction(c, card, "Выбрать другую прошивку", v -> host.pickFirmwareFolder());
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.LIBRARY, "ВЫБРАТЬ ПРОШИВКУ", NxTheme.ACCENT, v -> host.pickFirmwareFolder());
            addSecondaryAction(c, card, "Позже", v -> {
                step = 3;
                refresh();
            });
        }
    }

    // ---- Step 4: Game folders (+ Updates/DLC) ----

    private void buildGamesStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Шаг 4 из 4", "Папка с играми",
                "Выберите папку, где лежат ваши .nsp, .xci, .nsz, .xcz, .nup или дампы игр. Все игры внутри определятся автоматически, а обновления и DLC привяжутся по Title ID.");

        if (!st.gameDirs.isEmpty()) {
            addFolderChips(c, card, "Папки с играми:", st.gameDirs, NxTheme.STATUS_OK);
        }
        if (!st.addonDirs.isEmpty()) {
            addFolderChips(c, card, "Папки обновлений и DLC:", st.addonDirs, NxTheme.ACCENT);
        }

        if (st.gameDirs.isEmpty()) {
            addPrimaryCta(c, card, NxIcons.Glyph.ADD, "ВЫБРАТЬ ПАПКУ С ИГРАМИ", NxTheme.ACCENT, v -> host.pickGamesFolder());
            addSecondaryAction(c, card, "Добавить папку обновлений / DLC", v -> host.pickAddonsFolder());
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "ЗАВЕРШИТЬ И СКАНИРОВАТЬ", NxTheme.STATUS_OK, v -> {
                host.finishSetup();
                if (onCompleted != null) onCompleted.run();
            });

            LinearLayout extraRow = new LinearLayout(c);
            extraRow.setOrientation(LinearLayout.HORIZONTAL);
            extraRow.setGravity(Gravity.CENTER);
            TextView addMore = NxComponents.outlineButton(c, "＋ Ещё папку игр", NxTheme.TEXT_PRIMARY, v -> host.pickGamesFolder());
            TextView addDlc = NxComponents.outlineButton(c, "＋ Обновления / DLC", NxTheme.ACCENT, v -> host.pickAddonsFolder());
            extraRow.addView(addMore, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dlp.leftMargin = NxTheme.dp(c, 8);
            extraRow.addView(addDlc, dlp);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = NxTheme.dp(c, 12);
            card.addView(extraRow, elp);
        }
    }

    // ---- Helpers ----

    private void addStepHeader(Context c, LinearLayout card, String kicker, String title, String desc) {
        TextView k = NxTheme.mono(c, kicker.toUpperCase(), 11f, NxTheme.ACCENT, 800);
        k.setLetterSpacing(0.10f);
        card.addView(k);

        TextView t = NxTheme.label(c, title, 22f, NxTheme.TEXT_PRIMARY, 800);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = NxTheme.dp(c, 6);
        card.addView(t, tlp);

        TextView d = NxTheme.label(c, desc, 13.5f, NxTheme.TEXT_SECONDARY, 400);
        d.setLineSpacing(NxTheme.dpf(c, 3), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = NxTheme.dp(c, 8);
        card.addView(d, dlp);
    }

    private void addStatusBox(Context c, LinearLayout card, String text, int color) {
        TextView tv = NxTheme.label(c, text, 13f, color, 700);
        tv.setBackground(NxGlass.round(c, NxTheme.withAlpha(color, 26), NxTheme.withAlpha(color, 110), 14));
        tv.setPadding(NxTheme.dp(c, 14), NxTheme.dp(c, 11), NxTheme.dp(c, 14), NxTheme.dp(c, 11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 16);
        card.addView(tv, lp);
    }

    private void addFolderChips(Context c, LinearLayout card, String heading, List<String> dirs, int color) {
        TextView h = NxTheme.label(c, heading, 12f, NxTheme.TEXT_MUTED, 700);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = NxTheme.dp(c, 14);
        card.addView(h, hlp);

        for (String p : dirs) {
            TextView chip = NxTheme.mono(c, "✓ " + p, 12f, color, 700);
            chip.setSingleLine(true);
            chip.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            chip.setBackground(NxGlass.round(c, NxTheme.withAlpha(color, 22), NxTheme.withAlpha(color, 90), 12));
            chip.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 9), NxTheme.dp(c, 12), NxTheme.dp(c, 9));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = NxTheme.dp(c, 6);
            card.addView(chip, clp);
        }
    }

    private void addPrimaryCta(Context c, LinearLayout card, NxIcons.Glyph icon, String label, int color, OnClickListener click) {
        LinearLayout btn = NxComponents.heroPlayButton(c, icon, label, color, click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 20);
        card.addView(btn, lp);
    }

    private void addSecondaryAction(Context c, LinearLayout card, String label, OnClickListener click) {
        TextView btn = NxComponents.outlineButton(c, label, NxTheme.TEXT_SECONDARY, click);
        btn.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 10);
        card.addView(btn, lp);
    }
}
