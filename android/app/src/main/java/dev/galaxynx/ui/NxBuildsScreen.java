package dev.galaxynx.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Clean Zero-Overlap Shader Compiler & Build Queue Screen (Samsung Galaxy S24 Ultra).
 */
public final class NxBuildsScreen extends FrameLayout {
    private static final String[] STAGES = {"Код", "Поиск", "Шейдеры", "Пак"};

    private final NxHostActions host;
    private final Consumer<Boolean> onActiveChanged;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ScrollView scroll;
    private final LinearLayout body;
    private boolean polling;
    private boolean lastActive;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!polling) return;
            refresh();
            handler.postDelayed(this, 1200L);
        }
    };

    public NxBuildsScreen(Context c, NxHostActions host, Consumer<Boolean> onActiveChanged) {
        super(c);
        this.host = host;
        this.onActiveChanged = onActiveChanged;
        setBackgroundColor(NxTheme.BG_VOID);

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void applyInsets(int l, int t, int r, int b) {
        int h = NxTheme.dp(getContext(), 16);
        body.setPadding(l + h, t + NxTheme.dp(getContext(), 12), r + h, b + NxTheme.dp(getContext(), 20));
    }

    public void startPolling() {
        if (polling) return;
        polling = true;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1200L);
    }

    public void stopPolling() {
        polling = false;
        handler.removeCallbacks(tick);
    }

    public boolean hasActiveJob() { return lastActive; }

    public void refresh() {
        Context c = getContext();
        NxModels.BuildsSnapshot snap = host.loadBuilds();
        boolean activeNow = snap.active != null && ("running".equals(snap.active.state) || "paused".equals(snap.active.state));
        if (activeNow != lastActive) {
            lastActive = activeNow;
            if (onActiveChanged != null) onActiveChanged.accept(activeNow);
        }

        body.removeAllViews();

        // Title header + S24U SoC Temp pill
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(c);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView heading = NxTheme.label(c, "Сборки", 22f, NxTheme.TEXT_PRIMARY, 800);
        heading.setSingleLine(true);
        TextView sub = NxTheme.label(c, "Компиляция кода и шейдеров · Adreno 750", 12.5f, NxTheme.TEXT_SECONDARY, 500);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(heading);
        titleCol.addView(sub);
        top.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (snap.socTempC > 0) {
            int col = snap.socTempC >= 80 ? NxTheme.STATUS_DANGER : snap.socTempC >= 68 ? NxTheme.STATUS_WARN : NxTheme.STATUS_OK;
            TextView pill = NxComponents.statusPill(c, "SoC " + snap.socTempC + "°C", col);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.leftMargin = NxTheme.dp(c, 10);
            top.addView(pill, plp);
        }
        body.addView(top);

        if (snap.ramUsedGb > 0 && snap.ramTotalGb > 0) {
            TextView ram = NxTheme.mono(c, String.format(Locale.ROOT, "ОЗУ S24 Ultra: %.1f / %.1f ГБ", snap.ramUsedGb, snap.ramTotalGb),
                    11.5f, NxTheme.TEXT_MUTED, 600);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = NxTheme.dp(c, 6);
            body.addView(ram, rlp);
        }

        if (snap.waitReason != null && !snap.waitReason.isEmpty()) {
            TextView wait = NxComponents.statusPill(c, "Ожидание: " + snap.waitReason, NxTheme.STATUS_WARN);
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.topMargin = NxTheme.dp(c, 10);
            body.addView(wait, wlp);
        }

        // Active Build Card or Idle Card
        if (snap.active != null) {
            body.addView(buildActiveHeroCard(c, snap.active));
        } else {
            LinearLayout idle = new LinearLayout(c);
            idle.setOrientation(LinearLayout.VERTICAL);
            idle.setGravity(Gravity.CENTER_HORIZONTAL);
            idle.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, NxTheme.GLASS_STROKE, 20));
            idle.setPadding(NxTheme.dp(c, 20), NxTheme.dp(c, 24), NxTheme.dp(c, 20), NxTheme.dp(c, 22));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = NxTheme.dp(c, 14);
            idle.setLayoutParams(ilp);

            idle.addView(NxIcons.view(c, NxIcons.Glyph.CHECK, NxTheme.STATUS_OK, 34),
                    new LinearLayout.LayoutParams(NxTheme.dp(c, 34), NxTheme.dp(c, 34)));
            TextView h = NxTheme.label(c, "Нет активных сборок", 17f, NxTheme.TEXT_PRIMARY, 700);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = NxTheme.dp(c, 10);
            idle.addView(h, hlp);
            TextView s = NxTheme.label(c, "Выберите игру во вкладке «Игры» и нажмите «Собрать» — здесь отобразится живой прогресс компиляции и ETA.",
                    13f, NxTheme.TEXT_SECONDARY, 400);
            s.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = NxTheme.dp(c, 6);
            idle.addView(s, slp);
            body.addView(idle);
        }

        // Queue
        if (!snap.queue.isEmpty()) {
            body.addView(NxComponents.sectionHeader(c, "Очередь (" + snap.queue.size() + ")"));
            LinearLayout qCard = NxComponents.glassGroup(c);
            for (int i = 0; i < snap.queue.size(); i++) {
                NxModels.BuildJob qj = snap.queue.get(i);
                if (i > 0) qCard.addView(NxComponents.divider(c));
                qCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.BUILDS, qj.name, "В очереди · " + qj.titleId, "Отменить",
                        v -> { host.cancelBuild(qj); refresh(); }));
            }
            body.addView(qCard);
        }

        // Stopped / Failed
        if (!snap.stopped.isEmpty()) {
            body.addView(NxComponents.sectionHeader(c, "Остановленные"));
            LinearLayout sCard = NxComponents.glassGroup(c);
            for (int i = 0; i < snap.stopped.size(); i++) {
                NxModels.BuildJob sj = snap.stopped.get(i);
                if (i > 0) sCard.addView(NxComponents.divider(c));
                String err = sj.error != null && !sj.error.isEmpty() ? sj.error : "Остановлена";
                sCard.addView(NxComponents.actionRow(c, NxIcons.Glyph.LOG, sj.name, err, "Скрыть",
                        v -> { host.dismissStoppedBuild(sj); refresh(); }));
            }
            body.addView(sCard);
        }

        // Build preferences
        body.addView(NxComponents.sectionHeader(c, "Условия сборки"));
        LinearLayout prefCard = NxComponents.glassGroup(c);
        prefCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.BOLT, "Не гасить экран при сборке",
                "Не даёт Android усыплять компилятор шейдеров", snap.keepScreenOn,
                on -> host.setBuildPref("keep_screen", on)));
        prefCard.addView(NxComponents.divider(c));
        prefCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.SHIELD, "Новые сборки только на зарядке",
                "Текущая сборка продолжится без паузы", snap.onlyCharging,
                on -> host.setBuildPref("only_charging", on)));
        prefCard.addView(NxComponents.divider(c));
        prefCard.addView(NxComponents.switchRow(c, NxIcons.Glyph.PAUSE, "Ночной режим (23:00 – 07:00)",
                "Откладывать очередь до ночи", snap.overnight,
                on -> host.setBuildPref("overnight", on)));
        body.addView(prefCard);
    }

    private View buildActiveHeroCard(Context c, NxModels.BuildJob job) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(NxGlass.card(c, NxTheme.BG_ELEVATED, NxTheme.GLASS_STROKE, 20));
        card.setPadding(NxTheme.dp(c, 16), NxTheme.dp(c, 16), NxTheme.dp(c, 16), NxTheme.dp(c, 16));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = NxTheme.dp(c, 14);
        card.setLayoutParams(clp);

        int accent = "paused".equals(job.state) ? NxTheme.STATUS_WARN
                : "stopped".equals(job.state) ? NxTheme.STATUS_DANGER
                : NxTheme.ACCENT;

        LinearLayout heroRow = new LinearLayout(c);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.CENTER_VERTICAL);

        // Compact 80dp circular progress ring
        FrameLayout ringWrap = new FrameLayout(c);
        NxComponents.ProgressRingView ring = new NxComponents.ProgressRingView(c);
        ring.setProgress(Math.max(0, job.percent) / 100f, accent);
        int rsz = NxTheme.dp(c, 80);
        ringWrap.addView(ring, new LayoutParams(rsz, rsz));
        TextView pct = NxTheme.mono(c, Math.max(0, job.percent) + "%", 18f, NxTheme.TEXT_PRIMARY, 800);
        ringWrap.addView(pct, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(rsz, rsz);
        rlp.rightMargin = NxTheme.dp(c, 14);
        heroRow.addView(ringWrap, rlp);

        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(NxComponents.statusPill(c,
                "paused".equals(job.state) ? "На паузе" : "stopped".equals(job.state) ? "Ошибка" : "Компиляция",
                accent));
        TextView name = NxTheme.label(c, job.name, 16.5f, NxTheme.TEXT_PRIMARY, 800);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = NxTheme.dp(c, 6);
        info.addView(name, nlp);

        String stageText = job.stageLabel != null && !job.stageLabel.isEmpty() ? job.stageLabel : "Подготовка…";
        TextView stTv = NxTheme.label(c, stageText, 12.5f, NxTheme.TEXT_SECONDARY, 500);
        stTv.setSingleLine(true);
        stTv.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(stTv);

        if (job.shadersTotal > 0) {
            TextView sh = NxTheme.mono(c, String.format(Locale.getDefault(), "Шейдеры: %,d / %,d", job.shadersDone, job.shadersTotal),
                    12f, accent, 700);
            LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            shlp.topMargin = NxTheme.dp(c, 4);
            info.addView(sh, shlp);
        }
        if (job.eta != null && !job.eta.isEmpty()) {
            info.addView(NxTheme.mono(c, "Осталось: " + job.eta, 11.5f, NxTheme.TEXT_MUTED, 600));
        }
        heroRow.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(heroRow);

        // 4-Stage Pipeline Stepper
        LinearLayout stepper = new LinearLayout(c);
        stepper.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < STAGES.length; i++) {
            boolean done = i < job.stageIndex;
            boolean active = i == job.stageIndex;
            int col = done ? NxTheme.STATUS_OK : active ? accent : NxTheme.TEXT_MUTED;
            LinearLayout step = new LinearLayout(c);
            step.setOrientation(LinearLayout.VERTICAL);
            step.setGravity(Gravity.CENTER_HORIZONTAL);
            View bar = new View(c);
            bar.setBackground(NxGlass.round(c, done || active ? col : 0x22FFFFFF, 0, 999));
            step.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NxTheme.dp(c, 4)));
            TextView lbl = NxTheme.label(c, STAGES[i], 10.5f, col, active ? 700 : 500);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = NxTheme.dp(c, 5);
            step.addView(lbl, llp);
            LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) stlp.leftMargin = NxTheme.dp(c, 6);
            stepper.addView(step, stlp);
        }
        LinearLayout.LayoutParams stRowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stRowLp.topMargin = NxTheme.dp(c, 14);
        card.addView(stepper, stRowLp);

        if (job.detail != null && !job.detail.isEmpty()) {
            TextView det = NxTheme.label(c, job.detail, 12f, NxTheme.TEXT_SECONDARY, 400);
            det.setMaxLines(2);
            det.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = NxTheme.dp(c, 10);
            card.addView(det, dlp);
        }

        // Balanced 50/50 Primary Controls + Full-Width Log Row — ZERO overflow!
        View primaryBtn = null;
        if (job.canPause) {
            primaryBtn = NxComponents.glassButton(c, NxIcons.Glyph.PAUSE, "Пауза", NxTheme.STATUS_WARN, v -> { host.pauseBuild(job); refresh(); });
        } else if (job.canResume) {
            primaryBtn = NxComponents.heroPlayButton(c, NxIcons.Glyph.PLAY, "Продолжить", NxTheme.ACCENT, v -> { host.resumeBuild(job); refresh(); });
        }

        View cancelBtn = job.canCancel
                ? NxComponents.glassButton(c, NxIcons.Glyph.STOP, "Отмена", NxTheme.STATUS_DANGER, v -> { host.cancelBuild(job); refresh(); })
                : null;

        if (primaryBtn != null && cancelBtn != null) {
            LinearLayout pair = NxComponents.rowPair(c, primaryBtn, cancelBtn);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = NxTheme.dp(c, 14);
            card.addView(pair, plp);
        } else if (primaryBtn != null || cancelBtn != null) {
            View single = primaryBtn != null ? primaryBtn : cancelBtn;
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = NxTheme.dp(c, 14);
            card.addView(single, slp);
        }

        LinearLayout logBtn = NxComponents.glassButton(c, NxIcons.Glyph.LOG, "Поделиться логом сборки", NxTheme.TEXT_PRIMARY,
                v -> host.shareBuildLog(job.titleId));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = NxTheme.dp(c, 8);
        card.addView(logBtn, llp);

        return card;
    }
}
