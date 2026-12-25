package dev.galaxynx.ui;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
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
import android.widget.Toast;

/**
 * Full-screen frosted-obsidian Per-Game Command Hub in Russian (5 tabs + 1-tap S24 Ultra env chips).
 */
public final class NxGameHub extends FrameLayout {
    private static final String[] TABS = {"Графика и FPS", "Шейдеры", "Сохранения", "Моды и Читы", "Эксперт"};
    private static final String[][] S24U_PRESETS = {
            {"OQ Sysmem", "DM_VK_OQ_SYSMEM=1"},
            {"No Occlusion", "DM_VK_NO_OCCLUSION=1"},
            {"No Tbuf Copy", "DM_VK_TBUF_COPY=0"},
            {"Без троттл-капа", "DM_THERMAL_CAP=0"},
            {"ZShare Выкл", "DM_VK_ZSHARE_MAX_MB=0"}
    };

    private final NxHostActions host;
    private final NxModels.GameItem game;
    private final Runnable onClose;
    private final Runnable onParentRefresh;

    private final LinearLayout sheet;
    private final LinearLayout tabStrip;
    private final LinearLayout bodyHost;
    private int currentTab;
    private NxModels.GameConfig cfg;

    public NxGameHub(Context c, NxHostActions host, NxModels.GameItem game, int initialTab,
                     Runnable onClose, Runnable onParentRefresh) {
        super(c);
        this.host = host;
        this.game = game;
        this.currentTab = Math.max(0, Math.min(TABS.length - 1, initialTab));
        this.onClose = onClose;
        this.onParentRefresh = onParentRefresh;

        setBackgroundColor(NxTheme.BG_VOID);
        setClickable(true);

        sheet = new LinearLayout(c);
        sheet.setOrientation(LinearLayout.VERTICAL);
        addView(sheet, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Clean Top Bar: Back + Full Game Title (weight=1) + Compact circular Play button (never crushes title!)
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, NxTheme.dp(c, 4), 0, NxTheme.dp(c, 10));

        FrameLayout backBtn = NxComponents.iconCircle(c, NxIcons.Glyph.BACK, NxTheme.TEXT_PRIMARY, "Назад", v -> onClose.run());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
        blp.rightMargin = NxTheme.dp(c, 10);
        header.addView(backBtn, blp);

        if (game.cover != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(game.cover);
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), NxTheme.dpf(c, 10));
                }
            });
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(NxTheme.dp(c, 40), NxTheme.dp(c, 40));
            ilp.rightMargin = NxTheme.dp(c, 10);
            header.addView(iv, ilp);
        }

        LinearLayout titleCol = new LinearLayout(c);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = NxTheme.label(c, game.name, 17f, NxTheme.TEXT_PRIMARY, 800);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        String verStr = game.version == null || game.version.isEmpty() ? ""
                : (game.version.startsWith("v") ? " · " + game.version : " · v" + game.version);
        TextView sub = NxTheme.mono(c, game.titleId + verStr, 11f, NxTheme.TEXT_MUTED, 600);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(title);
        titleCol.addView(sub);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout playCircle = new FrameLayout(c);
        playCircle.setBackground(NxGlass.heroButton(c, NxTheme.ACCENT, 12));
        playCircle.setContentDescription("Запустить игру");
        playCircle.addView(NxIcons.view(c, NxIcons.Glyph.PLAY, NxTheme.TEXT_ON_ACCENT, 19),
                new LayoutParams(NxTheme.dp(c, 19), NxTheme.dp(c, 19), Gravity.CENTER));
        NxGlass.interactive(playCircle, NxTheme.ACCENT);
        playCircle.setOnClickListener(v -> host.onLaunchGame(game));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(NxTheme.dp(c, 42), NxTheme.dp(c, 40));
        plp.leftMargin = NxTheme.dp(c, 10);
        header.addView(playCircle, plp);

        sheet.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Tab strip
        HorizontalScrollView tabScroll = new HorizontalScrollView(c);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabStrip = new LinearLayout(c);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabScroll.addView(tabStrip);
        LinearLayout.LayoutParams tslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tslp.bottomMargin = NxTheme.dp(c, 12);
        sheet.addView(tabScroll, tslp);

        // Scrollable tab content
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        bodyHost = new LinearLayout(c);
        bodyHost.setOrientation(LinearLayout.VERTICAL);
        bodyHost.setPadding(0, 0, 0, NxTheme.dp(c, 32));
        sv.addView(bodyHost);
        sheet.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        refresh();
    }

    public void applyInsets(int l, int t, int r, int b) {
        int h = NxTheme.dp(getContext(), 16);
        sheet.setPadding(l + h, t + NxTheme.dp(getContext(), 10), r + h, b + NxTheme.dp(getContext(), 10));
    }

    public void stepTab(int delta) {
        currentTab = (currentTab + delta + TABS.length) % TABS.length;
        render();
    }

    public void refresh() {
        cfg = host.loadGameConfig(game);
        render();
    }

    private void render() {
        Context c = getContext();
        tabStrip.removeAllViews();
        tabStrip.addView(NxComponents.chipBar(c, TABS, currentTab, game.accent, idx -> {
            currentTab = idx;
            render();
        }));

        bodyHost.removeAllViews();
        if (cfg == null) return;

        switch (currentTab) {
            case 0: buildGraphicsTab(c); break;
            case 1: buildShadersTab(c); break;
            case 2: buildSavesTab(c); break;
            case 3: buildModsTab(c); break;
            case 4: buildExpertTab(c); break;
        }
    }

    private void buildGraphicsTab(Context c) {
        bodyHost.addView(NxComponents.sectionHeader(c, "Драйвер и видеовывод"));
        LinearLayout gpuCard = NxComponents.glassGroup(c);
        gpuCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.DRIVERS, "GPU драйвер", "Индивидуальный драйвер для этой игры", cfg.driverLabel,
                v -> host.pickGameDriver(game, this::refresh)));
        if (cfg.hasResolution) {
            gpuCard.addView(NxComponents.divider(c));
            gpuCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Разрешение", "Окно и пресет рендера", cfg.resolutionLabel,
                    v -> host.pickGameResolution(game, this::refresh)));
        }
        if (cfg.hasConsoleMode) {
            gpuCard.addView(NxComponents.divider(c));
            gpuCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.CHIP, "Режим консоли", "Docked (1080p) или Handheld (720p)", cfg.consoleModeLabel,
                    v -> host.pickGameConsoleMode(game, this::refresh)));
        }
        gpuCard.addView(NxComponents.divider(c));
        gpuCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.GRID, "Масштаб рендера", "Множитель разрешения 3D-сцены", cfg.resScaleLabel,
                v -> host.pickGameResScale(game, this::refresh)));
        gpuCard.addView(NxComponents.divider(c));
        gpuCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Лимит FPS", "Ограничение частоты кадров", cfg.fpsCapLabel,
                v -> host.pickGameFpsCap(game, this::refresh)));
        bodyHost.addView(gpuCard);

        bodyHost.addView(NxComponents.sectionHeader(c, "Апскейлинг и плавность"));
        LinearLayout upsCard = NxComponents.glassGroup(c);
        upsCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Апскейлер", "SGSR 1, FSR 1, Bilinear или Native", cfg.upscalerLabel,
                v -> host.pickGameUpscaler(game, this::refresh)));
        if (cfg.hasDrs) {
            upsCard.addView(NxComponents.divider(c));
            upsCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Динамическое разрешение", "Нижний порог авто-масштабирования", cfg.drsLabel,
                    v -> host.pickGameDrs(game, this::refresh)));
        }
        if (cfg.lsfgAvailable) {
            upsCard.addView(NxComponents.divider(c));
            upsCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Генерация кадров (LSFG)", "Lossless Scaling Frame Generation",
                    cfg.lsfgEnabled ? "Вкл" : "Выкл", v -> host.openGameLsfg(game, this::refresh)));
        }
        upsCard.addView(NxComponents.divider(c));
        upsCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "CRT-фильтр", "Эффект ЭЛТ / сканлайны", cfg.crtLabel,
                v -> host.pickGameCrt(game, this::refresh)));
        upsCard.addView(NxComponents.divider(c));
        upsCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.GRID, "Растянуть на весь экран", "Игнорировать пропорции 16:9", cfg.stretch,
                on -> { host.setGameBool(game, "stretch", on); cfg.stretch = on; }));
        bodyHost.addView(upsCard);

        bodyHost.addView(NxComponents.sectionHeader(c, "Производительность S24 Ultra"));
        LinearLayout perfCard = NxComponents.glassGroup(c);
        perfCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.CHIP, "Закрепить быстрые ядра (X4/A720)", "Удерживать критичные потоки на старших ядрах Snapdragon 8 Gen 3", cfg.pinThreads,
                on -> { host.setGameBool(game, "pin_threads", on); cfg.pinThreads = on; }));
        perfCard.addView(NxComponents.divider(c));
        perfCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.BOLT, "Асинхронные пайплайны (Async PSO)", "Компиляция в фоне без микрофризов", cfg.psoAsync,
                on -> { host.setGameBool(game, "pso_async", on); cfg.psoAsync = on; }));
        perfCard.addView(NxComponents.divider(c));
        perfCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.SHIELD, "Экономия ОЗУ (RAM Saver)", "Выгрузка пулов текстур в кэш-файл", cfg.ramSaver,
                on -> { host.setGameBool(game, "ram_saver", on); cfg.ramSaver = on; }));
        perfCard.addView(NxComponents.divider(c));
        perfCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.GAMEPAD, "Вибрация", "Обратная связь геймпада и телефона", cfg.rumble,
                on -> { host.setGameBool(game, "rumble", on); cfg.rumble = on; }));
        perfCard.addView(NxComponents.divider(c));
        perfCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.PAUSE, "Пауза при возврате", "Ставить игру на паузу после сворачивания", cfg.pauseOnReturn,
                on -> { host.setGameBool(game, "pause_return", on); cfg.pauseOnReturn = on; }));
        bodyHost.addView(perfCard);

        LinearLayout resetWrap = new LinearLayout(c);
        resetWrap.setPadding(0, NxTheme.dp(c, 16), 0, 0);
        resetWrap.addView(NxComponents.glassButton(c, NxIcons.Glyph.REFRESH, "Сбросить настройки игры", NxTheme.STATUS_WARN,
                v -> host.resetGameSettings(game, this::refresh)));
        bodyHost.addView(resetWrap);
    }

    private void buildShadersTab(Context c) {
        bodyHost.addView(NxComponents.sectionHeader(c, "Состояние сборки и шейдеров"));
        LinearLayout statusCard = NxComponents.glassGroup(c);
        statusCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.BUILDS, "Шейдерная библиотека", cfg.shaderStatus, game.statusLabel, null));
        if (cfg.canPrepare) {
            statusCard.addView(NxComponents.divider(c));
            statusCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Пересобрать / Обновить игру",
                    "Перегенерирует код и недостающие шейдеры из дампа", "Собрать",
                    v -> { onClose.run(); host.onQuickPrepareGame(game, true); }));
        }
        bodyHost.addView(statusCard);

        bodyHost.addView(NxComponents.sectionHeader(c, "Пак и расположение"));
        LinearLayout packCard = NxComponents.glassGroup(c);
        packCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SAVES, "Экспортировать пак (.zip)", "Сохранить готовый кэш и шейдеры архивом", null,
                v -> host.exportGamePack(game)));
        packCard.addView(NxComponents.divider(c));
        packCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.ADD, "Импортировать пак (.zip)", "Установить готовый кэш из файла или папки", null,
                v -> host.importGamePack(game)));
        packCard.addView(NxComponents.divider(c));
        packCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.LIBRARY, "Папки игры, пака и сейвов", "Настроить пути на накопителе", null,
                v -> host.openGameFolders(game)));
        if (cfg.canPinShortcut) {
            packCard.addView(NxComponents.divider(c));
            packCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.PLAY, "Ярлык на главный экран", "Быстрый запуск игры с рабочего стола", null,
                    v -> host.pinGameShortcut(game)));
        }
        bodyHost.addView(packCard);

        LinearLayout delWrap = new LinearLayout(c);
        delWrap.setPadding(0, NxTheme.dp(c, 18), 0, 0);
        delWrap.addView(NxComponents.glassButton(c, NxIcons.Glyph.TRASH, "Удалить игру из списка", NxTheme.STATUS_DANGER,
                v -> host.onRemoveGame(game, () -> { onClose.run(); onParentRefresh.run(); })));
        bodyHost.addView(delWrap);
    }

    private void buildSavesTab(Context c) {
        bodyHost.addView(NxComponents.sectionHeader(c, "Управление сохранениями"));
        LinearLayout saveCard = NxComponents.glassGroup(c);
        saveCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SAVES, "Создать резервную копию", cfg.saveSummary, "Бэкап",
                v -> host.backupGameSave(game)));
        saveCard.addView(NxComponents.divider(c));
        saveCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.REFRESH, "Восстановить из бэкапа", "Текущее сохранение автоматически сохраняется перед откатом", null,
                v -> host.restoreGameSave(game)));
        saveCard.addView(NxComponents.divider(c));
        saveCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.ADD, "Импортировать сохранение", "Выбрать .zip архив или папку сейва", null,
                v -> host.importGameSave(game)));
        saveCard.addView(NxComponents.divider(c));
        saveCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.TRASH, "Удалить сохранение", "Начать игру заново (предварительно делается бэкап)", null,
                v -> host.deleteGameSave(game)));
        bodyHost.addView(saveCard);

        if (cfg.savePath != null && !cfg.savePath.isEmpty()) {
            TextView path = NxTheme.mono(c, "Путь: " + cfg.savePath, 11.5f, NxTheme.TEXT_MUTED, 500);
            path.setTextIsSelectable(true);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = NxTheme.dp(c, 12);
            plp.leftMargin = NxTheme.dp(c, 4);
            bodyHost.addView(path, plp);
        }
    }

    private void buildModsTab(Context c) {
        bodyHost.addView(NxComponents.sectionHeader(c, "Модификации и читы"));
        LinearLayout modCard = NxComponents.glassGroup(c);
        modCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.MODS, "Менеджер модов", "Подключение RomFS / ExeFS модов и патчей", "Открыть",
                v -> host.openGameMods(game)));
        modCard.addView(NxComponents.divider(c));
        modCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.BOLT, "Включить читы", "Применять активные коды при запуске игры", cfg.cheatsEnabled,
                on -> { host.setGameBool(game, "cheats", on); cfg.cheatsEnabled = on; }));
        modCard.addView(NxComponents.divider(c));
        modCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Настроить и импортировать читы", "Управление списком читов игры", null,
                v -> host.openGameCheats(game)));
        bodyHost.addView(modCard);
    }

    private void buildExpertTab(Context c) {
        bodyHost.addView(NxComponents.sectionHeader(c, "Быстрые S24 Ultra пресеты (Extra environment)"));
        LinearLayout envCard = NxComponents.glassGroup(c);
        envCard.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 12), NxTheme.dp(c, 12), NxTheme.dp(c, 12));

        TextView hint = NxTheme.label(c, "Нажмите на чип, чтобы добавить или убрать переменную окружения для этой игры:", 12f, NxTheme.TEXT_SECONDARY, 400);
        envCard.addView(hint);

        EditText envEditor = new EditText(c);
        envEditor.setText(cfg.extraEnv == null ? "" : cfg.extraEnv);
        envEditor.setHint("KEY=VALUE (по одной на строку)");
        envEditor.setHintTextColor(NxTheme.TEXT_MUTED);
        envEditor.setTextColor(NxTheme.TEXT_PRIMARY);
        envEditor.setTextSize(12.5f);
        envEditor.setFontFeatureSettings("tnum");
        envEditor.setMinLines(3);
        envEditor.setMaxLines(7);
        envEditor.setGravity(Gravity.TOP | Gravity.START);
        envEditor.setBackground(NxGlass.round(c, NxTheme.BG_VOID, NxTheme.GLASS_STROKE, 14));
        envEditor.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 10), NxTheme.dp(c, 12), NxTheme.dp(c, 10));

        // 1-tap preset chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(c);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(c);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < S24U_PRESETS.length; i++) {
            final String line = S24U_PRESETS[i][1];
            boolean present = containsLine(envEditor.getText().toString(), line);
            TextView chip = NxTheme.mono(c, (present ? "✓ " : "+ ") + S24U_PRESETS[i][0], 11.5f,
                    present ? NxTheme.TEXT_ON_ACCENT : NxTheme.ACCENT, 700);
            chip.setBackground(present
                    ? NxGlass.round(c, NxTheme.ACCENT, 0, 999)
                    : NxGlass.round(c, 0x1E38BDF8, 0x5538BDF8, 999));
            chip.setPadding(NxTheme.dp(c, 12), NxTheme.dp(c, 7), NxTheme.dp(c, 12), NxTheme.dp(c, 7));
            NxGlass.interactive(chip, NxTheme.ACCENT);
            chip.setOnClickListener(v -> {
                String updated = toggleEnvLine(envEditor.getText().toString(), line);
                envEditor.setText(updated);
                host.setGameExtraEnv(game, updated);
                cfg.extraEnv = updated;
                render();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.leftMargin = NxTheme.dp(c, 8);
            chipRow.addView(chip, clp);
        }
        chipScroll.addView(chipRow);
        LinearLayout.LayoutParams cslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cslp.topMargin = NxTheme.dp(c, 10);
        cslp.bottomMargin = NxTheme.dp(c, 10);
        envCard.addView(chipScroll, cslp);
        envCard.addView(envEditor, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout saveRow = new LinearLayout(c);
        saveRow.setOrientation(LinearLayout.HORIZONTAL);
        saveRow.setGravity(Gravity.END);
        LinearLayout saveBtn = NxComponents.glassButton(c, NxIcons.Glyph.CHECK, "Сохранить переменные", NxTheme.STATUS_OK, v -> {
            String txt = envEditor.getText().toString().trim();
            host.setGameExtraEnv(game, txt);
            cfg.extraEnv = txt;
            Toast.makeText(c, "Переменные сохранены", Toast.LENGTH_SHORT).show();
            render();
        });
        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srlp.topMargin = NxTheme.dp(c, 10);
        saveRow.addView(saveBtn);
        envCard.addView(saveRow, srlp);
        bodyHost.addView(envCard);

        bodyHost.addView(NxComponents.sectionHeader(c, "Расширенные параметры и логи"));
        LinearLayout advCard = NxComponents.glassGroup(c);
        advCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Все расширенные ключи (Advanced)",
                "Тонкая настройка Vulkan и хоста", cfg.advancedCount == 0 ? "Авто" : cfg.advancedCount + " изм.",
                v -> host.openGameAdvanced(game, this::refresh)));
        advCard.addView(NxComponents.divider(c));
        advCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SYSTEM, "Язык игры", "Локализация консоли для этой игры", cfg.languageLabel,
                v -> host.pickGameLanguage(game, this::refresh)));
        advCard.addView(NxComponents.divider(c));
        advCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.CHIP, "Классические Render Passes", "VkRenderPass вместо Dynamic Rendering (эксперим.)", cfg.classicPasses,
                on -> { host.setGameBool(game, "classic_rp", on); cfg.classicPasses = on; }));
        advCard.addView(NxComponents.divider(c));
        advCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.CHIP, "Instanced Draws", "Объединение повторяющихся мешей (эксперим.)", cfg.instancedDraws,
                on -> { host.setGameBool(game, "instanced", on); cfg.instancedDraws = on; }));
        advCard.addView(NxComponents.divider(c));
        advCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.LOG, "Поделиться логом игры", "Последний лог запуска или сборки", "Отправить",
                v -> host.shareGameLog(game)));
        advCard.addView(NxComponents.divider(c));
        advCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.SHIELD, "Техническая информация", "Title ID, пути дампа, пака и ABI шейдеров", null,
                v -> host.showGameDetails(game)));
        bodyHost.addView(advCard);
    }

    private static boolean containsLine(String text, String target) {
        if (text == null) return false;
        for (String l : text.split("\n")) {
            if (l.trim().equals(target)) return true;
        }
        return false;
    }

    private static String toggleEnvLine(String text, String target) {
        String keyPrefix = target.contains("=") ? target.substring(0, target.indexOf('=') + 1) : target;
        StringBuilder out = new StringBuilder();
        boolean removed = false;
        if (text != null) {
            for (String raw : text.split("\n")) {
                String l = raw.trim();
                if (l.isEmpty()) continue;
                if (l.equals(target)) { removed = true; continue; }
                if (l.startsWith(keyPrefix)) continue;
                if (out.length() > 0) out.append('\n');
                out.append(l);
            }
        }
        if (!removed) {
            if (out.length() > 0) out.append('\n');
            out.append(target);
        }
        return out.toString();
    }
}
