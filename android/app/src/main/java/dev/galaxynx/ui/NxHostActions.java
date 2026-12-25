package dev.galaxynx.ui;

import java.util.List;
import java.util.function.Consumer;

/**
 * Bridge contract implemented in {@code dev.nxnative.android.NxMainBridge} so the new Console Hero UI
 * invokes every real launcher backend capability without cross-package visibility issues.
 */
public interface NxHostActions {
    // Setup Wizard & Library Folders
    boolean isSetupNeeded();
    NxModels.SetupSnapshot loadSetupState();
    void finishSetup();
    void pickGamesFolder();
    void pickAddonsFolder();
    void openLibraryFolders();
    void rescanLibrary();
    void reopenSetupWizard();

    // Library & Games
    boolean hasAllFilesAccess();
    void openAllFilesAccess();
    String activeDriverShort();
    String buildId();
    void loadLibraryAsync(Consumer<List<NxModels.GameItem>> onLoaded);
    void onAddGame();
    void onLaunchGame(NxModels.GameItem item);
    void onPrimaryAction(NxModels.GameItem item);
    void onOpenScannedFiles(NxModels.GameItem item);
    void onQuickPrepareGame(NxModels.GameItem item, boolean again);
    void onRemoveGame(NxModels.GameItem item, Runnable after);

    // Per-Game Hub
    NxModels.GameConfig loadGameConfig(NxModels.GameItem item);
    void pickGameDriver(NxModels.GameItem item, Runnable onChanged);
    void pickGameResolution(NxModels.GameItem item, Runnable onChanged);
    void pickGameConsoleMode(NxModels.GameItem item, Runnable onChanged);
    void pickGameResScale(NxModels.GameItem item, Runnable onChanged);
    void pickGameFpsCap(NxModels.GameItem item, Runnable onChanged);
    void pickGameUpscaler(NxModels.GameItem item, Runnable onChanged);
    void pickGameDrs(NxModels.GameItem item, Runnable onChanged);
    void pickGameCrt(NxModels.GameItem item, Runnable onChanged);
    void pickGameLanguage(NxModels.GameItem item, Runnable onChanged);
    void openGameLsfg(NxModels.GameItem item, Runnable onChanged);
    void setGameBool(NxModels.GameItem item, String key, boolean val);
    void setGameExtraEnv(NxModels.GameItem item, String envText);
    void openGameAdvanced(NxModels.GameItem item, Runnable onChanged);
    void resetGameSettings(NxModels.GameItem item, Runnable onChanged);
    void backupGameSave(NxModels.GameItem item);
    void restoreGameSave(NxModels.GameItem item);
    void importGameSave(NxModels.GameItem item);
    void deleteGameSave(NxModels.GameItem item);
    void openGameFolders(NxModels.GameItem item);
    void exportGamePack(NxModels.GameItem item);
    void importGamePack(NxModels.GameItem item);
    void pinGameShortcut(NxModels.GameItem item);
    void openGameMods(NxModels.GameItem item);
    void openGameCheats(NxModels.GameItem item);
    void shareGameLog(NxModels.GameItem item);
    void showGameDetails(NxModels.GameItem item);

    // Builds Command Center
    NxModels.BuildsSnapshot loadBuilds();
    void pauseBuild(NxModels.BuildJob job);
    void resumeBuild(NxModels.BuildJob job);
    void cancelBuild(NxModels.BuildJob job);
    void dismissStoppedBuild(NxModels.BuildJob job);
    void shareBuildLog(String titleId);
    void setBuildPref(String key, boolean val);

    // Drivers Hub (Adreno 750)
    List<NxModels.DriverItem> loadDrivers();
    void selectGlobalDriver(NxModels.DriverItem driver, Runnable onChanged);
    void installDriverZip();
    void downloadDriverOnline();
    void removeDriver(NxModels.DriverItem driver, Runnable onChanged);
    void openReadinessCheck();
    void openGraphicsSelftest();

    // System Settings
    NxModels.SystemSnapshot loadSystem();
    void pickDefaultResolution(Runnable onChanged);
    void pickDefaultConsoleMode(Runnable onChanged);
    void pickDefaultResScale(Runnable onChanged);
    void pickDefaultFpsCap(Runnable onChanged);
    void pickDefaultUpscaler(Runnable onChanged);
    void pickDefaultDrs(Runnable onChanged);
    void pickDefaultCrt(Runnable onChanged);
    void openDefaultLsfg(Runnable onChanged);
    void openOverlaySettings(Runnable onChanged);
    void setSystemBool(String key, boolean val, Runnable onChanged);
    void openControllers();
    void openTouchControls();
    void pickRotation(Runnable onChanged);
    void pickPadPanel(Runnable onChanged);
    void pickConsoleLanguage(Runnable onChanged);
    void openTimeOfDay(Runnable onChanged);
    void openUsers(Runnable onChanged);
    void openGlobalAdvanced(Runnable onChanged);
    void openFolders();
    void openStorageCleanup();
    void pickProdKeys();
    void pickFirmwareFolder();
    void shareNewestLog();
    void checkUpdates();
    void openWiki();
    void showSupportedGames();
}
