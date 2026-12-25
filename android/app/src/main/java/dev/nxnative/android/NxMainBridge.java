package dev.nxnative.android;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import dev.galaxynx.ui.NxHostActions;
import dev.galaxynx.ui.NxModels;
import dev.galaxynx.ui.NxTheme;
import dev.peanuts.PeanutsPrefs;
import dev.peanuts.build.BuildPipeline;
import dev.peanuts.build.BuildQueue;
import dev.peanuts.ui.NxPeanutsLibrary;

/**
 * Package-private bridge inside {@code dev.nxnative.android} connecting the brand-new Console Hero UI
 * ({@code dev.galaxynx.ui.*}) to every launcher, shader compiler, driver, save, mod, and settings backend.
 */
final class NxMainBridge implements NxHostActions {
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private final MainActivity a;
    private final java.util.concurrent.atomic.AtomicBoolean loadingLib = new java.util.concurrent.atomic.AtomicBoolean(false);
    private volatile Consumer<List<NxModels.GameItem>> pendingReload;

    NxMainBridge(MainActivity activity) {
        this.a = activity;
    }

    private Game findGame(NxModels.GameItem item) {
        for (Game g : Game.load(a)) {
            if (g.titleId.equalsIgnoreCase(item.titleId) && g.gameDir.equals(item.gameDir)) return g;
        }
        return new Game(item.titleId, item.name, item.gameDir, item.packDir, item.lastUsed);
    }

    // ---- Setup Wizard & Library Folders ----

    @Override public boolean isSetupNeeded() {
        return NxPeanutsLibrary.setupNeeded(a);
    }

    @Override public NxModels.SetupSnapshot loadSetupState() {
        NxModels.SetupSnapshot st = new NxModels.SetupSnapshot();
        st.hasAccess = Environment.isExternalStorageManager();
        st.hasKeys = PeanutsPrefs.hasKeys(a);
        st.keysRejected = NxPeanutsLibrary.keysRejected();
        st.hasFonts = PeanutsPrefs.hasFonts(a);
        st.firmwareBusy = NxPeanutsLibrary.isFirmwareBusy();
        st.firmwareState = NxPeanutsLibrary.firmwareStateText();
        st.gameDirs.addAll(NxPeanutsLibrary.gameDirs(a));
        st.addonDirs.addAll(NxPeanutsLibrary.addonDirs(a));
        return st;
    }

    @Override public void finishSetup() {
        NxPeanutsLibrary.finishSetup(a);
    }

    @Override public void pickGamesFolder() {
        NxPeanutsLibrary.pickGamesFolder(a);
    }

    @Override public void pickAddonsFolder() {
        NxPeanutsLibrary.pickAddonsFolder(a);
    }

    @Override public void openLibraryFolders() {
        NxPeanutsLibrary.openFoldersSheet(a);
    }

    @Override public void rescanLibrary() {
        Toast.makeText(a, "Сканирование папок с играми…", Toast.LENGTH_SHORT).show();
        a.refresh();
    }

    @Override public void reopenSetupWizard() {
        a.reopenSetupWizard();
    }

    @Override public boolean hasAllFilesAccess() {
        return Environment.isExternalStorageManager();
    }

    @Override public void openAllFilesAccess() {
        a.openAccessSettings();
    }

    @Override public String activeDriverShort() {
        GpuDriver.Info d = GpuDriver.selected(a);
        return d == null ? "Adreno Stock" : d.name;
    }

    @Override public String buildId() {
        return Prefs.buildId();
    }

    @Override public void loadLibraryAsync(Consumer<List<NxModels.GameItem>> onLoaded) {
        if (!loadingLib.compareAndSet(false, true)) {
            pendingReload = onLoaded;
            return;
        }
        new Thread(() -> {
            try {
                runLibraryLoad(onLoaded);
            } finally {
                loadingLib.set(false);
                Consumer<List<NxModels.GameItem>> next = pendingReload;
                pendingReload = null;
                if (next != null && !a.isFinishing() && !a.isDestroyed()) {
                    loadLibraryAsync(next);
                }
            }
        }, "galaxynx-lib-load").start();
    }

    private void runLibraryLoad(Consumer<List<NxModels.GameItem>> onLoaded) {
            // 1. Scan all Peanuts Games + Updates/DLC folders (decrypts NSP/XCI/NSZ with prod.keys,
            //    auto-registers already-built READY packs into Game.load, extracts missing icons).
            List<NxPeanutsLibrary.ScannedTitle> scanned = NxPeanutsLibrary.scanSync(a);

            List<Game> raw = Game.load(a);
            raw.sort(Comparator.comparingLong((Game g) -> g.used).reversed().thenComparing(g -> g.name, String.CASE_INSENSITIVE_ORDER));
            BuildQueue q = BuildPipeline.queue(a);
            Job activeOndevice = Ondevice.activeJob(a);

            Set<String> seenIds = new HashSet<>();
            List<NxModels.GameItem> out = new ArrayList<>(raw.size() + scanned.size());
            for (Game g0 : raw) {
                Game g = Folders.repack(a, g0);
                seenIds.add(g.titleId.toUpperCase(Locale.ROOT));
                dev.peanuts.build.ShaderUpgrade.cleanStale(new File(g.packDir), BuildConfig.NX_DMSH_VK_CHAIN, System.currentTimeMillis());
                Pack.restamp(new File(g.packDir), g.titleId);
                NxModels.GameItem item = new NxModels.GameItem(g.titleId, g.name, g.gameDir, g.packDir, g.used);

                // Cover art: custom/icons dir first, then GameMeta fallback
                Bitmap cov = loadCoverSync(g.titleId);
                if (cov != null) {
                    item.cover = cov;
                    item.accent = NxTheme.accentFromCover(cov);
                }

                // Play time & per-game specs
                CharSequence played = dev.peanuts.launch.PlayTime.line(a, g.titleId);
                item.playedText = played == null ? "" : played.toString();
                GpuDriver.Info drv = GpuDriver.selected(a, g.titleId);
                item.driverLabel = drv == null ? "Adreno Stock" : drv.name;
                int cap = Prefs.limited(g.titleId) ? Prefs.paceCap(a, g.titleId) : Prefs.fpsCap(a, g.titleId);
                item.fpsLabel = cap <= 0 ? "60 FPS" : cap + " FPS";
                item.resLabel = Prefs.windowName(Prefs.startWindow(a, g.titleId), true);

                // Status evaluation
                if (Profile.of(g.titleId) == null) {
                    item.status = NxModels.GameStatus.UNSUPPORTED;
                    item.statusLabel = "Не поддерживается";
                    item.statusReason = Profile.missing(g.titleId, g.name);
                } else {
                    BuildQueue.Item qi = q.of(g.titleId);
                    boolean isOndeviceRunning = activeOndevice != null
                            && g.titleId.equalsIgnoreCase(activeOndevice.titleId())
                            && ("running".equals(activeOndevice.state()) || "paused".equals(activeOndevice.state()));
                    if (qi != null && qi.running()) {
                        item.status = NxModels.GameStatus.BUILDING;
                        java.util.Map<String, Object> snap = BuildPipeline.snapshot();
                        int pct = snap != null && snap.get("percent") instanceof Number ? ((Number) snap.get("percent")).intValue() : 0;
                        item.buildPercent = pct;
                        item.statusLabel = "Сборка · " + pct + "%";
                        item.statusReason = snap != null && snap.get("detail") != null ? String.valueOf(snap.get("detail")) : "Компиляция шейдеров…";
                    } else if (isOndeviceRunning) {
                        item.status = NxModels.GameStatus.BUILDING;
                        int pct = (int) Math.round(activeOndevice.overall() * 100.0);
                        item.buildPercent = pct;
                        item.statusLabel = "paused".equals(activeOndevice.state()) ? "Пауза · " + pct + "%" : "Сборка · " + pct + "%";
                        item.statusReason = activeOndevice.statusText(false);
                    } else {
                        MainActivity.Problem prob = a.evaluateProblem(g);
                        if (prob == null) {
                            item.status = NxModels.GameStatus.READY;
                            item.statusLabel = "Готова";
                        } else if (prob.playable || prob.legacy) {
                            item.status = NxModels.GameStatus.UPDATING;
                            item.statusLabel = "Готова · Обновление";
                            item.statusReason = prob.reason;
                        } else if (prob.prepare) {
                            item.status = NxModels.GameStatus.NEEDS_BUILD;
                            item.statusLabel = prob.resume ? "Сборка не закончена" : "Нужна сборка";
                            item.statusReason = prob.reason;
                            item.canBuild = true;
                            item.canResume = prob.resume;
                        } else {
                            item.status = NxModels.GameStatus.PROBLEM;
                            item.statusLabel = prob.label;
                            item.statusReason = prob.reason;
                            item.statusDetail = prob.detail;
                            item.canRepick = prob.repick;
                            item.hasSaveProblem = prob.saveGone != null || prob.savesFolder != null;
                        }
                    }
                }
                out.add(item);
            }

            // 2. Append unbuilt / building / unsupported games discovered in the user's NSP/XCI/NSZ folders
            for (NxPeanutsLibrary.ScannedTitle st : scanned) {
                if (seenIds.contains(st.titleId.toUpperCase(Locale.ROOT))) continue;
                seenIds.add(st.titleId.toUpperCase(Locale.ROOT));

                NxModels.GameItem item = new NxModels.GameItem(st.titleId, st.name, st.launchPath, st.packPath, 0L);
                item.isScannedOnly = true;
                item.version = st.versionText;
                item.filesSummary = st.filesSummary;

                Bitmap cov = loadCoverSync(st.titleId);
                if (cov != null) {
                    item.cover = cov;
                    item.accent = NxTheme.accentFromCover(cov);
                }

                GpuDriver.Info drv = GpuDriver.selected(a, st.titleId);
                item.driverLabel = drv == null ? "Adreno Stock" : drv.name;
                int cap = Prefs.limited(st.titleId) ? Prefs.paceCap(a, st.titleId) : Prefs.fpsCap(a, st.titleId);
                item.fpsLabel = cap <= 0 ? "60 FPS" : cap + " FPS";
                item.resLabel = Prefs.windowName(Prefs.startWindow(a, st.titleId), true);

                BuildQueue.Item qi = q.of(st.titleId);
                if (qi != null && qi.running()) {
                    item.status = NxModels.GameStatus.BUILDING;
                    java.util.Map<String, Object> snap = BuildPipeline.snapshot();
                    int pct = snap != null && snap.get("percent") instanceof Number ? ((Number) snap.get("percent")).intValue() : 0;
                    item.buildPercent = pct;
                    item.statusLabel = "Сборка · " + pct + "%";
                    item.statusReason = snap != null && snap.get("detail") != null ? String.valueOf(snap.get("detail")) : "Импорт и компиляция шейдеров…";
                } else if (qi != null && qi.waiting()) {
                    item.status = NxModels.GameStatus.BUILDING;
                    item.buildPercent = 0;
                    item.statusLabel = "В очереди";
                    item.statusReason = "Ожидает своей очереди сборки";
                } else if (!st.supported) {
                    item.status = NxModels.GameStatus.UNSUPPORTED;
                    item.statusLabel = "Не поддерживается";
                    item.statusReason = "Для этой игры пока нет профиля в сборке";
                } else {
                    item.status = NxModels.GameStatus.NEEDS_BUILD;
                    item.statusLabel = "Нужна сборка";
                    item.canBuild = true;
                    item.statusReason = st.filesSummary.isEmpty()
                            ? "Нажмите «Собрать» для импорта и компиляции шейдеров"
                            : st.filesSummary;
                }
                out.add(item);
            }

            out.sort((x, y) -> {
                int rx = statusRank(x.status), ry = statusRank(y.status);
                if (rx != ry) return Integer.compare(rx, ry);
                if (rx == 1 && x.lastUsed != y.lastUsed) return Long.compare(y.lastUsed, x.lastUsed);
                return x.name.compareToIgnoreCase(y.name);
            });

            UI.post(() -> {
                if (!a.isFinishing() && !a.isDestroyed()) {
                    onLoaded.accept(out);
                    // Async hydrate missing cover/version metadata from ready dumps
                    for (NxModels.GameItem it : out) {
                        if (it.isScannedOnly || it.gameDir == null || it.gameDir.isEmpty()) continue;
                        GameMeta.loadControl(new File(it.gameDir), Edition.control(a, findGame(it)), m -> {
                            boolean changed = false;
                            if (m.version != null && !m.version.equals(it.version)) { it.version = m.version; changed = true; }
                            if (m.publisher != null && !m.publisher.equals(it.publisher)) { it.publisher = m.publisher; changed = true; }
                            if (it.cover == null && m.icon != null) {
                                it.cover = m.icon;
                                it.accent = NxTheme.accentFromCover(m.icon);
                                changed = true;
                            }
                            if (changed && !a.isFinishing()) onLoaded.accept(out);
                        });
                    }
                }
            });
    }

    private static int statusRank(NxModels.GameStatus s) {
        switch (s) {
            case BUILDING:    return 0;
            case READY:
            case UPDATING:    return 1;
            case NEEDS_BUILD: return 2;
            case PROBLEM:     return 3;
            default:          return 4;
        }
    }

    private Bitmap loadCoverSync(String titleId) {
        try {
            File icon = new File(PeanutsPrefs.iconsDir(a), titleId + ".png");
            if (icon.isFile()) {
                Bitmap b = BitmapFactory.decodeFile(icon.getPath());
                if (b != null) return b;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    @Override public void onAddGame() {
        String[] items = {
                "Добавить папку с играми (NSP / XCI / NSZ / NUP)",
                "Добавить папку обновлений и DLC",
                "Управление папками библиотеки",
                "Пересканировать игры сейчас",
                "Добавить один готовый .nup / дамп вручную"
        };
        new dev.peanuts.ui.Sheet(a)
                .setTitle("Добавить игры")
                .setItems(items, (d, w) -> {
                    d.dismiss();
                    if (w == 0) NxPeanutsLibrary.pickGamesFolder(a);
                    else if (w == 1) NxPeanutsLibrary.pickAddonsFolder(a);
                    else if (w == 2) NxPeanutsLibrary.openFoldersSheet(a);
                    else if (w == 3) rescanLibrary();
                    else if (w == 4) a.addGame();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    @Override public void onLaunchGame(NxModels.GameItem item) { a.launch(findGame(item)); }

    @Override public void onOpenScannedFiles(NxModels.GameItem item) {
        NxPeanutsLibrary.openScannedDetails(a, item.titleId, a::openBuildsTab);
    }

    @Override public void onPrimaryAction(NxModels.GameItem item) {
        if (item.status == NxModels.GameStatus.BUILDING) {
            a.openBuildsTab();
            return;
        }
        if (item.isScannedOnly) {
            if (item.canBuild) {
                NxPeanutsLibrary.startBuild(a, item.titleId, false, a::openBuildsTab);
            } else {
                NxPeanutsLibrary.openScannedDetails(a, item.titleId, a::openBuildsTab);
            }
            return;
        }
        Game g = findGame(item);
        if (item.canRepick) { a.relink(g); return; }
        if (item.hasSaveProblem) {
            File gone = Folders.goneSave(a, g);
            if (gone != null) { Folders.saveGoneDialog(a, g, gone); return; }
            String sf = Folders.savesFolderProblem(a, g);
            if (sf != null) { Folders.savesFolderDialog(a, g, sf); return; }
        }
        if (item.canBuild && item.status == NxModels.GameStatus.NEEDS_BUILD) {
            if (NxPeanutsLibrary.hasScannedTitle(item.titleId) && !Ondevice.isDump(new File(g.gameDir))) {
                NxPeanutsLibrary.startBuild(a, item.titleId, false, a::openBuildsTab);
                return;
            }
            if (!a.needAccess(new File(g.gameDir))) Ondevice.prepare(a, new File(g.gameDir), false);
            return;
        }
        a.launch(g);
    }

    @Override public void onQuickPrepareGame(NxModels.GameItem item, boolean again) {
        Game g = findGame(item);
        if (!a.needAccess(new File(g.gameDir))) Ondevice.prepare(a, new File(g.gameDir), again);
    }

    @Override public void onRemoveGame(NxModels.GameItem item, Runnable after) {
        a.confirmRemoveGame(findGame(item), after);
    }

    // ---- Per-Game Hub ----

    @Override public NxModels.GameConfig loadGameConfig(NxModels.GameItem item) {
        Game g = findGame(item);
        String id = g.titleId;
        NxModels.GameConfig cfg = new NxModels.GameConfig(id, g.name, g.gameDir, g.packDir);

        GpuDriver.Info drv = GpuDriver.selected(a, id);
        String choice = GpuDriver.choice(a, id);
        cfg.driverLabel = (drv == null ? "Системный" : drv.name) + (choice == null ? " (авто)" : "");

        Profile prof = Profile.of(id);
        cfg.hasResolution = prof != null && (!ResPresets.presets(prof).isEmpty() || !prof.resolution.isEmpty());
        String preset = Prefs.resolutionChoice(a, id);
        if (!preset.isEmpty()) {
            ResPresets.Preset rp = ResPresets.of(ResPresets.presets(prof), preset);
            cfg.resolutionLabel = rp != null ? rp.label : Prefs.windowName(Prefs.startWindow(a, id), true);
        } else {
            cfg.resolutionLabel = Prefs.windowName(Prefs.gameWindow(a, id), true);
        }

        String cmFixed = ScreenMode.fixed(id);
        cfg.hasConsoleMode = cmFixed == null;
        cfg.consoleModeLabel = ScreenMode.SHORT[ScreenMode.mode(a, id)] + (ScreenMode.own(a, id) ? "" : " (авто)");

        int q = ResScale.quarters(a, id);
        cfg.resScaleLabel = (q / 4.0f == (int) (q / 4.0f) ? (q / 4) + "x" : (q / 4.0f) + "x") + (ResScale.own(a, id) ? "" : " (авто)");

        int cap = Prefs.limited(id) ? Prefs.paceCap(a, id) : Prefs.fpsCap(a, id);
        cfg.fpsCapLabel = Prefs.limited(id) ? Prefs.paceLabel(cap) : MainActivity.capLabel(cap);

        if (Prefs.dlssGame(id)) {
            cfg.upscalerLabel = DlssTune.MODE_NAMES[GameUpscaler.dlssMode(a, id)];
        } else {
            String full = GameUpscaler.MODES[GameUpscaler.mode(a, id)];
            cfg.upscalerLabel = full.contains(" (") ? full.substring(0, full.indexOf(" (")) : full;
        }

        cfg.hasDrs = Prefs.drsGame(id);
        cfg.drsLabel = Prefs.DRS_NAMES[Prefs.drs(a, id)];
        cfg.lsfgAvailable = BuildConfig.NX_LSFG;
        cfg.lsfgEnabled = Lsfg.on(a, id);
        cfg.crtLabel = CrtFilter.label(CrtFilter.mode(a, id));
        cfg.languageLabel = GameLanguage.label(Prefs.ownGameLang(a, id), GameSettings.phoneTag());

        cfg.stretch = Prefs.stretch(a, id);
        cfg.pinThreads = Prefs.pinThreads(a, id);
        cfg.psoAsync = Prefs.psoAsync(a, id);
        cfg.ramSaver = Prefs.ramSaver(a, id);
        cfg.classicPasses = Prefs.classicPasses(a, id);
        cfg.instancedDraws = Prefs.instancedDraws(a, id);
        cfg.rumble = Prefs.rumble(a, id);
        cfg.pauseOnReturn = Prefs.pauseOnReturn(a, id);
        cfg.cheatsEnabled = Prefs.cheats(a, id);

        cfg.saveSummary = SaveUi.backupLine(a, g);
        File sv = UserSaves.save(a, g);
        cfg.savePath = sv == null ? "" : sv.getPath();

        String lp = Pack.libraryProblem(new File(g.packDir), id);
        cfg.shaderStatus = lp == null ? "Готова (цепочка " + BuildConfig.NX_DMSH_VK_CHAIN + ")" : lp;
        cfg.extraEnv = Prefs.gameEnv(a, id);
        cfg.advancedCount = AdvancedSettings.count(a, id);
        cfg.canPrepare = Ondevice.isDump(new File(g.gameDir)) && prof != null;
        cfg.canPinShortcut = prof != null && Shortcuts.supported(a);
        return cfg;
    }

    @Override public void pickGameDriver(NxModels.GameItem item, Runnable onChanged) {
        List<GpuDriver.Info> inst = GpuDriver.installed(a);
        String cur = GpuDriver.choice(a, item.titleId);
        List<String> labels = new ArrayList<>();
        labels.add("По умолчанию (как в разделе Драйверы)");
        labels.add("Системный Qualcomm Adreno 750");
        int checked = cur == null ? 0 : GpuDriver.SYSTEM.equals(cur) ? 1 : 0;
        for (int i = 0; i < inst.size(); i++) {
            GpuDriver.Info info = inst.get(i);
            labels.add(info.label());
            if (info.dir.getName().equals(cur)) checked = i + 2;
        }
        new dev.peanuts.ui.Sheet(a).setTitle("GPU драйвер · " + item.name)
                .setSingleChoiceItems(labels.toArray(new String[0]), checked, (d, w) -> {
                    if (w == 0) GpuDriver.choice(a, item.titleId, null);
                    else if (w == 1) GpuDriver.choice(a, item.titleId, GpuDriver.SYSTEM);
                    else GpuDriver.choice(a, item.titleId, inst.get(w - 2).dir.getName());
                    d.dismiss();
                    onChanged.run();
                })
                .setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameResolution(NxModels.GameItem item, Runnable onChanged) {
        Profile prof = Profile.of(item.titleId);
        List<ResPresets.Preset> presets = ResPresets.presets(prof);
        if (!presets.isEmpty()) {
            String[] labels = new String[presets.size() + 1];
            labels[0] = "По умолчанию";
            String cur = Prefs.resPreset(a, item.titleId);
            int checked = 0;
            for (int i = 0; i < presets.size(); i++) {
                labels[i + 1] = presets.get(i).label;
                if (presets.get(i).id.equals(cur)) checked = i + 1;
            }
            new dev.peanuts.ui.Sheet(a).setTitle("Разрешение · " + item.name)
                    .setSingleChoiceItems(labels, checked, (d, w) -> {
                        Prefs.resPreset(a, item.titleId, w == 0 ? null : presets.get(w - 1).id);
                        d.dismiss();
                        onChanged.run();
                    }).setNegativeButton("Отмена", null).show();
            return;
        }
        String[] labels = new String[Prefs.WINDOW_NAMES.length + 1];
        labels[0] = "По умолчанию (" + Prefs.windowName(Prefs.defaultWindow(a, item.titleId), true) + ")";
        System.arraycopy(Prefs.WINDOW_NAMES, 0, labels, 1, Prefs.WINDOW_NAMES.length);
        int checked = Prefs.ownWindow(a, item.titleId) ? 1 + Math.max(0, Arrays.asList(Prefs.WINDOWS).indexOf(Prefs.gameWindow(a, item.titleId))) : 0;
        new dev.peanuts.ui.Sheet(a).setTitle("Разрешение · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    Prefs.gameWindow(a, item.titleId, w == 0 ? null : Prefs.WINDOWS[w - 1]);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameConsoleMode(NxModels.GameItem item, Runnable onChanged) {
        String[] labels = {"По умолчанию", "Docked (ТВ, до 1080p)", "Handheld (портатив, до 720p)"};
        int checked = ScreenMode.own(a, item.titleId) ? ScreenMode.mode(a, item.titleId) + 1 : 0;
        new dev.peanuts.ui.Sheet(a).setTitle("Режим консоли · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    ScreenMode.set(a, item.titleId, w == 0 ? null : w - 1);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameResScale(NxModels.GameItem item, Runnable onChanged) {
        int[] qs = {2, 3, 4, 5, 6, 8};
        String[] labels = {"По умолчанию", "0.5x", "0.75x", "1x (нативное)", "1.25x", "1.5x", "2x"};
        int cur = ResScale.quarters(a, item.titleId);
        int checked = 0;
        if (ResScale.own(a, item.titleId)) {
            for (int i = 0; i < qs.length; i++) if (qs[i] == cur) checked = i + 1;
        }
        new dev.peanuts.ui.Sheet(a).setTitle("Масштаб рендера · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    ResScale.set(a, item.titleId, w == 0 ? null : qs[w - 1]);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameFpsCap(NxModels.GameItem item, Runnable onChanged) {
        int[] caps = Prefs.offeredCaps(a, item.titleId);
        if (caps.length == 0) caps = Prefs.FPS_CAPS;
        String[] labels = new String[caps.length + 1];
        labels[0] = "По умолчанию";
        boolean lim = Prefs.limited(item.titleId);
        int cur = lim ? Prefs.paceCap(a, item.titleId) : Prefs.fpsCap(a, item.titleId);
        int checked = 0;
        for (int i = 0; i < caps.length; i++) {
            labels[i + 1] = lim ? Prefs.paceLabel(caps[i]) : MainActivity.capLabel(caps[i]);
            if (Prefs.ownFpsCap(a, item.titleId) && caps[i] == cur) checked = i + 1;
        }
        final int[] finalCaps = caps;
        new dev.peanuts.ui.Sheet(a).setTitle("Лимит FPS · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    Prefs.fpsCap(a, item.titleId, w == 0 ? null : finalCaps[w - 1]);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameUpscaler(NxModels.GameItem item, Runnable onChanged) {
        if (Prefs.dlssGame(item.titleId)) {
            String[] labels = new String[DlssTune.MODE_NAMES.length + 1];
            labels[0] = "По умолчанию";
            System.arraycopy(DlssTune.MODE_NAMES, 0, labels, 1, DlssTune.MODE_NAMES.length);
            int checked = GameUpscaler.ownDlssMode(a, item.titleId) ? GameUpscaler.dlssMode(a, item.titleId) + 1 : 0;
            new dev.peanuts.ui.Sheet(a).setTitle("Апскейлер · " + item.name)
                    .setSingleChoiceItems(labels, checked, (d, w) -> {
                        GameUpscaler.dlssMode(a, item.titleId, w == 0 ? null : w - 1);
                        d.dismiss();
                        onChanged.run();
                    }).setNegativeButton("Отмена", null).show();
            return;
        }
        String[] labels = new String[GameUpscaler.MODES.length + 1];
        labels[0] = "По умолчанию";
        System.arraycopy(GameUpscaler.MODES, 0, labels, 1, GameUpscaler.MODES.length);
        int checked = GameUpscaler.ownMode(a, item.titleId) ? GameUpscaler.mode(a, item.titleId) + 1 : 0;
        new dev.peanuts.ui.Sheet(a).setTitle("Апскейлер · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    GameUpscaler.mode(a, item.titleId, w == 0 ? null : w - 1);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameDrs(NxModels.GameItem item, Runnable onChanged) {
        DrsSlider.dialog(a, item.name, Prefs.drs(a, item.titleId), null, false,
                w -> Prefs.drs(a, item.titleId, w), onChanged);
    }

    @Override public void pickGameCrt(NxModels.GameItem item, Runnable onChanged) {
        String[] labels = new String[CrtFilter.MODES.length + 1];
        labels[0] = "По умолчанию";
        System.arraycopy(CrtFilter.MODES, 0, labels, 1, CrtFilter.MODES.length);
        int checked = CrtFilter.ownMode(a, item.titleId) ? CrtFilter.mode(a, item.titleId) + 1 : 0;
        new dev.peanuts.ui.Sheet(a).setTitle("CRT-фильтр · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    CrtFilter.mode(a, item.titleId, w == 0 ? null : w - 1);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickGameLanguage(NxModels.GameItem item, Runnable onChanged) {
        String[] labels = new String[GameLanguage.CODES.length + 1];
        labels[0] = "По умолчанию (" + GameLanguage.label(Prefs.consoleLang(a), GameSettings.phoneTag()) + ")";
        System.arraycopy(GameLanguage.NAMES, 0, labels, 1, GameLanguage.NAMES.length);
        String cur = Prefs.ownGameLang(a, item.titleId);
        int checked = cur == null ? 0 : 1 + Math.max(0, Arrays.asList(GameLanguage.CODES).indexOf(cur));
        new dev.peanuts.ui.Sheet(a).setTitle("Язык игры · " + item.name)
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    Prefs.gameLang(a, item.titleId, w == 0 ? null : GameLanguage.CODES[w - 1]);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void openGameLsfg(NxModels.GameItem item, Runnable onChanged) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(a);
        File dll = Lsfg.find(a);
        Lsfg.rows(a, box, Lsfg.note + (dll != null ? "" : ". Укажите путь к Lossless.dll."), item.titleId, () -> {});
        Ui.sheet(a, "Генерация кадров · " + item.name, box)
                .setPositiveButton("Готово", null)
                .setOnDismissListener(d -> onChanged.run())
                .setNeutralButton("Выбрать Lossless.dll", (d, w) -> a.pickLosslessDll()).show();
    }

    @Override public void setGameBool(NxModels.GameItem item, String key, boolean val) {
        String id = item.titleId;
        switch (key) {
            case "stretch": Prefs.stretch(a, id, val); break;
            case "pin_threads": Prefs.pinThreads(a, id, val); break;
            case "pso_async": Prefs.psoAsync(a, id, val); break;
            case "ram_saver": Prefs.ramSaver(a, id, val); break;
            case "classic_rp": Prefs.classicPasses(a, id, val); break;
            case "instanced": Prefs.instancedDraws(a, id, val); break;
            case "rumble": Prefs.rumble(a, id, val); break;
            case "pause_return": Prefs.pauseOnReturn(a, id, val); break;
            case "cheats": Prefs.cheats(a, id, val); break;
        }
    }

    @Override public void setGameExtraEnv(NxModels.GameItem item, String envText) {
        Prefs.gameEnv(a, item.titleId, envText);
    }

    @Override public void openGameAdvanced(NxModels.GameItem item, Runnable onChanged) {
        a.openAdvanced(item.titleId, item.name);
    }

    @Override public void resetGameSettings(NxModels.GameItem item, Runnable onChanged) {
        Ui.confirmDanger(a, "Сбросить настройки?", "Все индивидуальные настройки «" + item.name + "» вернутся к значениям по умолчанию (Extra environment сохранится).",
                "Сбросить", () -> {
                    Prefs.resetGame(a, item.titleId);
                    onChanged.run();
                });
    }

    @Override public void backupGameSave(NxModels.GameItem item) { SaveUi.backup(a, findGame(item)); }
    @Override public void restoreGameSave(NxModels.GameItem item) { SaveUi.restoreList(a, findGame(item)); }
    @Override public void importGameSave(NxModels.GameItem item) { SaveUi.importPick(a, findGame(item)); }
    @Override public void deleteGameSave(NxModels.GameItem item) { SaveUi.delete(a, findGame(item)); }
    @Override public void openGameFolders(NxModels.GameItem item) { Folders.dialog(a, findGame(item)); }
    @Override public void exportGamePack(NxModels.GameItem item) { PackUi.exportPick(a, findGame(item)); }
    @Override public void importGamePack(NxModels.GameItem item) { PackUi.importPick(a, findGame(item)); }
    @Override public void pinGameShortcut(NxModels.GameItem item) { Shortcuts.pin(a, findGame(item)); }

    @Override public void openGameMods(NxModels.GameItem item) {
        ScrollView sv = new ScrollView(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(dev.peanuts.settings.ModsSection.view(a, item.titleId, item.name, item.gameDir, item.packDir));
        sv.addView(box);
        Ui.sheet(a, "Моды · " + item.name, sv).setPositiveButton("Закрыть", null).show();
    }

    @Override public void openGameCheats(NxModels.GameItem item) {
        CheatsUi.sheet(a, findGame(item), a::refresh);
    }

    @Override public void shareGameLog(NxModels.GameItem item) {
        dev.peanuts.ui.BuildLogUi.shareLog(a, item.titleId, item.name, null, () -> a.shareLogForTitle(item.titleId));
    }

    @Override public void showGameDetails(NxModels.GameItem item) {
        Game g = findGame(item);
        String lp = Pack.libraryProblem(new File(g.packDir), g.titleId);
        File sv = Folders.save(a, g);
        String info = "Title ID: " + g.titleId
                + "\nДамп: " + g.gameDir
                + "\nПак: " + g.packDir
                + "\nШейдеры: " + (lp == null ? "OK (" + BuildConfig.NX_DMSH_VK_CHAIN + ")" : lp)
                + "\nСохранения: " + (sv == null ? "не заданы" : sv.getPath());
        new dev.peanuts.ui.Sheet(a).setTitle("Технические детали · " + g.name)
                .setMessage(info).setPositiveButton("OK", null).show();
    }

    // ---- Builds Command Center ----

    @Override public NxModels.BuildsSnapshot loadBuilds() {
        NxModels.BuildsSnapshot snap = new NxModels.BuildsSnapshot();
        snap.keepScreenOn = Prefs.keepScreenPreparing(a);
        snap.onlyCharging = PeanutsPrefs.buildOnlyCharging(a);
        snap.overnight = PeanutsPrefs.buildOvernight(a);
        snap.socTempC = dev.peanuts.overlay.SocTemp.celsius();

        ActivityManager am = (ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            float gib = 1024f * 1024f * 1024f;
            snap.ramTotalGb = mi.totalMem / gib;
            snap.ramUsedGb = (mi.totalMem - mi.availMem) / gib;
        }

        String wait = BuildPipeline.waitReason();
        if (wait != null) snap.waitReason = translateWait(wait);

        BuildQueue q = BuildPipeline.queue(a);
        BuildQueue.Item running = q.running();
        if (running != null) {
            java.util.Map<String, Object> st = BuildPipeline.snapshot();
            int pct = st != null && st.get("percent") instanceof Number ? ((Number) st.get("percent")).intValue() : 0;
            String det = st != null && st.get("detail") != null ? String.valueOf(st.get("detail")) : "";
            int stg = mapStage(BuildPipeline.stage());
            long left = BuildPipeline.leftMs();
            String eta = left > 0 ? Job.etaText(left / 1000L) : "";
            snap.active = new NxModels.BuildJob(
                    running.titleId(), running.name(), "running", stg, stageName(stg),
                    pct, 0, 0, det, eta, "", true, false, true, false, running.id);
        } else {
            Job j = Ondevice.activeJob(a);
            if (j != null && !"done".equals(j.state()) && !j.state().isEmpty()) {
                int stepIdx = j.current();
                int mapped = stepIdx <= 1 ? 0 : stepIdx == 2 ? 1 : stepIdx == 3 ? 2 : 3;
                int pct = (int) Math.round(j.overall() * 100.0);
                boolean isRun = "running".equals(j.state());
                String eta = j.shadersEta() > 0 ? Job.etaText(j.shadersEta()) : "";
                snap.active = new NxModels.BuildJob(
                        j.titleId(), j.name(), j.state(), mapped, stageName(mapped),
                        pct, (int) j.shadersDone(), (int) j.shadersTotal(),
                        j.statusText(false), eta, j.error(),
                        isRun, !isRun, true, true, 0);
            }
        }

        for (BuildQueue.Item wi : q.waiting()) {
            snap.queue.add(new NxModels.BuildJob(
                    wi.titleId(), wi.name(), "waiting", 0, "В очереди", 0, 0, 0, "", "", "",
                    false, false, true, false, wi.id));
        }
        for (BuildQueue.Item si : q.stopped()) {
            snap.stopped.add(new NxModels.BuildJob(
                    si.titleId(), si.name(), "stopped", 0, "Остановлена", 0, 0, 0, "", "", si.message,
                    false, false, false, false, si.id));
        }
        return snap;
    }

    private static int mapStage(int buildHistoryStage) {
        if (buildHistoryStage <= 1) return 0;
        if (buildHistoryStage == 2) return 1;
        if (buildHistoryStage == 3) return 2;
        return 3;
    }

    private static String stageName(int idx) {
        switch (idx) {
            case 0: return "Пересборка кода игры";
            case 1: return "Поиск и разбор шейдеров";
            case 2: return "Компиляция шейдеров для Adreno 750";
            default: return "Упаковка готового пака";
        }
    }

    private static String translateWait(String w) {
        switch (w) {
            case BuildQueue.WAIT_HEAT: return "Охлаждение телефона";
            case BuildQueue.WAIT_BATTERY: return "Низкий заряд батареи";
            case BuildQueue.WAIT_GAME: return "Идёт игра";
            case BuildQueue.WAIT_CHARGER: return "Ожидание зарядки";
            case BuildQueue.WAIT_NIGHT: return "Ночной режим (23:00–07:00)";
            default: return w;
        }
    }

    @Override public void pauseBuild(NxModels.BuildJob job) {
        if (job.isOndevice) Ondevice.pauseActive(a);
        else BuildPipeline.pause(a);
    }

    @Override public void resumeBuild(NxModels.BuildJob job) {
        if (job.isOndevice) Ondevice.resumeActive(a);
        else BuildPipeline.release(a);
    }

    @Override public void cancelBuild(NxModels.BuildJob job) {
        if (job.isOndevice) Ondevice.manageActive(a);
        else if (job.queueId > 0 && "waiting".equals(job.state)) BuildPipeline.remove(a, job.queueId);
        else BuildPipeline.cancel(a);
    }

    @Override public void dismissStoppedBuild(NxModels.BuildJob job) {
        if (job.queueId > 0) BuildPipeline.remove(a, job.queueId);
    }

    @Override public void shareBuildLog(String titleId) {
        dev.peanuts.ui.BuildLogUi.shareLog(a, titleId, titleId, null, () -> a.shareLogForTitle(titleId));
    }

    @Override public void setBuildPref(String key, boolean val) {
        switch (key) {
            case "keep_screen": Prefs.keepScreenPreparing(a, val); break;
            case "only_charging": PeanutsPrefs.buildOnlyCharging(a, val); BuildPipeline.lookAgain(a); break;
            case "overnight": PeanutsPrefs.buildOvernight(a, val); BuildPipeline.lookAgain(a); break;
        }
    }

    // ---- Adreno 750 GPU Drivers Hub ----

    @Override public List<NxModels.DriverItem> loadDrivers() {
        List<NxModels.DriverItem> list = new ArrayList<>();
        GpuDriver.Info selected = GpuDriver.selected(a);
        list.add(new NxModels.DriverItem("", "Qualcomm Adreno 750 (Системный)", "Сток Android 14/15", "Qualcomm",
                null, true, selected == null, false));
        for (GpuDriver.Info info : GpuDriver.installed(a)) {
            boolean isSel = selected != null && selected.dir.equals(info.dir);
            String bad = GpuDriver.problemText(a, info);
            list.add(new NxModels.DriverItem(info.dir.getName(), info.name, info.version, info.vendor, bad,
                    false, isSel, GpuDriver.recommended(info)));
        }
        return list;
    }

    @Override public void selectGlobalDriver(NxModels.DriverItem driver, Runnable onChanged) {
        if (driver.system) {
            GpuDriver.select(a, null);
        } else {
            for (GpuDriver.Info info : GpuDriver.installed(a)) {
                if (info.dir.getName().equals(driver.id)) { GpuDriver.select(a, info); break; }
            }
        }
        Toast.makeText(a, "Выбран драйвер: " + driver.name, Toast.LENGTH_SHORT).show();
        onChanged.run();
    }

    @Override public void installDriverZip() {
        a.pickDriverZip();
    }

    @Override public void downloadDriverOnline() {
        DriverFetch.dialog(a, MainActivity.PICK_DRIVER_CODE);
    }

    @Override public void removeDriver(NxModels.DriverItem driver, Runnable onChanged) {
        for (GpuDriver.Info info : GpuDriver.installed(a)) {
            if (info.dir.getName().equals(driver.id)) {
                Ui.confirmDanger(a, "Удалить " + info.label() + "?",
                        "Будет удалена копия драйвера внутри приложения. Игры и сохранения останутся на месте.",
                        "Удалить", () -> {
                            boolean wasSel = GpuDriver.selected(a) != null && GpuDriver.selected(a).dir.equals(info.dir);
                            DriverZip.deleteTree(info.dir);
                            if (wasSel) GpuDriver.select(a, null);
                            onChanged.run();
                        });
                return;
            }
        }
    }

    @Override public void openReadinessCheck() {
        a.startActivityForResult(new Intent(a, ReadinessActivity.class), ReadinessActivity.REQUEST);
    }

    @Override public void openGraphicsSelftest() {
        a.startActivity(new Intent(a, SelftestActivity.class));
    }

    // ---- System Settings ----

    @Override public NxModels.SystemSnapshot loadSystem() {
        NxModels.SystemSnapshot s = new NxModels.SystemSnapshot();
        s.buildId = Prefs.buildId();
        s.buildTag = Prefs.buildTag(a);
        s.activeDriver = activeDriverShort();
        s.defaultResolution = Prefs.windowName(Prefs.window(a), true);
        s.defaultConsoleMode = ScreenMode.globalLabel(a);
        int q = ResScale.global(a);
        s.defaultResScale = (q / 4.0f == (int) (q / 4.0f) ? (q / 4) + "x" : (q / 4.0f) + "x");
        s.defaultFpsCap = MainActivity.capLabel(Prefs.fpsCap(a));
        String up = GameUpscaler.MODES[GameUpscaler.mode(a)];
        s.defaultUpscaler = up.contains(" (") ? up.substring(0, up.indexOf(" (")) : up;
        s.defaultDrs = Prefs.DRS_NAMES[Prefs.drs(a)];
        s.defaultCrt = CrtFilter.label(CrtFilter.mode(a));
        s.lsfgSummary = !BuildConfig.NX_LSFG ? "Недоступно" : Lsfg.on(a) ? "Вкл · " + Lsfg.multiplier(a) + "x" : "Выкл";
        s.overlayOn = Prefs.overlay(a);
        s.overlaySummary = s.overlayOn ? "Вкл" : "Выкл";
        s.controllersSummary = dev.peanuts.controllers.ControllersActivity.summary(a);
        s.rotationLabel = Prefs.ROTATION_NAMES[Prefs.rotation(a)];
        s.padPanelLabel = PadPanel.OPEN_NAMES[Prefs.panelPad(a)];
        s.consoleLangLabel = GameLanguage.label(Prefs.consoleLang(a), GameSettings.phoneTag());
        s.timeOfDayLabel = TimeOfDay.label(a);
        s.usersSummary = UsersUi.summary(a);
        s.advancedCount = AdvancedSettings.count(a, null);
        s.pinThreads = Prefs.pinThreads(a);
        s.keepScreenPreparing = Prefs.keepScreenPreparing(a);
        s.hasAllFilesAccess = Environment.isExternalStorageManager();
        s.hasKeys = PeanutsPrefs.hasKeys(a);
        s.hasFonts = PeanutsPrefs.hasFonts(a);
        s.directNsp = PeanutsPrefs.directNsp(a);
        List<String> gDirs = NxPeanutsLibrary.gameDirs(a);
        List<String> aDirs = NxPeanutsLibrary.addonDirs(a);
        s.gameDirsCount = gDirs.size();
        s.addonDirsCount = aDirs.size();
        if (!gDirs.isEmpty()) {
            StringBuilder sb = new StringBuilder(gDirs.get(0));
            if (gDirs.size() > 1) sb.append(" (+").append(gDirs.size() - 1).append(")");
            if (!aDirs.isEmpty()) sb.append(" · DLC: ").append(aDirs.size());
            s.gameDirsSummary = sb.toString();
        }
        s.firmwareStatus = NxPeanutsLibrary.firmwareStateText();
        s.testerRows = Prefs.testerRows(a);
        s.adbControlVisible = BuildConfig.NX_RELEASE;
        s.adbControlOn = Prefs.adbControl(a);
        s.supportedGamesCount = Profile.all().size();
        return s;
    }

    @Override public void pickDefaultResolution(Runnable onChanged) { a.pickDefaultResolutionDialog(onChanged); }

    @Override public void pickDefaultConsoleMode(Runnable onChanged) {
        new dev.peanuts.ui.Sheet(a).setTitle("Режим консоли по умолчанию")
                .setSingleChoiceItems(new String[] {"Для каждой игры свой", "Docked (ТВ, до 1080p)", "Handheld (портатив, до 720p)"},
                        ScreenMode.global(a) + 1, (d, w) -> {
                            ScreenMode.global(a, w - 1);
                            d.dismiss();
                            onChanged.run();
                        }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickDefaultResScale(Runnable onChanged) {
        int[] qs = {2, 3, 4, 5, 6, 8};
        String[] labels = {"0.5x", "0.75x", "1x (нативное)", "1.25x", "1.5x", "2x"};
        int cur = ResScale.global(a), checked = 2;
        for (int i = 0; i < qs.length; i++) if (qs[i] == cur) checked = i;
        new dev.peanuts.ui.Sheet(a).setTitle("Масштаб рендера по умолчанию")
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    ResScale.global(a, qs[w]);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickDefaultFpsCap(Runnable onChanged) { a.pickDefaultFpsCapDialog(onChanged); }

    @Override public void pickDefaultUpscaler(Runnable onChanged) {
        new dev.peanuts.ui.Sheet(a).setTitle("Апскейлер по умолчанию")
                .setSingleChoiceItems(GameUpscaler.MODES, GameUpscaler.mode(a), (d, w) -> {
                    GameUpscaler.modeDefault(a, w);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickDefaultDrs(Runnable onChanged) {
        DrsSlider.dialog(a, "", Prefs.drs(a), null, true, w -> Prefs.drsDefault(a, w), onChanged);
    }

    @Override public void pickDefaultCrt(Runnable onChanged) {
        new dev.peanuts.ui.Sheet(a).setTitle("CRT-фильтр по умолчанию")
                .setSingleChoiceItems(CrtFilter.MODES, CrtFilter.mode(a), (d, w) -> {
                    CrtFilter.modeDefault(a, w);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void openDefaultLsfg(Runnable onChanged) { a.openFrameGenDialog(onChanged); }
    @Override public void openOverlaySettings(Runnable onChanged) { a.openOverlayDialog(onChanged); }

    @Override public void setSystemBool(String key, boolean val, Runnable onChanged) {
        switch (key) {
            case "pin_threads": Prefs.pinThreadsDefault(a, val); break;
            case "direct_nsp": PeanutsPrefs.directNsp(a, val); break;
            case "tester_rows": Prefs.testerRows(a, val); break;
            case "adb_control": Prefs.adbControl(a, val); break;
        }
        onChanged.run();
    }

    @Override public void openControllers() { dev.peanuts.controllers.ControllersActivity.open(a); }
    @Override public void openTouchControls() { TouchPage.open(a); }

    @Override public void pickRotation(Runnable onChanged) {
        new dev.peanuts.ui.Sheet(a).setTitle("Ориентация игрового экрана")
                .setSingleChoiceItems(Prefs.ROTATION_NAMES, Prefs.rotation(a), (d, w) -> {
                    Prefs.rotation(a, w);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickPadPanel(Runnable onChanged) {
        new dev.peanuts.ui.Sheet(a).setTitle("Открытие меню паузы геймпадом")
                .setSingleChoiceItems(PadPanel.OPEN_NAMES, Prefs.panelPad(a), (d, w) -> {
                    Prefs.panelPad(a, w);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void pickConsoleLanguage(Runnable onChanged) {
        String[] labels = new String[GameLanguage.CODES.length + 1];
        labels[0] = GameLanguage.label(null, GameSettings.phoneTag());
        System.arraycopy(GameLanguage.NAMES, 0, labels, 1, GameLanguage.NAMES.length);
        String cur = Prefs.consoleLang(a);
        int checked = cur == null ? 0 : 1 + Math.max(0, Arrays.asList(GameLanguage.CODES).indexOf(cur));
        new dev.peanuts.ui.Sheet(a).setTitle("Язык консоли")
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    Prefs.consoleLang(a, w == 0 ? null : GameLanguage.CODES[w - 1]);
                    d.dismiss();
                    onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void openTimeOfDay(Runnable onChanged) { TimeOfDay.dialog(a, onChanged); }
    @Override public void openUsers(Runnable onChanged) { UsersUi.dialog(a, onChanged); }
    @Override public void openGlobalAdvanced(Runnable onChanged) { a.openAdvanced(null, null); }
    @Override public void openFolders() { Folders.dialog(a); }
    @Override public void openStorageCleanup() { StorageUi.dialog(a); }
    @Override public void pickProdKeys() { dev.peanuts.ui.LibrarySettings.pickKeys(a); }
    @Override public void pickFirmwareFolder() { dev.peanuts.ui.LibrarySettings.pickFirmwareSource(a); }
    @Override public void shareNewestLog() { dev.peanuts.ui.BuildLogUi.shareLog(a, a::shareNewestRunLog); }
    @Override public void checkUpdates() { Updater.checkNow(a); }
    @Override public void openWiki() { a.openLink(MainActivity.WIKI_URL); }

    @Override public void showSupportedGames() {
        StringBuilder sb = new StringBuilder();
        for (Profile p : Profile.all()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("• ").append(p.name).append(" (").append(p.titleId).append(")");
        }
        new dev.peanuts.ui.Sheet(a).setTitle("Поддерживаемые игры (" + Profile.all().size() + ")")
                .setMessage(sb.toString()).setPositiveButton("OK", null).show();
    }
}
