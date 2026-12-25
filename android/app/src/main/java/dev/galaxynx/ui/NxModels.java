package dev.galaxynx.ui;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Clean public UI data models decoupling {@code dev.galaxynx.ui} from package-private {@code dev.nxnative.android} backend classes.
 */
public final class NxModels {
    private NxModels() {}

    public enum GameStatus {
        READY,
        UPDATING,
        NEEDS_BUILD,
        BUILDING,
        PROBLEM,
        UNSUPPORTED
    }

    public static final class GameItem {
        public final String titleId;
        public final String name;
        public final String gameDir;
        public final String packDir;
        public final long lastUsed;

        public GameStatus status = GameStatus.READY;
        public String statusLabel = "Готова";
        public String statusReason = "";
        public String statusDetail = "";
        public String version = "";
        public String publisher = "";
        public String playedText = "";
        public String driverLabel = "Системный";
        public String fpsLabel = "60 FPS";
        public String resLabel = "1080p";
        public int buildPercent = -1;
        public boolean canBuild;
        public boolean canResume;
        public boolean canRepick;
        public boolean hasSaveProblem;
        public boolean isScannedOnly;
        public String filesSummary = "";
        public Bitmap cover;
        public int accent = NxTheme.ACCENT;

        public GameItem(String titleId, String name, String gameDir, String packDir, long lastUsed) {
            this.titleId = titleId;
            this.name = name;
            this.gameDir = gameDir;
            this.packDir = packDir;
            this.lastUsed = lastUsed;
        }

        public String key() { return titleId + "|" + gameDir; }
    }

    public static final class GameConfig {
        public final String titleId;
        public final String name;
        public final String gameDir;
        public final String packDir;

        public String driverLabel;
        public String resolutionLabel;
        public String consoleModeLabel;
        public String resScaleLabel;
        public String fpsCapLabel;
        public String upscalerLabel;
        public String drsLabel;
        public String crtLabel;
        public String aspectLabel;
        public String languageLabel;
        public boolean hasResolution;
        public boolean hasConsoleMode;
        public boolean hasDrs;
        public boolean lsfgAvailable;
        public boolean lsfgEnabled;
        public boolean stretch;
        public boolean pinThreads;
        public boolean psoAsync;
        public boolean ramSaver;
        public boolean classicPasses;
        public boolean instancedDraws;
        public boolean rumble;
        public boolean pauseOnReturn;
        public boolean cheatsEnabled;
        public String saveSummary;
        public String savePath;
        public String shaderStatus;
        public String extraEnv;
        public int advancedCount;
        public boolean canPrepare;
        public boolean canPinShortcut;

        public GameConfig(String titleId, String name, String gameDir, String packDir) {
            this.titleId = titleId;
            this.name = name;
            this.gameDir = gameDir;
            this.packDir = packDir;
        }
    }

    public static final class DriverItem {
        public final String id;          // "" for System, else folder name
        public final String name;
        public final String version;
        public final String vendor;
        public final String warning;     // null if healthy
        public final boolean system;
        public final boolean selected;
        public final boolean recommended;

        public DriverItem(String id, String name, String version, String vendor, String warning,
                          boolean system, boolean selected, boolean recommended) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.vendor = vendor;
            this.warning = warning;
            this.system = system;
            this.selected = selected;
            this.recommended = recommended;
        }
    }

    public static final class BuildJob {
        public final String titleId;
        public final String name;
        public final String state;        // running, paused, waiting, stopped, done, idle
        public final int stageIndex;      // 0..3 (Импорт/Код, Поиск, Шейдеры, Упаковка)
        public final String stageLabel;
        public final int percent;         // 0..100
        public final int shadersDone;
        public final int shadersTotal;
        public final String detail;
        public final String eta;
        public final String error;
        public final boolean canPause;
        public final boolean canResume;
        public final boolean canCancel;
        public final boolean isOndevice;
        public final int queueId;

        public BuildJob(String titleId, String name, String state, int stageIndex, String stageLabel,
                        int percent, int shadersDone, int shadersTotal, String detail, String eta,
                        String error, boolean canPause, boolean canResume, boolean canCancel,
                        boolean isOndevice, int queueId) {
            this.titleId = titleId;
            this.name = name;
            this.state = state;
            this.stageIndex = stageIndex;
            this.stageLabel = stageLabel;
            this.percent = percent;
            this.shadersDone = shadersDone;
            this.shadersTotal = shadersTotal;
            this.detail = detail;
            this.eta = eta;
            this.error = error;
            this.canPause = canPause;
            this.canResume = canResume;
            this.canCancel = canCancel;
            this.isOndevice = isOndevice;
            this.queueId = queueId;
        }
    }

    public static final class BuildsSnapshot {
        public BuildJob active;
        public final List<BuildJob> queue = new ArrayList<>();
        public final List<BuildJob> stopped = new ArrayList<>();
        public String waitReason = "";
        public int socTempC = -1;
        public float ramUsedGb = -1f;
        public float ramTotalGb = -1f;
        public boolean keepScreenOn;
        public boolean onlyCharging;
        public boolean overnight;
    }

    public static final class SystemSnapshot {
        public String buildId = "";
        public String buildTag = "";
        public String activeDriver = "Системный";
        public String defaultResolution = "1080p";
        public String defaultConsoleMode = "По игре";
        public String defaultResScale = "1x";
        public String defaultFpsCap = "60 FPS";
        public String defaultUpscaler = "SGSR 1";
        public String defaultDrs = "40%";
        public String defaultCrt = "Выкл";
        public String lsfgSummary = "Выкл";
        public String overlaySummary = "Вкл";
        public String controllersSummary = "";
        public String rotationLabel = "Альбомная";
        public String padPanelLabel = "";
        public String consoleLangLabel = "Язык телефона";
        public String timeOfDayLabel = "Системное";
        public String usersSummary = "";
        public int advancedCount;
        public boolean overlayOn;
        public boolean pinThreads;
        public boolean keepScreenPreparing;
        public boolean hasAllFilesAccess;
        public boolean hasKeys;
        public boolean hasFonts;
        public boolean directNsp;
        public int gameDirsCount;
        public int addonDirsCount;
        public String gameDirsSummary = "";
        public String firmwareStatus = "";
        public boolean testerRows;
        public boolean adbControlVisible;
        public boolean adbControlOn;
        public int supportedGamesCount;
    }

    public static final class SetupSnapshot {
        public boolean hasAccess;
        public boolean hasKeys;
        public boolean keysRejected;
        public boolean hasFonts;
        public boolean firmwareBusy;
        public String firmwareState = "";
        public final List<String> gameDirs = new ArrayList<>();
        public final List<String> addonDirs = new ArrayList<>();
    }
}
