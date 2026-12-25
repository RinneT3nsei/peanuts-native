package dev.galaxynx.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Clean One UI Dark 4-card System Settings screen for GalaxyNX Ultra (Samsung Galaxy S24 Ultra).
 * Most-used Library/Keys/Firmware section is placed first; long values wrap neatly below titles.
 */
public final class NxSystemScreen extends FrameLayout {
    private final NxHostActions host;
    private final LinearLayout body;

    public NxSystemScreen(Context c, NxHostActions host) {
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
        NxModels.SystemSnapshot s = host.loadSystem();
        body.removeAllViews();

        body.addView(NxTheme.label(c, "Система", 22f, NxTheme.TEXT_PRIMARY, 800));
        TextView sub = NxTheme.mono(c, "GalaxyNX Ultra · " + s.buildId + " · S24 Ultra", 11.5f, NxTheme.TEXT_MUTED, 600);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = NxTheme.dp(c, 3);
        body.addView(sub, slp);

        // Card 1: Библиотека, Ключи и Прошивка (most-used right at top!)
        body.addView(NxComponents.sectionHeader(c, "Библиотека, Ключи и Прошивка"));
        LinearLayout files = NxComponents.glassGroup(c);
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.LIBRARY, "Папки с играми и DLC",
                s.gameDirsSummary.isEmpty() ? "Нажмите, чтобы выбрать папку с NSP / XCI / NSZ" : null,
                s.gameDirsSummary.isEmpty() ? "Выбрать" : s.gameDirsSummary, v -> host.openLibraryFolders()));
        files.addView(NxComponents.divider(c));
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.REFRESH, "Пересканировать библиотеку",
                "Найти новые игры, обновления и DLC", "Поиск", v -> host.rescanLibrary()));
        files.addView(NxComponents.divider(c));
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.SHIELD, "Ключи (prod.keys)",
                s.hasKeys ? "Установлены и готовы к работе" : "Нужны для чтения NSP / XCI / NSZ",
                s.hasKeys ? "Готово" : "Выбрать", v -> host.pickProdKeys()));
        files.addView(NxComponents.divider(c));
        String fwSub = !s.firmwareStatus.isEmpty() ? s.firmwareStatus
                : s.hasFonts ? "Системные шрифты установлены" : "Папка или .zip архив прошивки";
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.LIBRARY, "Прошивка (Firmware)",
                fwSub, s.hasFonts ? "Готово" : "Выбрать", v -> host.pickFirmwareFolder()));
        files.addView(NxComponents.divider(c));
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.SETTINGS, "Мастер настройки",
                "Доступ к файлам → Ключи → Прошивка → Папка игр", "Открыть", v -> host.reopenSetupWizard()));
        files.addView(NxComponents.divider(c));
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.SAVES, "Папки сейвов и паков",
                "Пути сохранений на памяти телефона", null, v -> host.openFolders()));
        files.addView(NxComponents.divider(c));
        files.addView(NxComponents.switchRow(c, NxIcons.Glyph.BOLT, "Прямая загрузка NSP / XCI",
                "Без копирования в .nup (экономит место)", s.directNsp,
                on -> host.setSystemBool("direct_nsp", on, this::refresh)));
        files.addView(NxComponents.divider(c));
        files.addView(NxComponents.actionRow(c, NxIcons.Glyph.TRASH, "Очистка кэша и временных файлов",
                "Удаляет остатки сборок, не трогая сейвы", null, v -> host.openStorageCleanup()));
        body.addView(files);

        // Card 2: Графика по умолчанию
        body.addView(NxComponents.sectionHeader(c, "Графика по умолчанию"));
        LinearLayout gfx = NxComponents.glassGroup(c);
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Разрешение игр", "Окно рендера по умолчанию", s.defaultResolution,
                v -> host.pickDefaultResolution(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.CHIP, "Режим консоли", "Docked (1080p) или Handheld (720p)", s.defaultConsoleMode,
                v -> host.pickDefaultConsoleMode(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.GRID, "Масштаб рендера", "Множитель внутреннего разрешения", s.defaultResScale,
                v -> host.pickDefaultResScale(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Лимит FPS", "Ограничение кадров по умолчанию", s.defaultFpsCap,
                v -> host.pickDefaultFpsCap(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Апскейлер", "SGSR 1, FSR 1, Bilinear или Native", s.defaultUpscaler,
                v -> host.pickDefaultUpscaler(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Динамическое разрешение", "Нижний предел DRS", s.defaultDrs,
                v -> host.pickDefaultDrs(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.BOLT, "Генерация кадров (LSFG)", "Lossless Scaling Frame Generation", s.lsfgSummary,
                v -> host.openDefaultLsfg(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "CRT-фильтр", "Эффект ЭЛТ по умолчанию", s.defaultCrt,
                v -> host.pickDefaultCrt(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.actionRow(c, NxIcons.Glyph.SHIELD, "Телеметрия HUD (Оверлей)", "Капсула FPS / GPU / Temp", s.overlaySummary,
                v -> host.openOverlaySettings(this::refresh)));
        gfx.addView(NxComponents.divider(c));
        gfx.addView(NxComponents.switchRow(c, NxIcons.Glyph.CHIP, "Быстрые ядра (X4 / A720)",
                "Закреплять критичные потоки на старших ядрах Snapdragon 8 Gen 3", s.pinThreads,
                on -> host.setSystemBool("pin_threads", on, this::refresh)));
        body.addView(gfx);

        // Card 3: Управление и Геймпад
        body.addView(NxComponents.sectionHeader(c, "Управление и Геймпад"));
        LinearLayout ctl = NxComponents.glassGroup(c);
        ctl.addView(NxComponents.actionRow(c, NxIcons.Glyph.GAMEPAD, "Геймпады и раскладка",
                s.controllersSummary.isEmpty() ? "Кнопки, стики и вибрация" : s.controllersSummary, "Открыть",
                v -> host.openControllers()));
        ctl.addView(NxComponents.divider(c));
        ctl.addView(NxComponents.actionRow(c, NxIcons.Glyph.TOUCH, "Экранный контроллер",
                "Раскладка, прозрачность и размер", "Открыть",
                v -> host.openTouchControls()));
        ctl.addView(NxComponents.divider(c));
        ctl.addView(NxComponents.actionRow(c, NxIcons.Glyph.GRID, "Ориентация экрана", "Поворот игрового окна", s.rotationLabel,
                v -> host.pickRotation(this::refresh)));
        ctl.addView(NxComponents.divider(c));
        ctl.addView(NxComponents.actionRow(c, NxIcons.Glyph.PAUSE, "Кнопка меню паузы на геймпаде",
                null, s.padPanelLabel, v -> host.pickPadPanel(this::refresh)));
        body.addView(ctl);

        // Card 4: Система S24 Ultra
        body.addView(NxComponents.sectionHeader(c, "Система S24 Ultra"));
        LinearLayout sys = NxComponents.glassGroup(c);
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.SYSTEM, "Язык консоли", "Язык интерфейса внутри игр", s.consoleLangLabel,
                v -> host.pickConsoleLanguage(this::refresh)));
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.SETTINGS, "Профили игроков", null, s.usersSummary,
                v -> host.openUsers(this::refresh)));
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.REFRESH, "Время в игре", null, s.timeOfDayLabel,
                v -> host.openTimeOfDay(this::refresh)));
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.SLIDERS, "Расширенные ключи (Advanced)",
                "Глобальные параметры движка Vulkan", s.advancedCount == 0 ? "Авто" : s.advancedCount + " изм.",
                v -> host.openGlobalAdvanced(this::refresh)));
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.switchRow(c, NxIcons.Glyph.SLIDERS, "Режим тестировщика",
                "Дополнительные строки настроек разрешения", s.testerRows,
                on -> host.setSystemBool("tester_rows", on, this::refresh)));
        if (s.adbControlVisible) {
            sys.addView(NxComponents.divider(c));
            sys.addView(NxComponents.switchRow(c, NxIcons.Glyph.SHIELD, "ADB-управление (debug)",
                    "Команды запуска через adb intent", s.adbControlOn,
                    on -> host.setSystemBool("adb_control", on, this::refresh)));
        }
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.LOG, "Поделиться последним логом",
                "Отправить лог игры или сборки", "Отправить", v -> host.shareNewestLog()));
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.LIBRARY, "Поддерживаемые игры (" + s.supportedGamesCount + ")",
                "Профили в этой сборке", null, v -> host.showSupportedGames()));
        sys.addView(NxComponents.divider(c));
        sys.addView(NxComponents.actionRow(c, NxIcons.Glyph.REFRESH, "Проверить обновления",
                s.buildTag, null, v -> host.checkUpdates()));
        body.addView(sys);

        TextView footer = NxTheme.label(c, "GalaxyNX Ultra · Samsung Galaxy S24 Ultra (Snapdragon 8 Gen 3 / Adreno 750) · GPL-3.0",
                11f, NxTheme.TEXT_MUTED, 500);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = NxTheme.dp(c, 16);
        body.addView(footer, flp);
    }
}
