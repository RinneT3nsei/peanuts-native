package dev.nxnative.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The launcher. Two pages in one activity (so every picker's result comes back here): Home, the short path to playing (pick your dump, prepare it, Play), and Settings
 * (the defaults of every game, GPU driver, folders, the Readiness check, the self-test, logs, the build), opened with the gear in Home's header; Back returns to Home.
 * <p>
 * Home: the All files access card while it is missing, a game being prepared (Ondevice: shown while there is a job), then the games, each a square tile (TileGrid) with its letter or icon, name,
 * state chip and warning badge, no button: a tap opens the game's page (GameSettings: its settings, saves, folders, Prepare again, removal; Play in its header);
 * a state that needs an action (Prepare, Pick it again) is done by tapping its chip. A controller works as in the in-game panel (PadFocus). With no game, a single card says what to do and has Add game. "Add game" takes a dump folder or .nup of any game this APK has a profile for
 * (Profile: one host per game), or a folder that holds several (all added, one summary: addAll): the best pack PackFind finds (the picked pack folder, the app's,
 * beside the game, &lt;id&gt;-work/&lt;any&gt; up to three folders above it) is used when it fits or only needs the automatic shader update, else the app offers to
 * prepare one on the phone (or a card with Prepare, from a folder of games). A game without a profile in this APK is refused with a sentence (Profile.missing),
 * never started.
 * <p>
 * Each page sits in one ScrollView over the drifting bananas, so it scrolls on any screen (the folded phone's outer display, landscape, a split window), at a
 * readable width, centered on a wide window. The activity handles rotation itself (configChanges), so a size change builds the page again (onConfigurationChanged).
 */
public final class MainActivity extends Activity {
    private static final int PICK_GAME = 1, PICK_PACK = 2, PICK_DLL = 3, PICK_DRIVER = 4, PICK_NUP = 5, PICK_NUP_HERE = 6;
    static final int PICK_DRIVER_CODE = PICK_DRIVER;

    private final List<Game> games = new ArrayList<>();
    private FrameLayout rootFrame;
    private dev.galaxynx.ui.NxShell shell;
    private FrameLayout advancedOverlay;
    private boolean resumed, settingsPage;
    private boolean advancedOpen;
    private String advancedTitleId, advancedName;
    private Game settingsGame;
    private boolean merged;
    private File pendingGame;
    private String pendingId;
    private File pendingPackPick;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Prefs.dropXboxSwap(this);
        getWindow().setNavigationBarContrastEnforced(false);
        getWindow().setStatusBarContrastEnforced(false);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(dev.galaxynx.ui.NxTheme.BG_VOID);
        shell = new dev.galaxynx.ui.NxShell(this, new NxMainBridge(this));
        rootFrame.addView(shell, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        advancedOverlay = new FrameLayout(this);
        advancedOverlay.setBackgroundColor(dev.galaxynx.ui.NxTheme.BG_VOID);
        advancedOverlay.setVisibility(View.GONE);
        rootFrame.addView(advancedOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootFrame);
        Ondevice.attachHeadless(this);
        PadFocus.watch(getWindow());
        dev.peanuts.ui.NxPeanutsLibrary.setChangeListener(() -> runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed() && shell != null) shell.refreshAll();
        }));

        if (saved == null) {
            setIntent(gated(getIntent()));
            fromIntent(getIntent());
            if (!dev.peanuts.GameReturn.back(this, getIntent())) dev.peanuts.users.WhoPlaysActivity.appOpened(this, getIntent());
        }
        GpuGl.probe(this, () -> { if (!isFinishing() && shell != null) shell.refreshAll(); });
        Updater.onStart(this);
        dev.peanuts.ctl.Ctl.attach(this);
        dev.peanuts.ctl.Ctl.screen();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (shell != null) out.putInt("nx_tab", shell.currentTab());
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (shell != null) shell.onConfigUpdated(c);
    }

    private boolean onHome() { return !advancedOpen && (shell == null || shell.currentTab() == dev.galaxynx.ui.NxShell.TAB_LIBRARY); }

    /** Opens the searchable Advanced engine-flags page cleanly over NxShell. */
    void openAdvanced(String titleId, String name) {
        advancedOpen = true;
        advancedTitleId = titleId;
        advancedName = name;
        advancedOverlay.removeAllViews();
        LinearLayout content = Ui.page(this, advancedOverlay, 900);
        AdvancedPage.build(this, content, advancedTitleId, advancedName, this::closeAdvanced);
        advancedOverlay.setVisibility(View.VISIBLE);
    }

    private void closeAdvanced() {
        advancedOpen = false;
        advancedOverlay.removeAllViews();
        advancedOverlay.setVisibility(View.GONE);
        if (shell != null) shell.refreshAll();
    }

    private void page(boolean settings) {
        if (advancedOpen) closeAdvanced();
        settingsPage = settings;
        settingsGame = null;
        if (shell != null) shell.selectTab(settings ? dev.galaxynx.ui.NxShell.TAB_SYSTEM : dev.galaxynx.ui.NxShell.TAB_LIBRARY);
    }

    void openBuildsTab() {
        if (advancedOpen) closeAdvanced();
        if (shell != null) shell.selectTab(dev.galaxynx.ui.NxShell.TAB_BUILDS);
    }

    void reopenSetupWizard() {
        if (advancedOpen) closeAdvanced();
        if (shell != null) shell.openSetupWizard();
    }

    void gameSettings(Game g) {
        if (advancedOpen) closeAdvanced();
        settingsGame = g;
        if (shell != null && g != null) {
            dev.galaxynx.ui.NxModels.GameItem it = new dev.galaxynx.ui.NxModels.GameItem(g.titleId, g.name, g.gameDir, g.packDir, g.used);
            shell.openGameHub(it, 0);
        }
    }

    void gameSettingsAgainFor(String titleId) {
        if (!isFinishing() && settingsGame != null && settingsGame.titleId.equals(titleId) && shell != null) shell.refreshAll();
    }

    void gameSettingsTop() {
        if (shell != null) shell.refreshAll();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (!advancedOpen && shell != null && shell.handleKey(e)) return true;
        int k = e.getKeyCode();
        if (PadFocus.isBack(k) && advancedOpen) {
            if (e.getAction() == KeyEvent.ACTION_UP) closeAdvanced();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (ReleasePage.back(this)) return;
        if (advancedOpen) { closeAdvanced(); return; }
        if (shell != null && shell.handleBack()) return;
        super.onBackPressed();
    }

    private void build() {
        if (shell != null) shell.refreshAll();
        dev.peanuts.ctl.Ctl.screen();
    }

    static final String WIKI_URL = "https://github.com/igawa6/peanuts-native/tree/main/peanuts-docs/players/faq";

    private void refreshSettings() {
        if (shell != null) shell.refreshAll();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && shell != null) shell.refreshAll();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (dev.peanuts.GameReturn.back(this, i)) return;
        fromIntent(i);
        dev.peanuts.ctl.Ctl.attach(this);
    }

    private void fromIntent(Intent i) {
        i = gated(i);
        ProgramSwitchActivity.Handoff switched = ProgramSwitchActivity.take(i);
        if (switched != null) { startWithDriver(switched.game, switched); return; }
        if (i.hasExtra("game") || i.hasExtra("add_game") || i.hasExtra("ondevice_dump") || i.hasExtra("ondevice_pause")) page(false);
        Ondevice.fromIntent(this, i);
        if (i.hasExtra(dev.peanuts.build.BuildPipeline.OPEN_BUILDS)) openBuildsTab();
        GpuDriver.fromIntent(this, i);
        if (!BuildConfig.NX_RELEASE && i.getBooleanExtra("release_page_sample", false)) Updater.popup(this, ReleasePage.sample(this));
        PackUi.fromIntent(this, i);
        String fg = i.getStringExtra("frontend_game");
        if (fg != null) { fromFrontend(new File(fg)); return; }
        String ag = i.getStringExtra("add_game");
        if (ag != null) { if (!needAccess(new File(ag))) gamePicked(new File(ag)); return; }
        String game = i.getStringExtra("game");
        if (game == null) return;
        File dir = new File(game);
        String id;
        try { id = Pack.playableIdOf(dir); } catch (IOException e) { error(e.getMessage()); return; }
        String p = i.getStringExtra("pack");
        File pack = p != null ? new File(p) : Folders.packFor(this, dir, id);
        if (pack == null) { error("No pack found for " + id + " next to " + game + "."); return; }
        if (!addWithPack(dir, id, pack)) return;
        String save = i.getStringExtra("save");
        if (save != null) Prefs.folder(this, "save_" + id, new File(save).getPath());
        if (i.getBooleanExtra("run", false)) for (Game g : Game.load(this)) if (GameList.samePath(g.gameDir, dir.getPath())) { launch(g); break; }
    }

    private Intent gated(Intent i) {
        if (i == null || Prefs.adbControl(this)) return i;
        List<String> asked = AdbControl.asked(i::hasExtra);
        if (asked.isEmpty()) return i;
        android.util.Log.w("nxnative", "launcher intent from " + getReferrer() + " with " + asked + " ignored: ADB control is off");
        if (!dev.peanuts.smooth.DevView.plain(this)) dev.peanuts.ui.Toasts.makeText(this, "A command from another app was ignored (ADB control is off)", Toast.LENGTH_LONG).show();   // PEANUTS: Developer view off: the log only
        Intent out = new Intent(i);
        for (String k : asked) out.removeExtra(k);
        return out;
    }

    private void fromFrontend(File game) {
        page(false);
        refresh();
        if (needAccess(game)) return;
        for (Game g : Game.load(this)) if (GameList.samePath(g.gameDir, game.getPath())) { launch(g); return; }
        gamePicked(game);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (!merged) {
            List<Game> cur = Game.load(this);
            if (cur.size() > 1) {
                merged = true;
                new Thread(() -> { if (Game.collapse(this)) runOnUiThread(() -> { if (!isFinishing()) refresh(); }); }, "nx-list-merge").start();
            }
        }
        onResumeViews();
        Ondevice.resume(this);
        Updater.resume(this);
        dev.peanuts.ui.LibrarySettings.resume(this);
        ExitWatch.resume(this);
        dev.peanuts.play.PlayMode.renew(this);
        if (shell != null) shell.onResumeHost();
    }

    private void onResumeViews() {
        if (shell != null) shell.refreshAll();
    }

    @Override protected void onPause() {
        resumed = false;
        if (shell != null) shell.onPauseHost();
        Ondevice.pause(this);
        ExitWatch.pause();
        super.onPause();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    void refresh() {
        games.clear();
        games.addAll(Game.load(this));
        if (shell != null) shell.refreshAll();
    }

    /** Why a game cannot start as it is, and whether Prepare fixes it (also used by NxMainBridge). */
    static final class Problem {
        final String label;
        final boolean prepare;
        boolean shadersOnly;
        boolean playable;
        boolean legacy;
        boolean anyway;
        boolean resume;
        boolean repick;
        File saveGone;
        String savesFolder;
        String reason = "";
        String detail = "";

        Problem(String label, boolean prepare) { this.label = label; this.prepare = prepare; }
    }

    Problem evaluateProblem(Game g) { return problem(g); }

    /** The card's short state when the game cannot start as it is; null when it can */
    private Problem problem(Game g) {
        File pd = new File(g.packDir), gd = new File(g.gameDir);
        File saveGone = Folders.goneSave(this, g);
        if (saveGone != null) {   // a picked save folder that is gone: the start would make a new empty save there, so it asks first
            Problem s = new Problem("Save folder gone", false);
            s.saveGone = saveGone;
            s.reason = GameFile.saveGoneText(saveGone.getName());
            s.detail = saveGone.getPath();
            return s;
        }
        String sf = Folders.savesFolderProblem(this, g);
        if (sf != null) {   // PEANUTS: the saves folder out of reach: the start would refuse, so the card says it before Play
            Problem s = new Problem(DefaultSaves.unreachable(this, dev.peanuts.PeanutsPrefs.saveDir(this)) != null ? "Saves folder out of reach" : "Game's save folder gone", false);   // (only this game's folder gone: the dialog's own title)
            s.savesFolder = sf;
            s.reason = sf;
            s.detail = String.valueOf(dev.peanuts.PeanutsPrefs.saveDir(this));
            return s;
        }
        String gone = gone(g);
        if (gone != null) {   // deleted, moved, renamed (or, for a .nup used where it is, its permission taken back): nothing else can be told
            Problem s = new Problem("Game file gone", false);
            s.repick = true;
            s.reason = GameFile.goneText(gd.getName());
            s.detail = gone;
            return s;
        }
        boolean dump = Ondevice.isDump(gd);
        Pack p;
        String readError = null;
        try { p = Pack.read(pd); } catch (IOException e) { p = null; readError = e.getMessage(); }
        String unfinished = p == null ? null : p.unfinishedModule();
        if (p == null || unfinished != null) {
            // Why it needs preparing, so the card does not only say "Needs preparing": no pack yet, one that cannot be read, code left unfinished, or a Prepare that
            // stopped part way (its job beside the dump: the button continues it rather than asking to start over)
            Job j = stoppedJob(gd, g.titleId);
            Problem s = new Problem(j != null ? "Build not finished" : dump ? "Not built yet" : p == null ? "No build" : "Build unfinished", dump || j != null);   // PEANUTS: build text in the player's words (0.1.8)
            s.resume = j != null;
            s.reason = dump || j != null ? PrepareText.needsPreparing(pd.isDirectory() && readError != null && new File(pd, "pack.tsv").isFile(), unfinished != null, j != null)
                    : "This game has no build that fits, and these game files cannot be built from here. Pick a build on the game page under Folders.";
            s.detail = (j != null ? j.statusText(false) + "\n\n" : "") + (readError != null ? readError : unfinished + ".android.key is missing: the rewrite of " + unfinished + " did not finish.")
                    + "\nPack: " + pd + (j != null ? "\n" + j.errorDetail() : "");
            return s;
        }
        if (PackCheck.rewriting(this, pd, gd, p.titleId) != null) return new Problem("Preparing…", false);
        BuildCheck.Result b = BuildCheck.build(p, gd);
        if (!b.ok()) {
            android.util.Log.w("nxnative", g.titleId + " " + g.gameDir + " with pack " + g.packDir + ": " + b.label() + ": " + b.detail);
            Problem s = new Problem(b.label(), dump && (b.kind == BuildCheck.Kind.OTHER_BUILD || b.kind == BuildCheck.Kind.MISSING));   // Prepare makes a pack of the dump's build; it cannot fix unreadable files, an unsupported build or another version's data
            s.anyway = b.kind == BuildCheck.Kind.UNSUPPORTED || b.kind == BuildCheck.Kind.ROMFS;
            s.reason = s.anyway ? "Untested: it may not start or may crash. Play asks first." : s.prepare ? "The pack is for another update of this game. Prepare again rewrites the game's code (a few minutes; shaders are kept)." : "";
            s.detail = b.message + "\n\n" + b.detail + "\nPack: " + pd;
            return s;
        }
        if (Pack.libraryProblem(pd, g.titleId) != null) {
            Problem s = new Problem("Shaders needed", dump);
            s.shadersOnly = true;
            s.playable = Pack.playableLibrary(pd, g.titleId) != null;
            s.legacy = !s.playable && Pack.legacyLibrary(pd, g.titleId) != null;
            if (!s.playable && !s.legacy) {
                int delta = Ondevice.deltaShaders(pd, g.titleId);
                Profile prof = Profile.of(g.titleId);
                if (dump && delta == 0) {
                    s.reason = "Shaders up to date: nothing to translate.";
                } else if (dump && delta > 0 && prof != null) {
                    s.reason = String.format(Locale.getDefault(), "Translating %,d new shaders (the other %,d are reused; code is kept).", delta, prof.shaderTotal - delta);
                } else {
                    s.reason = dump ? "This app version needs new shaders. Prepare shaders translates them from your dump (the game's code is kept)." : "The pack has no shaders for this app version.";
                }
                s.detail = Pack.libraryProblem(pd, g.titleId);
            }
            return s;
        }
        return null;
    }

    /** Why a game's file or folder is gone, for Details; null when it is there (or cannot be told: no All files access for a game read by its path) */
    String gone(Game g) {
        File gd = new File(g.gameDir);
        if (PickedNup.is(this, g.gameDir)) return PickedNup.problem(this, gd);
        boolean readable = Environment.isExternalStorageManager() || CopyPlan.inApp(AppStorage.root(this), g.gameDir);
        return GameFile.gone(gd.exists(), readable) ? gd.getPath() + " is not there." : null;
    }

    /** A Prepare of this dump that stopped part way (its job.json beside the dump, not done), else null */
    private static Job stoppedJob(File dump, String titleId) {
        File f = Job.fileOf(DumpCheck.workOf(dump, titleId));
        try {
            Job j = f.isFile() ? Job.read(f) : null;
            return j != null && !"done".equals(j.state()) && !j.state().isEmpty() ? j : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** The game's Manage sheet, also from its progress card while it is being prepared (Ondevice) */
    void manageGame(Game g) { gameSettings(g); }

    /** The optional shader update from the game's page: Home, then Prepare (Ondevice asks first and says what it will make) */
    // PEANUTS: the card's Update shaders opens this fork's build sheet, as the Build again row does (upstream: Ondevice.prepare(this, new File(g.gameDir), true)): a build
    // from the sheet keeps the pack's note, its companion and its builds with mods in step (dev.peanuts.build.Prepare), which upstream's own Prepare card does not know
    void updateShaders(Game g) {
        Runnable sheet = () -> { if (isFinishing() || isDestroyed()) return; page(false); dev.peanuts.ui.GameSheet.open(this, g.titleId); };
        if (dev.peanuts.build.ShaderUpgradeUi.before(this, g.titleId, new File(g.packDir), shaderInputs(g.titleId), false, sheet)) return;   // PEANUTS: an in-place upgrade first (seconds); the sheet then shows what is left
        sheet.run();
    }

    /** A game's page (a tap or long press on its tile; GameSettings): its settings, saves and storage under tabs, Play in its header */
    private void manage(Game g) { GameSettings.open(this, g); }

    /**
     * A game's page, its Saves tab (save backups in &lt;Switch2&gt;/save-backups/&lt;id&gt;/, verified; a restore backs up the current save first: SaveUi, SaveStore) or its
     * Storage tab: Prepare again from a dump, the pack as one .zip out and in (PackUi, PackZip: an import goes into the app's packs/&lt;id&gt; and is checked before
     * it replaces anything), its folders, the home screen shortcut, its log, its facts (title ID, folders) under a closed Details, and Remove from list apart at the
     * bottom (asked first; it deletes nothing on the storage). An action that works on Home's card (Prepare, Remove) goes back to Home first
     */
    void gameTab(LinearLayout content, Game g, boolean savesTab) {
        String noProfile = Profile.missing(g.titleId, g.name);
        if (savesTab) {
            UserSaves.picker(this, content, g);   // PEANUTS: whose save the rows work on, with two or more users (UserSaves, #422)
            LinearLayout saves = Ui.add(content, Ui.listCard(this), 16);
            saves.addView(new Ui.Setting(this, "💾", "Back up saves", v -> SaveUi.backup(this, g)).value(SaveUi.backupLine(this, g)).chevron(this).view);
            saves.addView(new Ui.Setting(this, "♻️", "Restore saves", v -> SaveUi.restoreList(this, g)).value("From a backup; the current save is backed up first").chevron(this).view);
            saves.addView(new Ui.Setting(this, "📥", "Import save", v -> SaveUi.importPick(this, g)).value("A .zip or a save folder").chevron(this).view);
            UserSaves.copyRow(this, saves, g);   // PEANUTS: Copy to another user
            saves.addView(new Ui.Setting(this, "🗑", "Delete save data", v -> SaveUi.delete(this, g)).value("Backed up first; the game starts from the beginning").chevron(this).view);   // PEANUTS
            File save = UserSaves.save(this, g);   // PEANUTS: the picked user's save (upstream: Folders.save)
            TextView where = Ui.add(content, Ui.small(this, "The save: " + (save != null ? save.getPath() : "not set")), 6);
            UserSaves.where(where, g);   // PEANUTS: kept on the picked user's
            where.setTextSize(12);
            where.setTextIsSelectable(true);
            where.setPadding(dp(4), 0, dp(4), 0);
            return;
        }
        // What the dump holds: base, updates, DLC (DumpLayout.contents, read off the main thread: a .nup's TOC is hashed)
        Ui.add(content, Ui.section(this, "Game files"), 16);
        LinearLayout files = Ui.add(content, Ui.listCard(this), 6);
        TextView reading = Ui.small(this, "Reading the game files…");
        reading.setPadding(dp(10), dp(10), dp(10), dp(10));
        files.addView(reading);
        new Thread(() -> {
            List<DumpLayout.Item> items = DumpLayout.contents(new File(g.gameDir), Profile.of(g.titleId));
            runOnUiThread(() -> {
                if (isFinishing()) return;
                files.removeAllViews();
                for (DumpLayout.Item it : items) {
                    String emoji = it.kind.equals("base") ? "🎮" : it.kind.equals("update") ? "⬆️" : it.kind.equals("dlc") ? "🧩" : "⚠️";
                    Ui.Setting s = new Ui.Setting(this, emoji, it.title, null).value(it.detail);
                    if (it.kind.equals("problem")) s.status(it.title);
                    s.view.setClickable(false);
                    s.view.setFocusable(false);
                    files.addView(s.view);
                }
                dev.peanuts.ui.Feel.added(files);   // PEANUTS: the rows read off the main thread fade in
            });
        }, "nx-game-files").start();
        Ui.add(content, Ui.section(this, "Pack"), 16);
        LinearLayout pack = Ui.add(content, Ui.listCard(this), 6);
        if (Ondevice.isDump(new File(g.gameDir)) && noProfile == null)
            pack.addView(new Ui.Setting(this, "🔁", "Prepare again", v -> { page(false); Ondevice.prepare(this, new File(g.gameDir), true); }).value("Remakes what does not fit").chevron(this).view);
        if (Ondevice.shows(g))   // its card is the progress card: the job's own Manage (Forget, the deletes)
            pack.addView(new Ui.Setting(this, "⏳", "Preparing", v -> { page(false); Ondevice.manageJob(this); }).value("Forget the job or delete its files").chevron(this).view);
        pack.addView(new Ui.Setting(this, "📦", "Export pack…", v -> PackUi.exportPick(this, g)).value("One .zip, into a folder you pick").chevron(this).view);
        if (noProfile == null)
            pack.addView(new Ui.Setting(this, "📲", "Import pack…", v -> PackUi.importPick(this, g)).value("A .zip or a pack folder").chevron(this).view);
        pack.addView(new Ui.Setting(this, "📁", "Folders", v -> Folders.dialog(this, g)).value("Game, pack and save folders").chevron(this).view);
        Ui.add(content, Ui.section(this, "More"), 16);
        LinearLayout more = Ui.add(content, Ui.listCard(this), 6);
        CharSequence played = dev.peanuts.launch.PlayTime.line(this, g.titleId); if (played != null) more.addView(new Ui.Setting(this, "⏱️", "Played", null).value(played).view);   // PEANUTS: total play time (dev.peanuts.launch.PlayTime)
        if (noProfile == null && Shortcuts.supported(this))
            more.addView(new Ui.Setting(this, "🏠", "Add to home screen", v -> Shortcuts.pin(this, g)).value("A shortcut that starts this game").chevron(this).view);
        more.addView(new Ui.Setting(this, "📨", "Share log…", v -> dev.peanuts.ui.BuildLogUi.shareLog(this, g.titleId, g.name, null, () -> shareLog(g.titleId))).value("This game's newest run or build").chevron(this).view);   // PEANUTS: one row asks which (dev.peanuts.ui.BuildLogUi.shareLog; upstream: Share log, shareLog(g.titleId))
        String lp = Pack.libraryProblem(new File(g.packDir), g.titleId);
        File save = Folders.save(this, g);
        Ui.Details info = Ui.details(this, "Title ID: " + g.titleId + "\nGame: " + (PickedNup.is(this, g.gameDir) ? new File(g.gameDir).getName() + " (.nup used where it is, picked with the file picker)"
                : g.gameDir + (Nup.isNup(new File(g.gameDir)) ? " (.nup)" : "")) + "\nPack: " + g.packDir
                + "\nShaders: " + (lp == null ? "present (" + BuildConfig.NX_DMSH_VK_CHAIN + ")" : lp) + "\nSaves: " + (save != null ? save.getPath() : "not set"));
        info.text.setTextSize(12);
        Ui.add(content, info, 8);
        Ui.add(content, Ui.divider(this), 12, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        Ui.add(content, Ui.button(this, "Remove from list", Ui.Kind.DANGER, v -> { page(false); confirmRemove(g); }), 12, Ui.wrap());
    }

    void openAccessSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        }
    }

    /** A game in app storage (Copy into the app, GameCopy) or a .nup picked in place (PickedNup: its stand-in path is in app storage) is read without All files access */
    boolean needAccess(File game) { return (game == null || !CopyPlan.inApp(AppStorage.root(this), game.getPath())) && needAccess(); }

    /** Whether Home's access card is worth showing: no game yet, or one that is read where it is by its path */
    private boolean listNeedsAccess() {
        List<Game> l = Game.load(this);
        if (l.isEmpty()) return true;
        for (Game g : l) if (!CopyPlan.inApp(AppStorage.root(this), g.gameDir)) return true;
        return false;
    }

    /** A game copied into the app (Add game › Copy into the app): it is added as a picked one */
    void copied(File game) {
        dev.peanuts.ui.Toasts.makeText(this, "Copied into the app: " + game.getName(), Toast.LENGTH_LONG).show();
        gamePicked(game);
    }

    boolean needAccess() {
        if (Environment.isExternalStorageManager()) return false;
        new dev.peanuts.ui.Sheet(this).setTitle("Allow file access").setMessage("The app needs All files access to read your game dump. Allow it, then come back.")
                .setPositiveButton("Open settings", (d, w) -> openAccessSettings()).setNegativeButton("Cancel", null).show();
        return true;
    }

    void pickFolder(int request, String title) {
        dev.peanuts.ui.Toasts.makeText(this, title, Toast.LENGTH_LONG).show();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.android.externalstorage.documents/document/primary%3A"));
        startActivityForResult(i, request);
    }

    /** Add game: the dump is a folder (base/, updates/) or one .nup file (NUP.md); the user says which, then the system picker opens for it */
    void addGame() {
        if (!Environment.isExternalStorageManager()) { addWithoutAccess(); return; }
        new dev.peanuts.ui.Sheet(this).setTitle("Add game: your dump is…")
                .setItems(new String[] {"A folder (with base/, and updates/ if any)", "A .nup file, or an NSP Box .nsp file"}, (d, w) -> {
                    if (w == 0) pickFolder(PICK_GAME, "Pick your dump folder (with base/, and updates/ if any)");
                    else pickNup();
                })
                .setNegativeButton("Cancel", null).show();
    }

    /**
     * Add game without All files access: a .nup is used where it is (PickedNup: the picker's read permission, kept; nothing copied); a dump folder is copied into the
     * app's own storage (GameCopy: the game opens its RomFS files by path, and the picker gives no path); or the user turns All files access on to read dumps where
     * they are
     */
    private void addWithoutAccess() {
        new dev.peanuts.ui.Sheet(this).setTitle("Add game: your dump is…")
                .setItems(new String[] {"A .nup or .nsp file (used where it is)", "A dump folder (copied into the app: a folder needs All files access to be read where it is)",
                        "Allow All files access"}, (d, w) -> {
                    if (w == 0) pickNupHere();
                    else if (w == 1) { dev.peanuts.ui.Toasts.makeText(this, "Pick your dump folder (with base/, and updates/ if any)", Toast.LENGTH_LONG).show(); GameCopy.pickTree(this); }
                    else openAccessSettings();
                })
                .setNegativeButton("Cancel", null).show();
    }

    /** The file picker for a .nup used where it is (PickedNup) */
    void pickNupHere() {
        dev.peanuts.ui.Toasts.makeText(this, "Pick your game's .nup or .nsp file", Toast.LENGTH_LONG).show();
        startActivityForResult(PickedNup.pickIntent(), PICK_NUP_HERE);
    }

    /** The card whose gone file is being picked again (relink): the next picked game goes to it */
    private Game relinkFor;

    /**
     * Pick the file again for a card whose file is gone (GameFile): a .nup with the file picker (used where it is without All files access, by its path with it), a
     * dump folder with the folder picker (All files access). The picked file takes the card's place when it holds the same game (relinkTo)
     */
    void relink(Game g) {
        boolean nup = Nup.extOf(g.gameDir) != null;
        if (!nup && needAccess()) return;
        relinkFor = g;
        if (!nup) pickFolder(PICK_GAME, "Pick " + g.name + "'s dump folder again");
        else if (Environment.isExternalStorageManager()) pickNup();
        else pickNupHere();
    }

    /** The picked file in the card's place (its pack, settings and saves stay: they belong to the card and its title ID), when it holds the same game */
    private void relinkTo(Game g, File game) {
        new Thread(() -> {
            String id = null, err;
            try { id = Pack.playableIdOf(game); err = GameFile.relinkProblem(g.titleId, g.name, id, game.getName()); } catch (IOException e) { err = e.getMessage(); }
            if (err == null) {
                synchronized (Game.class) {
                    List<Game> list = Game.load(this);
                    int i = GameFile.index(list, g.gameDir);
                    if (i >= 0) list.set(i, new Game(g.titleId, g.name, game.getPath(), g.packDir, list.get(i).used));
                    else list.add(new Game(g.titleId, g.name, game.getPath(), g.packDir, g.used));
                    Game.save(this, list);
                }
                if (!game.getPath().equals(g.gameDir)) PickedNup.forget(this, new File(g.gameDir));   // the old .nup's permission, when it was one used where it is
            } else if (!game.getPath().equals(g.gameDir)) PickedNup.forget(this, game);   // a picked file of another game: not kept
            String fe = err;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (fe != null) { error(fe); return; }
                dev.peanuts.ui.Toasts.makeText(this, g.name + " now uses " + game.getName() + ".", Toast.LENGTH_LONG).show();
                refresh();
            });
        }, "nx-relink").start();
    }

    /** A .nup picked to use where it is: its permission kept and the file opened off the main thread, then added as any picked game */
    private void nupHere(Uri u) {
        new Thread(() -> {
            File f = null;
            String err = null;
            boolean streamed = false;
            try { f = PickedNup.picked(this, u); } catch (PickedNup.Streamed e) { err = e.getMessage(); streamed = true; } catch (IOException e) { err = e.getMessage(); }
            File ff = f;
            String fe = err;
            boolean fs = streamed;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (ff == null) {
                    relinkFor = null;
                    AlertDialog.Builder b = Ui.explain(this, "Cannot use this file", fe, u.toString()).setNegativeButton("OK", null);
                    if (fs) b.setPositiveButton("Copy into the app", (d, w) -> GameCopy.copyNup(this, u));
                    b.show();
                    return;
                }
                if (relinkFor != null) { Game g = relinkFor; relinkFor = null; relinkTo(g, ff); return; }
                addAll(List.of(ff), true);
            });
        }, "nx-pick-nup").start();
    }

    /**
     * The system file picker for a .nup; its document is turned into its /storage path (PathUtil.documentToPath), as a picked folder is. A document without such a path
     * (Recent, Downloads) is used where it is (PickedNup), so the picker asks for a lasting read permission too
     */
    private void pickNup() {
        dev.peanuts.ui.Toasts.makeText(this, "Pick your game's .nup or .nsp file", Toast.LENGTH_LONG).show();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.android.externalstorage.documents/document/primary%3A"));
        startActivityForResult(i, PICK_NUP);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (dev.peanuts.ui.LibrarySettings.result(this, request, result, data)) { refresh(); return; }
        if (Ondevice.activityResult(this, request, result, data)) { refresh(); return; }
        if (request == ReadinessActivity.REQUEST) {
            if (result == ReadinessActivity.FIX_DRIVER && shell != null) shell.selectTab(dev.galaxynx.ui.NxShell.TAB_DRIVERS);
            refresh();
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK_DRIVER) { GpuDriver.picked(this, data.getData()); refresh(); return; }
        if (GameCopy.activityResult(this, request, data)) { refresh(); return; }
        if (PackUi.documentResult(this, request, data.getData())) { refresh(); return; }
        if (SaveUi.documentResult(this, request, data.getData())) { refresh(); return; }
        if (CheatsUi.documentResult(this, request, data.getData())) { refresh(); return; }
        if (request == PICK_NUP_HERE) { nupHere(data.getData()); return; }
        if (request == PICK_NUP) {
            String p = PathUtil.documentToPath(data.getData());
            if (p == null) { nupHere(data.getData()); return; }
            gamePicked(new File(p));
            return;
        }
        if (request == PICK_DLL) {
            String err = Lsfg.install(this, data.getData());
            dev.peanuts.ui.Toasts.makeText(this, err == null ? "Lossless.dll установлен" : "Lossless.dll не установлен: " + err, Toast.LENGTH_LONG).show();
            refresh();
            return;
        }
        String path = PathUtil.treeToPath(data.getData());
        if (path == null) { error("Эта папка недоступна во внутреннем хранилище (" + data.getData() + ")."); return; }
        File dir = new File(path);
        if (Folders.activityResult(this, request, dir)) { refresh(); return; }
        if (PackUi.activityResult(this, request, dir)) { refresh(); return; }
        if (request == PICK_GAME) gamePicked(dir);
        else if (request == PICK_PACK && pendingGame != null) { pendingPackPick = dir; addWithPack(pendingGame, pendingId, dir); }
    }

    /**
     * A picked game: one .nup, one dump folder (base/exefs/main.npdm or exefs/main.npdm), or a folder that holds games (PackFind.gamesIn: its .nup files and
     * dump subfolders), all of which are added (addAll); a folder with one game is that game
     */
    private void gamePicked(File game) {
        if (relinkFor != null) { Game g = relinkFor; relinkFor = null; relinkTo(g, game); return; }
        if (Nup.isNup(game) || Nup.wrongCase(game)) { nupPicked(game); return; }
        if (Pack.npdmOf(game) != null) { addAll(List.of(game), true); return; }
        List<File> found = PackFind.gamesIn(game);
        if (found.size() == 1) { gamePicked(found.get(0)); return; }
        if (found.isEmpty()) {
            error(game + " has no main.npdm (base/exefs/, updates/<version>/exefs/ or exefs/), no .nup file and no game folder in it. Pick the game's own folder, its .nup file, or the folder that holds your games.");
            return;
        }
        addAll(found, false);
    }

    /** A single .nup (NUP.md): its name and access checked here, the rest as every game (addAll) */
    private void nupPicked(File nup) {
        if (Nup.wrongCase(nup)) { error(nup.getName() + ": rename it so that its name ends in \".nup\" or \".nsp\" (lower case); the game and the tools read only that name."); return; }
        if (!Nup.picked(nup) && !nup.canRead()) { error(nup + " cannot be read. Check that All files access is on."); return; }
        addAll(List.of(nup), true);
    }

    /** What the background check of Add game found for one game */
    private static final class Pick {
        final File game;
        String id, name, error;   // error: why it cannot be added (unreadable, no profile in this APK), in a sentence
        String plain;             // an NSP this app does not read (Nsp.Refused): what to tell the player; error is then the technical detail
        boolean unsupported;      // no profile in this APK
        boolean dump;             // a dump Prepare starts from (Pack.isDump)
        PackFind.Found pack;      // a pack that plays now or after the automatic shader update (Folders.find), null: none
        DumpLayout.Found found;   // without a pack: the version Prepare would start from, or why it cannot (DumpLayout.find)
        String key;               // its game build (Game.key: title, version, main's build ID), null when it cannot be told
        final List<Game> others = new ArrayList<>();   // Home's entries of the same title that are another dump (GameList.others): the user decides

        Pick(File game) { this.game = game; name = game.getName(); }
    }

    /** Add game's checks of one pick whose title ID is known (addAll): this app runs it, its pack (Folders.find), Prepare's start, the other dumps of it */
    private void fill(Pick k, boolean single) {
        File g = k.game;
        String why = Profile.missing(k.id, single ? null : g.getName());
        if (why != null) { k.unsupported = true; k.error = why; return; }
        k.name = Profile.of(k.id).name;
        k.dump = Pack.isDump(g);
        String pp = Folders.pickedPack(this, k.id);
        File pd = pp == null ? null : new File(pp);
        try { if (pd != null && !Pack.read(pd).titleId.equals(k.id)) pd = null; } catch (IOException e) { pd = null; }
        k.pack = Folders.find(this, pd, g, k.id);
        if (k.pack == null) k.found = DumpLayout.find(g);   // no pack: whether Prepare can start from it (any layout), or why not (another build, incomplete)
        else if (!k.pack.pack.gameVersion(g).equals(k.pack.pack.version))   // the pack's build under another version number of this dump: the same code, played as it is
            android.util.Log.i("nxnative", "Add game: " + g.getName() + " keeps the pack's build (version " + k.pack.pack.version + ") as version " + k.pack.pack.gameVersion(g) + ": same build IDs, same code");
        k.key = Game.key(g.getPath(), k.id);   // read here, off the main thread: the add takes the keys from the cache
        List<Game> list = Game.load(this);
        for (int i : GameList.others(list, k.id, g.getPath(), k.key, Game::key)) k.others.add(list.get(i));
        android.util.Log.i("nxnative", "Add game: " + g + " (" + k.id + ", " + k.key + "): " + (k.pack == null ? "no usable pack" : "pack " + k.pack.dir + (k.pack.tier == PackFind.READY ? " (ready)" : " (shader update)"))
                + (k.others.isEmpty() ? "" : "; " + k.others.size() + " other dump(s) of it on the list"));
    }

    /**
     * Add game for one or more games: each is identified off the main thread (a .nup's TOC is hashed) with its best pack (Folders.find: the picked folder,
     * the app's, beside the game, &lt;id&gt;-work/&lt;any&gt; above it) and checked (PackCheck.blocking), then added on the main thread. A game with a pack that plays
     * now or after the automatic shader update is added with it, with no question. single: one picked game, as before: a dump without such a pack goes to Prepare
     * (Ondevice asks first; it offers an existing pack folder or Import pack… too), a one-version folder to the pack folder picker, and a problem is one message.
     * Several (a picked folder's games): a dump without a usable pack gets a card with its Prepare button (one job at a time is the user's to start), and one
     * message sums up what was added, what this app cannot run and what needs Prepare.
     * One card per game (GameList): the same file or the same title and build replaces its entry; another dump of a title on the list is asked about (single:
     * replace it or keep both) or kept beside it (several, said in the summary)
     */
    private void addAll(List<File> picked, boolean single) {
        dev.peanuts.ui.Toasts.makeText(this, single ? "Checking " + picked.get(0).getName() + "…" : "Checking " + picked.size() + " games…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            List<Pick> out = new ArrayList<>();
            for (File g : picked) {
                Pick k = new Pick(g);
                out.add(k);
                if (Nup.wrongCase(g)) { k.error = g.getName() + ": rename it so that its name ends in \".nup\" or \".nsp\" (lower case)."; continue; }
                try { k.id = Pack.playableIdOf(g); } catch (IOException e) {   // playableIdOf: program 0, else a program n > 0 this APK runs (a Switch 2 Edition)
                    k.error = e.getMessage();
                    if (e instanceof Nsp.Refused) k.plain = ((Nsp.Refused) e).plain;
                    android.util.Log.w("nxnative", "[RED] Add game: " + g.getName() + ": " + e);
                    continue;
                }
                List<String> members = Pack.nupMembers(g);   // a collection's .nup: a card per game in it, each with its own pack
                fill(k, single && members.size() < 2);
                for (int m = 1; m < members.size(); m++) {
                    Pick o = new Pick(g);
                    o.id = members.get(m);
                    out.add(o);
                    fill(o, false);
                }
            }
            boolean one = single && out.size() == 1;   // a collection picked alone sums up its games as several do
            runOnUiThread(() -> { if (!isFinishing()) added(out, one); });
        }, "nx-add-game").start();
    }

    private void added(List<Pick> picks, boolean single) {
        if (single) {
            Pick k = picks.get(0);
            if (k.error != null) {
                if (k.plain != null) Ui.explain(this, "Cannot use this NSP", k.plain, k.error).setPositiveButton("OK", null).show();
                else error(k.error);
                return;
            }
            askReplace(k.name, k.game, k.others, replace -> {
                if (k.pack != null) { addWithPack(k.game, k.id, k.pack.dir, replace); return; }
                if (replace != null) removeEntries(replace);   // the user chose this dump: the other's card goes now (nothing is deleted), this one's comes with its pack
                if (k.found != null && k.found.error == null) {
                    if (k.found.build >= 0 && k.found.build != k.found.version)
                        android.util.Log.i("nxnative", "Add game: " + k.game.getName() + " " + DumpLayout.name(k.found.version) + " is " + Profile.of(k.id).buildName(k.found.build) + " by its build IDs");
                    Ondevice.prepare(this, k.game, false);
                    return;
                }   // a dump of a supported build: Prepare makes its pack
                if (k.found != null && k.found.otherBuild) { Ondevice.prepare(this, k.game, false); return; }   // a build this app does not list: Prepare says so and offers Try anyway
                pendingGame = k.game;
                pendingId = k.id;
                String what = Nup.isNup(k.game) ? ".nup" : "folder";
                // Why Prepare cannot start from it (another build than this app's, an incomplete dump), plainly; a pack made elsewhere can still be picked
                String why = k.found != null && k.found.error != null ? k.found.error
                        : "No pack found for this " + what + ", and it is not a dump Prepare can start from.";
                Ui.explain(this, "No pack for this " + what, why + "\n\nIf you have a pack folder made for exactly this " + what + " (with pack.tsv), you can pick it.",
                                k.found != null ? k.found.detail : "")
                        .setPositiveButton("OK", null)
                        .setNeutralButton("Pick a pack folder", (d, w) -> pickFolder(PICK_PACK, "Pick the pack folder (android-pack, with pack.tsv)")).show();
            });
            return;
        }
        List<String> ok = new ArrayList<>(), unsupported = new ArrayList<>(), prepare = new ArrayList<>(), noPack = new ArrayList<>(), failed = new ArrayList<>(), twice = new ArrayList<>();
        for (Pick k : picks) {
            if (k.unsupported) { unsupported.add(k.game.getName() + " (" + k.id + ")"); continue; }
            if (k.error != null) { failed.add(k.plain != null ? k.game.getName() + ": " + k.plain : k.error); continue; }
            if (k.pack != null) {
                String err = add(k.game, k.id, k.pack.dir, null);
                if (err == null) ok.add(k.pack.pack.name.isEmpty() ? k.name : k.pack.pack.name);
                else failed.add(k.game.getName() + ": " + err);
            } else if (k.dump) {
                cardFor(k.game, k.id);
                prepare.add(k.name);
            } else noPack.add(k.game.getName());
            if (!k.others.isEmpty() && (k.pack != null || k.dump)) twice.add(k.game.getName());
        }
        refresh();
        StringBuilder m = new StringBuilder();
        if (!ok.isEmpty()) m.append("Added: ").append(TextUtils.join(", ", ok)).append(".");
        if (!prepare.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("Needs Prepare: ").append(TextUtils.join(", ", prepare))
                .append(". No pack that fits was found: its card's Prepare makes one on this phone (one game at a time).");
        if (!unsupported.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append(getString(R.string.not_supported_yet)).append(": ").append(TextUtils.join(", ", unsupported))   // PEANUTS: shared unsupported-game label
                .append(". Install a build that includes them (Settings › About lists the games this one has).");
        if (!noPack.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("No pack found: ").append(TextUtils.join(", ", noPack))
                .append(". Add it on its own to pick its pack folder.");
        if (!failed.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("Not added: ").append(TextUtils.join(" ", failed));
        if (!twice.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("Another dump of the same game was on the list already, so both cards are kept: ")
                .append(TextUtils.join(", ", twice)).append(". the game page › Remove from list takes one away (nothing is deleted).");
        android.util.Log.i("nxnative", "Add game: " + m.toString().replace("\n\n", " | "));
        new dev.peanuts.ui.Sheet(this).setTitle(ok.isEmpty() && prepare.isEmpty() ? "No game added" : "Games added").setMessage(m).setPositiveButton("OK", null).show();
    }

    /**
     * Another dump of a game that is on the list (another file, another build or one that cannot be told): asks whether this one replaces it (its list entry
     * only; nothing is deleted) or both are kept. then gets the entries' game paths to replace, or null to keep them; nothing to ask: null at once
     */
    private void askReplace(String name, File game, List<Game> others, java.util.function.Consumer<List<String>> then) {
        if (others.isEmpty()) { then.accept(null); return; }
        List<String> dirs = new ArrayList<>();
        StringBuilder s = new StringBuilder();
        for (Game o : others) { dirs.add(o.gameDir); s.append("\n• ").append(o.gameDir); }
        new dev.peanuts.ui.Sheet(this).setTitle("Replace " + name + "?")
                .setMessage("Another dump of " + name + " is on your list:" + s + "\n\nUse " + game.getName() + " instead? Only the list entry changes: no dump, pack or save is deleted.")
                .setPositiveButton("Replace", (d, w) -> then.accept(dirs))
                .setNeutralButton("Keep both", (d, w) -> then.accept(null))
                .setNegativeButton("Cancel", null).show();
    }

    /** These game paths' list entries go (exact paths, as the list keeps them); nothing on the storage changes */
    private void removeEntries(List<String> gameDirs) {
        synchronized (Game.class) {
            List<Game> list = Game.load(this);
            list.removeIf(x -> gameDirs.contains(x.gameDir));
            Game.save(this, list);
        }
        refresh();
    }

    /**
     * The list entry of a game, made when it has none: a game that still needs its pack gets a card whose pack folder is the app's packs/&lt;id&gt;, where Prepare
     * and Import pack… put it (the card says "Needs preparing" and its button prepares). An existing entry of the same game (the same file, or the same title and
     * build: GameList.matches) is kept as it is
     */
    Game cardFor(File game, String id) {
        List<Game> list = Game.load(this);
        List<Integer> same = GameList.matches(list, id, game.getPath(), Game.key(game.getPath(), id), Game::key);
        if (!same.isEmpty()) return list.get(same.get(0));
        Profile p = Profile.of(id);
        Game g = Game.put(this, new Game(id, p == null ? id : p.name, game.getPath(), AppStorage.pack(this, id).getPath()));
        refresh();
        return g;
    }

    /** Prepare's "Use an existing pack…": the picked pack folder becomes the game's (addWithPack; remembered for this title like a pack picked in Folders) */
    void pickPackFor(File game, String id) {
        pendingGame = game;
        pendingId = id;
        pickFolder(PICK_PACK, "Pick the pack folder (the one with pack.tsv and shaders/)");
    }

    private boolean addWithPack(File game, String id, File packDir) { return addWithPack(game, id, packDir, null); }

    private boolean addWithPack(File game, String id, File packDir, List<String> replace) {
        String err = add(game, id, packDir, replace);
        if (err != null) { error(err); return false; }
        refresh();
        if (packDir.equals(pendingPackPick)) Folders.pickedPack(this, id, packDir.getPath());   // a pack folder the user picked is remembered for this game's next pick and updates
        String note = "";
        String lp = Pack.libraryProblem(packDir, id);
        if (lp != null) { note += " " + Pack.libraryText(packDir, id); android.util.Log.i("nxnative", id + ": added with " + packDir + ": " + lp); }   // PEANUTS: plain words in the toast; the folders in the log
        String name;
        try { name = Pack.read(packDir).name; } catch (IOException e) { name = id; }
        dev.peanuts.ui.Toasts.makeText(this, "Added " + (name.isEmpty() ? id : name) + "." + note, Toast.LENGTH_LONG).show();
        return true;
    }

    /**
     * The game into the list with this pack folder (Game.put: replacing the entries of the same file or the same title and build, and those in replace, which
     * the user chose to replace); null when added, else why not in a sentence
     */
    private String add(File game, String id, File packDir, List<String> replace) {
        Pack pack;
        try { pack = Pack.read(packDir); } catch (IOException e) { return e.getMessage(); }
        if (!pack.titleId.equals(id)) return "The pack is for " + pack.titleId + ", the game " + (Nup.isNup(game) ? ".nup" : "folder") + " holds " + id + ".";
        String why = Profile.missing(id, pack.name.isEmpty() ? null : pack.name);
        if (why != null) return why;
        if (Nup.isNup(game) || DumpLayout.Direct.is(game)) {   // PEANUTS: direct NSP/XCI has no romfs/ directory
            String romfs;
            try { romfs = pack.romfsPath(game); } catch (IOException e) { return game.getName() + " cannot be used: " + e.getMessage(); }
            if (romfs == null) return game.getName() + " has no " + pack.romfsSelector() + " with a RomFS (the pack is for version " + pack.version + ").";
        } else if (pack.romfs(game) == null) return "No RomFS in " + game + " (looked for " + pack.romfsRel + ", romfs/ and updates/<version>/romfs).";
        Game.put(this, new Game(id, pack.name.isEmpty() ? id : pack.name, game.getPath(), packDir.getPath()), replace);
        return null;
    }

    /** Remove from the list (the Manage sheet): says exactly what goes (the list entry) and what stays (the folders and the saves) */
    private void confirmRemove(Game g) {
        File save = Folders.save(this, g);
        if (CopyPlan.isCopy(AppStorage.root(this), g.gameDir)) { confirmRemoveCopy(g, save); return; }
        Ui.confirmDanger(this, "Remove " + g.name + "?",
                "Only the list entry goes. Your dump, its pack and your saves" + (save != null ? " (" + save.getPath() + ")" : "") + " stay on the phone; Add game brings it back.",
                "Remove", () -> {
                    List<Game> list = Game.load(this);
                    list.removeIf(x -> x.gameDir.equals(g.gameDir) && !GameList.otherProgram(x.titleId, g.titleId, g.gameDir));
                    Game.save(this, list);
                    PickedNup.forget(this, new File(g.gameDir));   // a .nup used where it is: its read permission goes back (another entry of it keeps it)
                    refresh();
                });
    }

    /** A game copied into the app: Remove can take the copy too (it is the app's own, and only Remove can free its space short of uninstalling) */
    private void confirmRemoveCopy(Game g, File save) {
        Runnable drop = () -> { List<Game> list = Game.load(this); list.removeIf(x -> x.gameDir.equals(g.gameDir) && !GameList.otherProgram(x.titleId, g.titleId, g.gameDir)); Game.save(this, list); refresh(); };
        new dev.peanuts.ui.Sheet(this).setTitle("Remove " + g.name + "?")
                .setMessage("This game is a copy in the app's storage (" + g.gameDir + "). Remove the list entry only, or delete the copy as well (it cannot be undone; "
                        + "your original dump, the pack and your saves" + (save != null ? " (" + save.getPath() + ")" : "") + " stay).")
                .setPositiveButton("Remove only", (d, w) -> drop.run())
                .setNeutralButton("Delete the copy", (d, w) -> Ui.confirmDanger(this, "Delete the copy?", "Deleted: " + g.gameDir + ". This cannot be undone.", "Delete", () -> {
                    List<Game> list = Game.load(this); list.removeIf(x -> x.gameDir.equals(g.gameDir)); Game.save(this, list); refresh();   // every entry of the file goes with it (the other games of a collection's .nup too)
                    if (!GameCopy.deleteCopy(this, new File(g.gameDir))) error("Not all of " + g.gameDir + " could be deleted.");
                }))
                .setNegativeButton("Cancel", null).show();
    }

    void launch(Game card) {
        final Game asked = card;   // PEANUTS: the card as asked for, before its edition switch: what Play without mods starts again (modsNotReady)
        dev.peanuts.play.PlayMode.launching(this, card.titleId);   // PEANUTS: the device's player ID for Peanuts Local, made in the launcher before any start, and a fresh Nextendo game token (PlayMode)
        if (needAccess(new File(card.gameDir))) return;
        if (Edition.on(this, card.titleId) && Edition.offered(card)) {   // the card's edition switch: program 1 of its set, as a game of its own (Edition.forPlay)
            Game e = Edition.forPlay(this, card);
            if (e == null) {
                Ui.explain(this, "No pack for the Switch 2 Edition yet", Edition.name(card) + " needs its own pack (its own code and shaders). Prepare it on a computer with "
                        + "scripts/pack_android.py --program 1 and put it in the app's packs/" + Edition.program1(new File(card.gameDir)) + ", or switch the edition back on the game's page.",
                        "Game: " + card.gameDir).setPositiveButton("OK", null).show();
                return;
            }
            card = e;
        }
        Game g0 = Folders.repack(this, card);   // a remembered pack folder that is gone: the usual search instead
        // PEANUTS begin: code mods that are on play from their own build's pack (dev.peanuts.settings.ModsSection), whatever started the game; off or deleted: the
        // normal pack. On and their build not ready (not made yet, or made by another version of the app): no start at all (issue #514: the game without its code
        // mods read the modded game's save and wrote over it at its start, before the first picture), but a question that says when the build is ready and offers
        // Play without mods after a warning (withoutMods: that one start of the normal pack)
        boolean plain = withoutMods.remove(g0.gameDir), notBuilt[] = {false};
        String modPack = dev.peanuts.settings.ModsSection.packToPlay(this, g0.titleId, g0.gameDir, g0.packDir, plain ? null : () -> notBuilt[0] = true);
        // ...and the same when the launcher's own check would refuse that pack (a variant built before the game was updated or rebuilt), in place of the "pack cannot
        // start" dialog, whose Prepare again makes the normal pack and never the variant
        Game gm = modPack == null || modPack.equals(g0.packDir) ? g0 : new Game(g0.titleId, g0.name, g0.gameDir, modPack, g0.used);
        boolean stale = false;
        if (gm != g0) {
            boolean refuse;
            boolean toVariant = dev.peanuts.build.ModdedBuild.isVariantPack(new File(gm.packDir));   // (not: the list named a variant and the Mods code gave the game's own pack back)
            try { refuse = PackCheck.blocking(this, Pack.read(new File(gm.packDir)), new File(gm.gameDir)) != null; } catch (IOException e) { refuse = true; }
            if (!refuse && toVariant && Pack.libraryProblem(new File(gm.packDir), gm.titleId) != null) refuse = true;   // no shader update of the game on a variant's folder (Ondevice.autoUpdate below): the Mods section rebuilds it
            if (refuse && toVariant) {
                gm = g0;
                stale = !plain;
            }
        }
        if (notBuilt[0] || stale) { modsNotReady(asked, gm, stale); return; }
        final Game g = gm;
        // PEANUTS end
        File saveGone = Folders.goneSave(this, g);
        if (saveGone != null) { Folders.saveGoneDialog(this, g, saveGone); return; }
        String savesFolder = Folders.savesFolderProblem(this, g);   // PEANUTS: the saves folder of Settings › Library out of reach
        if (savesFolder != null) { Folders.savesFolderDialog(this, g, savesFolder); return; }
        String gone = gone(g);
        if (gone != null) {
            Ui.explain(this, "Game file gone", GameFile.goneText(new File(g.gameDir).getName()), gone)
                    .setPositiveButton("Pick it again", (d, w) -> relink(g)).setNeutralButton("Remove", (d, w) -> confirmRemove(g)).setNegativeButton("Cancel", null).show();
            return;
        }
        String why = Profile.missing(g.titleId, g.name);
        if (why != null) { error(why); return; }
        if (SaveUi.busy(g.titleId)) { error("A save backup or restore of " + g.name + " is still working: Play waits for it."); return; }
        if (PackUi.busy(g.titleId)) { error("An export or import of " + g.name + "'s pack is still working: Play waits for it."); return; }
        File gd = new File(g.gameDir);
        boolean dump = Ondevice.isDump(gd);
        Runnable pickPack = () -> { pendingGame = gd; pendingId = g.titleId; pickFolder(PICK_PACK, "Pick the pack folder (the one with pack.tsv and shaders/)"); };
        Pack p;
        try {
            p = Pack.read(new File(g.packDir));
        } catch (IOException e) {
            if (dump) packProblem(g, "This game has no pack that can be used yet.", e.getMessage(), pickPack);
            else Ui.explain(this, "No pack for this game", "This game has no pack that can be used. the game page › Folders picks one.", e.getMessage() + "\nPack: " + g.packDir)
                    .setPositiveButton("OK", null).show();
            return;
        }
        // The pack's code must be of the game build in the folder (else the game crashes at once): a plain message, and Prepare again from the dump, instead of a
        // start that cannot work. A build this app has not been tested with (a pack made with Try anyway, or elsewhere) or another version's RomFS can still start:
        // Play anyway, after a warning
        String bad = PackCheck.blocking(this, p, gd);
        if (bad != null) {
            BuildCheck.Result b = BuildCheck.build(p, gd);
            boolean untested = p.unfinishedModule() == null && PackCheck.rewriting(this, p.dir, gd, p.titleId) == null
                    && (b.kind == BuildCheck.Kind.UNSUPPORTED || b.kind == BuildCheck.Kind.ROMFS);
            if (!untested) {
                int cut = bad.indexOf("\n\n");   // BuildCheck: the build IDs that differ follow the sentence
                packProblem(g, cut > 0 ? bad.substring(0, cut) : bad, cut > 0 ? bad.substring(cut + 2) : "", pickPack);
                return;
            }
            if (!playAnyway.contains(g.gameDir)) {
                Ui.explain(this, "Untested game version", b.message + "\n\n" + PrepareText.ANYWAY_WARNING, b.detail + "\nPack: " + g.packDir)
                        .setPositiveButton("Play anyway", (d, w) -> { playAnyway.add(g.gameDir); launch(g); })
                        .setNegativeButton("Cancel", null).show();
                return;
            }
            android.util.Log.w("nxnative", g.titleId + ": Play anyway: " + b.kind + ": " + b.detail);
        }
        // PEANUTS begin: an older app version's shaders that this version's tools upgrade in place (seconds, no game files: dev.peanuts.build.ShaderUpgradeUi)
        // are upgraded first, behind a short wait; then, or when there is nothing to upgrade or the upgrade cannot be made, the launch goes on as before
        if (dev.peanuts.build.ShaderUpgradeUi.before(this, g.titleId, new File(g.packDir), shaderInputs(g.titleId), true, () -> launchModShaders(g, gd, dump, pickPack))) return;
        launchModShaders(g, gd, dump, pickPack);
    }

    /** PEANUTS: the shaders the game's files mods bring, translated first where a mod has none for this app version yet (dev.peanuts.build.ModShadersUi); then launch's end */
    private void launchModShaders(Game g, File gd, boolean dump, Runnable pickPack) {
        if (isFinishing() || isDestroyed()) return;
        if (dev.peanuts.build.ModShadersUi.before(this, g.titleId, new File(g.packDir), dev.peanuts.build.NspDirect.gameHome(gd), true, () -> launchShaders(g, gd, dump, pickPack))) return;   // PEANUTS: the mods' home (beside direct/ for a direct NSP/XCI game)
        launchShaders(g, gd, dump, pickPack);
    }

    /** PEANUTS: the profile's shader inputs for the in-place shader upgrade (ShaderUpgradeUi: a library of other shader tables gets none), null without a profile */
    private static String shaderInputs(String titleId) { Profile p = Profile.of(titleId); return p == null ? null : p.shaderInputs; }

    /** PEANUTS: launch's end, from its shader check on (split off so that it can run after an in-place shader upgrade, ShaderUpgradeUi) */
    private void launchShaders(Game g, File gd, boolean dump, Runnable pickPack) {
        if (isFinishing() || isDestroyed()) return;   // PEANUTS: the launcher went while the shaders were upgraded
        // PEANUTS end
        // The host loads <pack>/shaders/v-<its DMSH_VK_CHAIN>/dmsh_vk.lib: without it the game runs but draws nothing. Say so, and offer to prepare the shaders
        // (a dump) or another pack folder
        String lp = Pack.libraryProblem(new File(g.packDir), g.titleId);
        if (lp != null && Pack.playableLibrary(new File(g.packDir), g.titleId) != null) {   // the older library plays while the update makes this version's (vka_shader.c lib_load)
            if (dump) Ondevice.autoUpdate(this, gd, new File(g.packDir), g.titleId);
            start(g);
            return;
        }
        if (lp != null && Pack.legacyLibrary(new File(g.packDir), g.titleId) != null) {   // made before versioned updates: never blocks Play, says so (the host warns in its log too)
            if (dump) Ondevice.autoUpdate(this, gd, new File(g.packDir), g.titleId);
            dev.peanuts.ui.Toasts.makeText(this, ShaderLibs.LEGACY_WARNING, Toast.LENGTH_LONG).show();
            start(g);
            return;
        }
        if (lp != null) {
            AlertDialog.Builder b = new dev.peanuts.ui.Sheet(this).setTitle("Shaders missing")
                    .setMessage((dump ? Ondevice.shadersText(new File(g.packDir), g.titleId) : "Without them the game draws nothing.")
                            + "\n\n" + lp)
                    .setNeutralButton("Pick pack folder", (d, w) -> pickPack.run()).setNegativeButton("Cancel", null);
            if (dump) b.setPositiveButton("Prepare", (d, w) -> Ondevice.prepare(this, gd, false));
            else b.setPositiveButton("Start anyway", (d, w) -> start(g));
            b.show();
            return;
        }
        start(g);
    }

    /** The games Play anyway was chosen for in this process (an untested game version): asked once per launcher start, not at every Play */
    private static final java.util.Set<String> playAnyway = new java.util.HashSet<>();

    // PEANUTS begin: Play while code mods are on and their build with mods is not ready (issue #514). The build is started when it is due (ModsSection.due, as
    // the game's page does), and the question says how far it is (ModsSection.waitText). Play without mods asks again, with the warning, and then starts the
    // normal pack once (withoutMods, by game folder: taken by that one start)
    private static final java.util.Set<String> withoutMods = new java.util.HashSet<>();

    private void modsNotReady(Game card, Game g, boolean stale) {
        dev.peanuts.settings.ModsSection.due(this, g.titleId, g.name, g.gameDir, g.packDir);
        Runnable plain = () -> Ui.confirmDanger(this, "Play without mods?", dev.peanuts.build.ModdedBuild.withoutModsWarning(g.name),
                "Play without mods", () -> { withoutMods.add(g.gameDir); launch(card); withoutMods.remove(g.gameDir); });   // removed again: a launch that stopped earlier (an access question) leaves no plain start for later
        if (dev.peanuts.settings.ModsSection.convertAsk(this, g.titleId, g.name, g.gameDir, g.packDir, plain)) return;   // a mod made for another version, which its mod kit converts
        new dev.peanuts.ui.Sheet(this).setTitle("The build with mods is not ready")
                .setMessage(dev.peanuts.settings.ModsSection.waitText(g.titleId, g.name, stale))
                .setPositiveButton("OK", null)
                .setNeutralButton("Play without mods", (d, w) -> plain.run())
                .show();
    }
    // PEANUTS end

    /** A pack that cannot run with this game folder: why (its technical part in Details), then Prepare again from the dump (the default), or another pack folder */
    private void packProblem(Game g, String why, String detail, Runnable pickPack) {
        File gd = new File(g.gameDir);
        boolean dump = Ondevice.isDump(gd);
        AlertDialog.Builder b = Ui.explain(this, "The pack cannot start this game", why + (dump ? "\n\nPrepare again rewrites the game's code from your dump (a few minutes; shaders are kept)." : ""),
                        (detail.isEmpty() ? "" : detail + "\n") + "Pack: " + g.packDir)
                .setNegativeButton("Cancel", null).setNeutralButton("Pick pack folder", (d, w) -> pickPack.run());
        if (dump) b.setPositiveButton("Prepare again", (d, w) -> Ondevice.prepare(this, gd, false));
        b.show();
    }

    private void start(Game g) {
        if (GpuDriver.launchesSystem(this, g.titleId) && Readiness.customDriversFit(Prefs.facts(this, Recommend.SYSTEM))) {
            new dev.peanuts.ui.Sheet(this).setTitle("Рекомендуется Turnip")
                    .setMessage("Игра запускается на системном драйвере Adreno. Для лучшей совместимости можно выбрать драйвер Turnip."
                            + (GpuDriver.selected(this, g.titleId) != null ? "\n\nПеременная окружения принудительно включает системный драйвер." : ""))
                    .setPositiveButton("Выбрать драйвер", (d, w) -> {
                        if (shell != null) shell.selectTab(dev.galaxynx.ui.NxShell.TAB_DRIVERS);
                    })
                    .setNeutralButton("Запустить так", (d, w) -> startWithDriver(g))
                    .setNegativeButton("Отмена", null).show();
            return;
        }
        KnownDrivers.Bad bad = GpuDriver.launchesSystem(this, g.titleId) ? null : GpuDriver.problem(this, GpuDriver.selected(this, g.titleId));
        if (bad != null) {
            new dev.peanuts.ui.Sheet(this).setTitle(KnownDrivers.NOTICE_TITLE)
                    .setMessage(KnownDrivers.notice(bad))
                    .setPositiveButton("Сменить драйвер", (d, w) -> {
                        if (shell != null) shell.selectTab(dev.galaxynx.ui.NxShell.TAB_DRIVERS);
                    })
                    .setNeutralButton("Запустить так", (d, w) -> startWithDriver(g))
                    .setNegativeButton("Отмена", null).show();
            return;
        }
        startWithDriver(g);
    }

    private void startWithDriver(Game g) {   // PEANUTS: the existing launch continues after the driver choice
        startWithDriver(g, null);
    }

    /** switched: the start of oe::ExecuteProgram's next program (ProgramSwitchActivity.take), with its launch parameter, its user and the display of the program before */
    private void startWithDriver(Game g, ProgramSwitchActivity.Handoff switched) {
        Game.touch(this, g);   // the entry played last is the one kept if the list ever holds this game twice
        Intent intent = new Intent(this, GameActivity.class).putExtra("title_id", g.titleId).putExtra("name", g.name).putExtra("game", g.gameDir).putExtra("pack", g.packDir);
        if (getIntent().getBooleanExtra("no_pause", false) || switched != null && switched.noPause) intent.putExtra("no_pause", true);
        if (getIntent().getBooleanExtra("show_when_locked", false) || switched != null && switched.showWhenLocked) intent.putExtra("show_when_locked", true);   // PEANUTS: a test run over the lock screen (GameActivity, issue #198)
        if (switched != null) {
            intent.putExtra("oe_launch_param", switched.paramFile);
            if (switched.fromProgram >= 0) intent.putExtra("oe_prev_program", switched.fromProgram);   // PEANUTS: oe::GetPreviousProgramIndex
            if (switched.who != null) intent.putExtra(dev.peanuts.users.WhoPlays.EXTRA, switched.who);
        }
        // PEANUTS begin: the title ID the list holds for this game. A card whose edition switch is on starts program 1 as a game of its own (Edition.forPlay: another
        // title ID, the same game folder), which the list does not hold: a shortcut, the way back to the game and a control command's Play name the list's entry
        String listId = g.titleId;
        { boolean held = false; String byDir = null;
          for (Game x : Game.load(this)) { if (x.titleId.equalsIgnoreCase(g.titleId)) held = true; else if (x.gameDir.equals(g.gameDir) && byDir == null) byDir = x.titleId; }
          if (!held && byDir != null) listId = byDir; }
        if (!listId.equals(g.titleId)) intent.putExtra("peanuts_list_id", listId);
        // PEANUTS end
        dev.peanuts.ctl.Ctl.started(listId, g.gameDir, g.packDir);   // PEANUTS: a control command's Play learns that the game was started, and with which pack
        dev.peanuts.GameReturn.remember(this, listId, g.name, g.gameDir, g.packDir);   // PEANUTS: the app's icon goes back to this game while it runs (GameReturn)
        if (switched != null) {   // the next program on the display of the program before, else here
            int display = switched.display;
            if (display == android.view.Display.INVALID_DISPLAY || display == android.view.Display.DEFAULT_DISPLAY || !dev.peanuts.Screens.startOn(this, intent, display)) startActivity(intent);
            return;
        }
        dev.peanuts.Screens.startGame(this, intent);   // PEANUTS: Swap screens falls back to the current display if Android refuses the other one (#131)
    }

    // ---- Bridge helpers for NxMainBridge ----

    void confirmRemoveGame(Game g, Runnable after) {
        File save = Folders.save(this, g);
        if (CopyPlan.isCopy(AppStorage.root(this), g.gameDir)) { confirmRemoveCopy(g, save); return; }
        Ui.confirmDanger(this, "Удалить «" + g.name + "»?",
                "Удаляется только карточка из списка. Дамп, пак и сохранения" + (save != null ? " (" + save.getPath() + ")" : "") + " останутся на телефоне.",
                "Удалить", () -> {
                    List<Game> list = Game.load(this);
                    list.removeIf(x -> x.gameDir.equals(g.gameDir) && !GameList.otherProgram(x.titleId, g.titleId, g.gameDir));
                    Game.save(this, list);
                    PickedNup.forget(this, new File(g.gameDir));
                    refresh();
                    if (after != null) after.run();
                });
    }

    void pickDriverZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        startActivityForResult(i, PICK_DRIVER);
    }

    void pickLosslessDll() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startActivityForResult(i, PICK_DLL);
    }

    void shareLogForTitle(String titleId) { shareLog(titleId); }
    void shareNewestRunLog() { shareLog((String) null); }

    void openOverlayDialog(Runnable onChanged) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        Overlay.rows(this, box, null);
        dev.peanuts.overlay.HudSettings.rows(this, box);
        Ui.sheet(this, "Телеметрия HUD", box).setPositiveButton("Готово", null)
                .setOnDismissListener(d -> { if (onChanged != null) onChanged.run(); }).show();
    }

    void pickDefaultResolutionDialog(Runnable onChanged) {
        int i = Math.max(0, java.util.Arrays.asList(Prefs.WINDOWS).indexOf(Prefs.window(this)));
        new dev.peanuts.ui.Sheet(this).setTitle("Разрешение по умолчанию")
                .setSingleChoiceItems(Prefs.WINDOW_NAMES, i, (d, w) -> {
                    Prefs.window(this, Prefs.WINDOWS[w]);
                    d.dismiss();
                    if (onChanged != null) onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    void pickDefaultFpsCapDialog(Runnable onChanged) {
        int cur = Prefs.fpsCap(this), n = Prefs.FPS_CAPS.length;
        String[] labels = new String[n + 1];
        labels[0] = capLabel(-1);
        int checked = 0;
        for (int k = 0; k < n; k++) {
            int v = Prefs.FPS_CAPS[k];
            labels[k + 1] = capLabel(v);
            if (v == cur) checked = k + 1;
        }
        new dev.peanuts.ui.Sheet(this).setTitle("Лимит FPS по умолчанию")
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    Prefs.fpsCap(this, w == 0 ? -1 : Prefs.FPS_CAPS[w - 1]);
                    d.dismiss();
                    if (onChanged != null) onChanged.run();
                }).setNegativeButton("Отмена", null).show();
    }

    void openFrameGenDialog(Runnable onChanged) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(this);
        File dll = Lsfg.find(this);
        Lsfg.rows(this, box, Lsfg.note + (dll != null ? "" : ". Укажите файл Lossless.dll."), null, () -> {});
        Ui.sheet(this, "Генерация кадров (LSFG)", box).setPositiveButton("Готово", null)
                .setOnDismissListener(d -> { if (onChanged != null) onChanged.run(); })
                .setNeutralButton("Выбрать Lossless.dll", (d, w) -> pickLosslessDll()).show();
    }

    /** The overlay's master switch and its items (Overlay.rows); the main screen's switch follows the master switch */
    private void overlayItems() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        Overlay.rows(this, box, null);
        dev.peanuts.overlay.HudSettings.rows(this, box);   // PEANUTS: overlay style and preset
        Ui.sheet(this, "Overlay", box).setPositiveButton("Done", null).setOnDismissListener(d -> refreshSettings()).show();
    }

    private String resLabel() { return Prefs.windowName(Prefs.window(this), true); }

    /** Game resolution: the window size the host gives the game (DM_WINDOW), from the next start */
    private void gameRes() {
        int i = Math.max(0, java.util.Arrays.asList(Prefs.WINDOWS).indexOf(Prefs.window(this)));
        new dev.peanuts.ui.Sheet(this).setTitle("Game resolution").setSingleChoiceItems(Prefs.WINDOW_NAMES, i, (d, w) -> { Prefs.window(this, Prefs.WINDOWS[w]); refreshSettings(); d.dismiss(); })
                .setNegativeButton("Cancel", null).show();
    }

    static String capLabel(int v) { return v < 0 ? "Default" : v == 0 ? "The game's own" : v + " fps"; }

    /** The frame rate cap the next start uses (Prefs.fpsCap, DM_FPS_TARGET); the in-game panel changes it while the game runs */
    private void fpsCap() {
        int cur = Prefs.fpsCap(this), n = Prefs.FPS_CAPS.length;
        String[] labels = new String[n + 1];
        labels[0] = capLabel(-1);
        int checked = 0;
        for (int k = 0; k < n; k++) {
            int v = Prefs.FPS_CAPS[k];
            labels[k + 1] = capLabel(v);
            if (v == cur) checked = k + 1;
        }
        new dev.peanuts.ui.Sheet(this).setTitle("Frame rate cap")
                .setSingleChoiceItems(labels, checked, (d, w) -> { Prefs.fpsCap(this, w == 0 ? -1 : Prefs.FPS_CAPS[w - 1]); refreshSettings(); d.dismiss(); })
                .setNegativeButton("Cancel", null).show();
    }

    /** Frame generation's settings and the Lossless.dll found (or a manual pick when it is in none of the known places) */
    private void frameGen() {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(this);
        File dll = Lsfg.find(this);
        Lsfg.rows(this, box, Lsfg.note + (dll != null ? "" : ". Put it in Documents/Emulation/bios or Switch2, or pick it."), null, () -> {});
        box.group(Ui.small(this, "Ported from Eden (GPL-3.0-or-later). Lossless.dll is yours; it is never part of the app."));
        Ui.sheet(this, "Frame generation", box).setPositiveButton("Done", null).setOnDismissListener(d -> refreshSettings())
                .setNeutralButton("Pick Lossless.dll", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                    startActivityForResult(i, PICK_DLL);
                }).show();
    }

    private void shareLog() { shareLog((String) null); }

    /** The newest log of a game (titleId), or of any run (null) */
    private void shareLog(String titleId) {
        File log = LogProvider.newest(this, titleId);
        if (log == null) { error(titleId == null ? "No log yet." : "No log of this game yet."); return; }
        shareLog(log);
    }

    /** One log file */
    void shareLog(File log) { shareLog(log, null); }

    /** One log file, with its digest beside it when there is one (ExitWatch's notice: the log of the run that ended and LogDigest's text of it) */
    void shareLog(File log, File digest) {
        Uri uri = LogProvider.uri(log);
        Intent send;
        if (digest == null) send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri);
        else {
            Uri du = LogProvider.uri(digest);
            send = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain").putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(List.of(uri, du)));
        }
        send.putExtra(Intent.EXTRA_SUBJECT, "nxnative log " + log.getName());
        ClipData clip = ClipData.newRawUri(log.getName(), uri);
        if (digest != null) clip.addItem(new ClipData.Item(LogProvider.uri(digest)));
        send.setClipData(clip);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Share " + log.getName()));
    }

    /** A web page (a rule's doc from ExitWatch's notice) in the phone's browser */
    void openLink(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException e) { error("No app can open " + url); }
    }

    void error(String msg) { new dev.peanuts.ui.Sheet(this).setMessage(msg).setPositiveButton("OK", null).show(); }

    private static String padPanelLabel(int v) {
        return PadPanel.OPEN_NAMES[v] + ". By touch: swipe in from the left edge, or the right edge for the quick menu, or Back";   // PEANUTS: the in-game menus (InGamePanel)
    }
    /** By Prefs.ROTATION_NAMES' order */
    private static String rotationLabel(int r) {
        return new String[] {"Landscape: the game window stays horizontal on a phone", "Landscape (fixed): the game window keeps one landscape side and never flips",
                "Reverse landscape (fixed): the game window keeps the other landscape side and never flips", "Automatic: the game follows the phone's rotation, portrait too"}[r];
    }
    /** A default's choice in Settings (no "Default" entry: this is the default) */
    private void pick(String title, String[] items, int cur, java.util.function.IntConsumer set) {
        new dev.peanuts.ui.Sheet(this).setTitle(title).setSingleChoiceItems(items, cur, (d, w) -> { set.accept(w); refreshSettings(); d.dismiss(); }).setNegativeButton("Cancel", null).show();
    }
}
