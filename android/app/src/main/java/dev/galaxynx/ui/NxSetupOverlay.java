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
 * Clean 4-Step First-Run Onboarding Wizard for GalaxyNX Ultra (Samsung Galaxy S24 Ultra):
 * <ol>
 *   <li>Доступ ко всем файлам</li>
 *   <li>Ключи консоли (prod.keys)</li>
 *   <li>Прошивка (Firmware)</li>
 *   <li>Папка с играми (+ обновления и DLC)</li>
 * </ol>
 * Uses a compact numbered progress stepper (1 — 2 — 3 — 4) so text never clips on any screen width.
 */
public final class NxSetupOverlay extends FrameLayout {
    private static final String[] STEP_NAMES = {"Доступ к файлам", "Ключи (prod.keys)", "Прошивка", "Папка с играми"};

    private final NxHostActions host;
    private final Runnable onCompleted;
    private final boolean manualReopen;

    private final LinearLayout rootCol;
    private final LinearLayout stepperRow;
    private final TextView stepSubtitle;
    private final LinearLayout cardHost;

    private int step = 0; // 0=Access, 1=Keys, 2=Firmware, 3=Games
    private boolean prevAccess, prevKeys, prevFonts;
    private boolean initialized;

    public NxSetupOverlay(Context c, NxHostActions host, boolean manualReopen, Runnable onCompleted) {
        super(c);
        this.host = host;
        this.manualReopen = manualReopen;
        this.onCompleted = onCompleted;

        setBackgroundColor(NxTheme.BG_VOID);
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
        emblem.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 18));
        emblem.addView(NxIcons.view(c, NxIcons.Glyph.CHIP, NxTheme.TEXT_ON_ACCENT, 28),
                new LayoutParams(NxTheme.dp(c, 28), NxTheme.dp(c, 28), Gravity.CENTER));
        header.addView(emblem, new LinearLayout.LayoutParams(NxTheme.dp(c, 56), NxTheme.dp(c, 56)));

        TextView brand = NxTheme.label(c, "GalaxyNX Ultra", 20f, NxTheme.TEXT_PRIMARY, 800);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = NxTheme.dp(c, 12);
        header.addView(brand, blp);

        TextView sub = NxTheme.mono(c, "ПЕРВОНАЧАЛЬНАЯ НАСТРОЙКА · S24 ULTRA", 10.5f, NxTheme.TEXT_MUTED, 700);
        sub.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = NxTheme.dp(c, 4);
        header.addView(sub, slp);

        rootCol.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Compact numbered 4-step indicator (1 — 2 — 3 — 4) — zero text clipping!
        stepperRow = new LinearLayout(c);
        stepperRow.setOrientation(LinearLayout.HORIZONTAL);
        stepperRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = NxTheme.dp(c, 20);
        rootCol.addView(stepperRow, stlp);

        stepSubtitle = NxTheme.label(c, "", 12.5f, NxTheme.ACCENT, 700);
        stepSubtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sslp.topMargin = NxTheme.dp(c, 8);
        sslp.bottomMargin = NxTheme.dp(c, 16);
        rootCol.addView(stepSubtitle, sslp);

        // Main step card host
        cardHost = new LinearLayout(c);
        cardHost.setOrientation(LinearLayout.VERTICAL);
        rootCol.addView(cardHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refresh();
    }

    public void applyInsets(int l, int t, int r, int b) {
        Context c = getContext();
        int h = NxTheme.dp(c, 18);
        rootCol.setPadding(l + h, t + NxTheme.dp(c, 20), r + h, b + NxTheme.dp(c, 24));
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

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            boolean active = i == step;
            boolean ok = done[i];

            if (i > 0) {
                View line = new View(c);
                line.setBackgroundColor(done[i - 1] ? NxTheme.STATUS_OK : 0x26FFFFFF);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, NxTheme.dp(c, 2), 1f);
                llp.leftMargin = NxTheme.dp(c, 6);
                llp.rightMargin = NxTheme.dp(c, 6);
                stepperRow.addView(line, llp);
            }

            int bg = active ? NxTheme.ACCENT : ok ? NxTheme.STATUS_OK : NxTheme.BG_SURFACE;
            int fg = (active || ok) ? NxTheme.TEXT_ON_ACCENT : NxTheme.TEXT_MUTED;
            int stroke = (active || ok) ? 0 : NxTheme.GLASS_STROKE;

            TextView dot = NxTheme.mono(c, ok && !active ? "✓" : String.valueOf(i + 1), 13f, fg, 800);
            dot.setGravity(Gravity.CENTER);
            dot.setBackground(NxGlass.round(c, bg, stroke, 999));
            NxGlass.interactive(dot, NxTheme.ACCENT);
            dot.setOnClickListener(v -> {
                step = idx;
                NxModels.SetupSnapshot cur = host.loadSetupState();
                renderStepper(cur);
                renderStepCard(cur);
            });
            int sz = NxTheme.dp(c, 32);
            stepperRow.addView(dot, new LinearLayout.LayoutParams(sz, sz));
        }

        stepSubtitle.setText("Шаг " + (step + 1) + " из 4 · " + STEP_NAMES[step]);
    }

    private void renderStepCard(NxModels.SetupSnapshot st) {
        Context c = getContext();
        cardHost.removeAllViews();

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, NxTheme.GLASS_STROKE, 22));
        card.setPadding(NxTheme.dp(c, 20), NxTheme.dp(c, 22), NxTheme.dp(c, 20), NxTheme.dp(c, 20));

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

        footer.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));

        if (manualReopen) {
            TextView close = NxComponents.outlineButton(c, "Закрыть", NxTheme.TEXT_SECONDARY, v -> {
                if (onCompleted != null) onCompleted.run();
            });
            footer.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        cardHost.addView(footer, flp);
    }

    private void buildAccessStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Доступ ко всем файлам",
                "Нужен для чтения ваших папок с играми (.nsp, .xci, .nsz, .nup), обновлений, DLC и кэша шейдеров напрямую с памяти телефона.");

        if (st.hasAccess) {
            addStatusBox(c, card, "✓ Доступ ко всем файлам разрешён", NxTheme.STATUS_OK);
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "Далее к ключам", NxTheme.STATUS_OK, v -> {
                step = 1;
                refresh();
            });
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.SHIELD, "Разрешить доступ", NxTheme.ACCENT, v -> host.openAllFilesAccess());
            addSecondaryAction(c, card, "Пропустить пока", v -> {
                step = 1;
                refresh();
            });
        }
    }

    private void buildKeysStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Ключи консоли (prod.keys)",
                "Укажите файл prod.keys с вашей консоли. Он нужен для расшифровки NSP / XCI / NSZ и извлечения шрифтов прошивки.");

        if (st.keysRejected) {
            addStatusBox(c, card, "Выбранный файл не является корректным prod.keys. Выберите другой файл.", NxTheme.STATUS_DANGER);
        }

        if (st.hasKeys) {
            addStatusBox(c, card, "✓ Ключи prod.keys загружены", NxTheme.STATUS_OK);
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "Далее к прошивке", NxTheme.STATUS_OK, v -> {
                step = 2;
                refresh();
            });
            addSecondaryAction(c, card, "Выбрать другой prod.keys", v -> host.pickProdKeys());
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.SHIELD, "Выбрать prod.keys", NxTheme.ACCENT, v -> host.pickProdKeys());
            addSecondaryAction(c, card, "Позже", v -> {
                step = 2;
                refresh();
            });
        }
    }

    private void buildFirmwareStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Прошивка (Firmware)",
                "Выберите папку с файлами прошивки или архив firmware.zip (версия должна совпадать с prod.keys). Из неё извлекаются системные шрифты игр.");

        if (st.firmwareBusy) {
            addStatusBox(c, card, st.firmwareState.isEmpty() ? "Чтение прошивки…" : st.firmwareState, NxTheme.ACCENT);
        } else if (st.hasFonts) {
            addStatusBox(c, card, "✓ Прошивка и системные шрифты готовы", NxTheme.STATUS_OK);
        } else if (!st.firmwareState.isEmpty()) {
            addStatusBox(c, card, st.firmwareState, NxTheme.STATUS_WARN);
        }

        if (st.hasFonts) {
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "Далее к папке игр", NxTheme.STATUS_OK, v -> {
                step = 3;
                refresh();
            });
            addSecondaryAction(c, card, "Выбрать другую прошивку", v -> host.pickFirmwareFolder());
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.LIBRARY, "Выбрать прошивку", NxTheme.ACCENT, v -> host.pickFirmwareFolder());
            addSecondaryAction(c, card, "Позже", v -> {
                step = 3;
                refresh();
            });
        }
    }

    private void buildGamesStep(Context c, LinearLayout card, NxModels.SetupSnapshot st) {
        addStepHeader(c, card, "Папка с играми",
                "Выберите папку, где лежат ваши .nsp, .xci, .nsz, .xcz, .nup или дампы игр. Все игры и обновления внутри определятся автоматически.");

        if (!st.gameDirs.isEmpty()) {
            addFolderChips(c, card, "Папки с играми:", st.gameDirs, NxTheme.STATUS_OK);
        }
        if (!st.addonDirs.isEmpty()) {
            addFolderChips(c, card, "Папки обновлений и DLC:", st.addonDirs, NxTheme.ACCENT);
        }

        if (st.gameDirs.isEmpty()) {
            addPrimaryCta(c, card, NxIcons.Glyph.ADD, "Выбрать папку с играми", NxTheme.ACCENT, v -> host.pickGamesFolder());
            addSecondaryAction(c, card, "Добавить папку обновлений / DLC", v -> host.pickAddonsFolder());
        } else {
            addPrimaryCta(c, card, NxIcons.Glyph.PLAY, "Завершить и сканировать", NxTheme.STATUS_OK, v -> {
                host.finishSetup();
                if (onCompleted != null) onCompleted.run();
            });

            TextView addMore = NxComponents.outlineButton(c, "＋ Ещё игры", NxTheme.TEXT_PRIMARY, v -> host.pickGamesFolder());
            TextView addDlc = NxComponents.outlineButton(c, "＋ DLC / Патчи", NxTheme.ACCENT, v -> host.pickAddonsFolder());
            LinearLayout pair = NxComponents.rowPair(c, addMore, addDlc);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = NxTheme.dp(c, 10);
            card.addView(pair, plp);
        }
    }

    private void addStepHeader(Context c, LinearLayout card, String title, String desc) {
        TextView t = NxTheme.label(c, title, 20f, NxTheme.TEXT_PRIMARY, 800);
        card.addView(t);

        TextView d = NxTheme.label(c, desc, 13.5f, NxTheme.TEXT_SECONDARY, 400);
        d.setLineSpacing(NxTheme.dpf(c, 3), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = NxTheme.dp(c, 8);
        card.addView(d, dlp);
    }

    private void addStatusBox(Context c, LinearLayout card, String text, int color) {
        TextView tv = NxTheme.label(c, text, 13f, color, 700);
        tv.setBackground(NxGlass.round(c, NxTheme.withAlpha(color, 26), NxTheme.withAlpha(color, 110), 14));
        tv.setPadding(NxTheme.dp(c, 13), NxTheme.dp(c, 10), NxTheme.dp(c, 13), NxTheme.dp(c, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 14);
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
        lp.topMargin = NxTheme.dp(c, 18);
        card.addView(btn, lp);
    }

    private void addSecondaryAction(Context c, LinearLayout card, String label, OnClickListener click) {
        TextView btn = NxComponents.outlineButton(c, label, NxTheme.TEXT_SECONDARY, click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = NxTheme.dp(c, 10);
        card.addView(btn, lp);
    }
}
