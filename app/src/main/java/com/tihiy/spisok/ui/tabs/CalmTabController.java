package com.tihiy.spisok.ui.tabs;

import android.app.TimePickerDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.model.AppModels.UserPrefs;
import com.tihiy.spisok.receiver.ReminderReceiver;
import com.tihiy.spisok.ui.AppHost;
import com.tihiy.spisok.ui.BreathingOrbView;
import com.tihiy.spisok.ui.ProgressRingView;
import com.tihiy.spisok.ui.UiKit;

import java.util.Locale;

public class CalmTabController {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView rootScroll;
    private final LinearLayout contentCol;

    // Breathing state
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BreathingOrbView breathOrb;
    private TextView breathPhaseTv;
    private TextView breathBtn;
    private TextView breathCountTv;
    private String breathMode = "box"; // "box" or "478"
    private boolean breathRunning = false;
    private int breathCycles = 0;

    // Quiet Focus Timer state
    private CountDownTimer focusTimer;
    private boolean timerRunning = false;
    private long timerTotalMs = 15 * 60 * 1000L;
    private long timerLeftMs = 15 * 60 * 1000L;
    private String timerTaskName = "";
    private ProgressRingView timerRing;
    private TextView timerSubTv;

    // OTA views synced across re-renders
    private String otaStatusMessage = "Готово к проверке обновлений";
    private boolean otaHasInstallable = false;
    private String otaDownloadBtnLabel = "Скачать и установить";
    private boolean otaDownloading = false;

    public CalmTabController(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        this.rootScroll = UiKit.makeCleanScroll(ctx);
        this.contentCol = new LinearLayout(ctx);
        this.contentCol.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 14);
        this.contentCol.setPadding(p, UiKit.dp(ctx, 10), p, UiKit.dp(ctx, 88));
        this.rootScroll.addView(contentCol, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public View getView() {
        return rootScroll;
    }

    public void startBreathingQuick() {
        if (!breathRunning) toggleBreathing();
    }

    public void startFocusTimerPreset(int minutes, String taskTitle) {
        stopFocusTimer();
        timerTotalMs = minutes * 60L * 1000L;
        timerLeftMs = timerTotalMs;
        timerTaskName = taskTitle != null ? taskTitle : "";
        startFocusTimer();
        render();
    }

    public void updateOtaStatus(String msg, boolean showInstallBtn, boolean downloading, String dlLabel) {
        this.otaStatusMessage = msg;
        this.otaHasInstallable = showInstallBtn;
        this.otaDownloading = downloading;
        if (dlLabel != null) this.otaDownloadBtnLabel = dlLabel;
        render();
    }

    public void releaseTimers() {
        stopBreathing();
        stopFocusTimer();
    }

    public void render() {
        contentCol.removeAllViews();
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();
        AppRepository repo = host.repo();
        UserPrefs prefs = repo.prefs;

        // 1. Native 60fps Breathing Orb Card
        LinearLayout bCard = UiKit.makeCard(ctx, th, glass, 16f);
        TextView bTitle = new TextView(ctx);
        bTitle.setText("Дыхание от тревоги");
        bTitle.setTextColor(th.text);
        bTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        bTitle.setTypeface(null, Typeface.BOLD);
        bCard.addView(bTitle, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        HorizontalScrollView bModes = UiKit.makeCleanHScroll(ctx);
        LinearLayout bModeRow = new LinearLayout(ctx);
        bModeRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView boxBtn = UiKit.makeChip(ctx, "Квадрат 4-4-4-4", th, "box".equals(breathMode));
        boxBtn.setOnClickListener(v -> {
            breathMode = "box";
            if (breathRunning) stopBreathing();
            render();
        });
        bModeRow.addView(boxBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));

        TextView m478Btn = UiKit.makeChip(ctx, "Спокойствие 4-7-8", th, "478".equals(breathMode));
        m478Btn.setOnClickListener(v -> {
            breathMode = "478";
            if (breathRunning) stopBreathing();
            render();
        });
        bModeRow.addView(m478Btn);
        bModes.addView(bModeRow);
        bCard.addView(bModes, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        breathOrb = new BreathingOrbView(ctx);
        breathOrb.setThemeColors(th.primary, th.secondary, th.border);
        int orbSz = UiKit.dp(ctx, 156);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(orbSz, orbSz);
        olp.gravity = Gravity.CENTER_HORIZONTAL;
        bCard.addView(breathOrb, olp);

        breathPhaseTv = new TextView(ctx);
        breathPhaseTv.setText(breathRunning ? "Дышите спокойно..." : "Нажмите «Начать»");
        breathPhaseTv.setTextColor(th.text);
        breathPhaseTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        breathPhaseTv.setTypeface(null, Typeface.BOLD);
        breathPhaseTv.setGravity(Gravity.CENTER);
        bCard.addView(breathPhaseTv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 10)));

        LinearLayout bFoot = new LinearLayout(ctx);
        bFoot.setOrientation(LinearLayout.HORIZONTAL);
        bFoot.setGravity(Gravity.CENTER);
        breathBtn = UiKit.makeButton(ctx, breathRunning ? "Стоп" : "Начать", th.primary, th.onPrimary, 0, 14f);
        breathBtn.setOnClickListener(v -> {
            host.haptic(v);
            toggleBreathing();
        });
        bFoot.addView(breathBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 14), 0));

        breathCountTv = new TextView(ctx);
        breathCountTv.setText("Циклов: " + breathCycles);
        breathCountTv.setTextColor(th.mutedText);
        breathCountTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        bFoot.addView(breathCountTv);
        bCard.addView(bFoot);
        contentCol.addView(bCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 2. Native Quiet Focus Timer Card
        LinearLayout tCard = UiKit.makeCard(ctx, th, glass, 14f);
        LinearLayout tTop = new LinearLayout(ctx);
        tTop.setOrientation(LinearLayout.HORIZONTAL);
        tTop.setGravity(Gravity.CENTER_VERTICAL);

        timerRing = new ProgressRingView(ctx);
        timerRing.setColors(th.border, th.primary, th.text);
        int trSz = UiKit.dp(ctx, 58);
        tTop.addView(timerRing, UiKit.lpMargin(trSz, trSz, 0, 0, UiKit.dp(ctx, 12), 0));
        syncTimerUi();

        LinearLayout tMeta = new LinearLayout(ctx);
        tMeta.setOrientation(LinearLayout.VERTICAL);
        tMeta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tTitle = new TextView(ctx);
        tTitle.setText("Таймер фокуса");
        tTitle.setTextColor(th.text);
        tTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tTitle.setTypeface(null, Typeface.BOLD);
        tMeta.addView(tTitle);

        timerSubTv = new TextView(ctx);
        timerSubTv.setTextColor(th.mutedText);
        timerSubTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        timerSubTv.setText(timerTaskName.isEmpty() ? "Без жёстких дедлайнов · 5, 15 или 25 мин" : "Дело: " + timerTaskName);
        tMeta.addView(timerSubTv);
        tTop.addView(tMeta);

        TextView tStartBtn = UiKit.makeButton(ctx, timerRunning ? "Пауза" : "Старт", th.secondary, th.onSecondary, 0, 12f);
        tStartBtn.setOnClickListener(v -> {
            host.haptic(v);
            if (timerRunning) stopFocusTimer();
            else startFocusTimer();
            render();
        });
        tTop.addView(tStartBtn);
        tCard.addView(tTop);

        LinearLayout presetsRow = new LinearLayout(ctx);
        presetsRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] mins = {5, 15, 25};
        for (int m : mins) {
            boolean active = timerTotalMs == m * 60L * 1000L;
            TextView pBtn = UiKit.makeChip(ctx, m + " мин", th, active);
            pBtn.setOnClickListener(v -> {
                stopFocusTimer();
                timerTotalMs = m * 60L * 1000L;
                timerLeftMs = timerTotalMs;
                render();
            });
            presetsRow.addView(pBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        }
        tCard.addView(presetsRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 10), 0, 0));
        contentCol.addView(tCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 3. Appearance, Themes, Speed, Onboarding & Welcome
        LinearLayout aCard = UiKit.makeCard(ctx, th, glass, 14f);
        TextView aTitle = new TextView(ctx);
        aTitle.setText("Оформление, анимации и вход");
        aTitle.setTextColor(th.text);
        aTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        aTitle.setTypeface(null, Typeface.BOLD);
        aCard.addView(aTitle, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        LinearLayout aRow1 = new LinearLayout(ctx);
        aRow1.setOrientation(LinearLayout.HORIZONTAL);
        TextView themesBtn = UiKit.makeButton(ctx, "🎨 Темы и стекло", th.secondary, th.onSecondary, 0, 12f);
        themesBtn.setOnClickListener(v -> host.openThemeSheet());
        aRow1.addView(themesBtn, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) themesBtn.getLayoutParams()).weight = 1f;

        TextView welcomeCfgBtn = UiKit.makeButton(ctx, "👋 Приветствие", th.bg, th.text, th.border, 12f);
        welcomeCfgBtn.setOnClickListener(v -> host.openWelcomeSheet());
        aRow1.addView(welcomeCfgBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        aCard.addView(aRow1, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        LinearLayout aRow2 = new LinearLayout(ctx);
        aRow2.setOrientation(LinearLayout.HORIZONTAL);
        TextView showWelBtn = UiKit.makeButton(ctx, "Показать вход", th.bg, th.text, th.border, 12f);
        showWelBtn.setOnClickListener(v -> host.showWelcomeOverlay(true));
        aRow2.addView(showWelBtn, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) showWelBtn.getLayoutParams()).weight = 1f;

        TextView obBtn = UiKit.makeButton(ctx, "🎓 Обучение", th.bg, th.text, th.border, 12f);
        obBtn.setOnClickListener(v -> host.showOnboardingOverlay());
        aRow2.addView(obBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        aCard.addView(aRow2);
        contentCol.addView(aCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 4. Notifications (Morning / Midday / Evening + Test) & JSON Backup
        LinearLayout nCard = UiKit.makeCard(ctx, th, glass, 14f);
        LinearLayout nHdr = new LinearLayout(ctx);
        nHdr.setOrientation(LinearLayout.HORIZONTAL);
        nHdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView nTitle = new TextView(ctx);
        nTitle.setText("Уведомления и копия");
        nTitle.setTextColor(th.text);
        nTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        nTitle.setTypeface(null, Typeface.BOLD);
        nHdr.addView(nTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView testNotifBtn = UiKit.makeButton(ctx, "🔔 Тест", th.secondary, th.onSecondary, 0, 10f);
        testNotifBtn.setOnClickListener(v -> host.sendTestNotification());
        nHdr.addView(testNotifBtn);
        nCard.addView(nHdr, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        nCard.addView(makeDailySlotRow("☀️ Утренний фокус", prefs.reminderEnabled, prefs.reminderHour, prefs.reminderMinute,
                (hh, mm) -> { prefs.reminderHour = hh; prefs.reminderMinute = mm; prefs.reminderEnabled = true; repo.savePrefs(); host.syncNotificationsAndAlarms(); render(); },
                () -> { prefs.reminderEnabled = !prefs.reminderEnabled; repo.savePrefs(); host.syncNotificationsAndAlarms(); render(); }, th),
                UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 6)));

        nCard.addView(makeDailySlotRow("🫧 Дневная пауза", prefs.middayReminderEnabled, prefs.middayHour, prefs.middayMinute,
                (hh, mm) -> { prefs.middayHour = hh; prefs.middayMinute = mm; prefs.middayReminderEnabled = true; repo.savePrefs(); host.syncNotificationsAndAlarms(); render(); },
                () -> { prefs.middayReminderEnabled = !prefs.middayReminderEnabled; repo.savePrefs(); host.syncNotificationsAndAlarms(); render(); }, th),
                UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 6)));

        nCard.addView(makeDailySlotRow("🌙 Вечерний итог", prefs.eveningReminderEnabled, prefs.eveningHour, prefs.eveningMinute,
                (hh, mm) -> { prefs.eveningHour = hh; prefs.eveningMinute = mm; prefs.eveningReminderEnabled = true; repo.savePrefs(); host.syncNotificationsAndAlarms(); render(); },
                () -> { prefs.eveningReminderEnabled = !prefs.eveningReminderEnabled; repo.savePrefs(); host.syncNotificationsAndAlarms(); render(); }, th),
                UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        TextView taskRemHint = new TextView(ctx);
        taskRemHint.setText("Напоминание к любой задаче также можно поставить в самой карточке («🔔 Напомнить»).");
        taskRemHint.setTextColor(th.mutedText);
        taskRemHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        nCard.addView(taskRemHint, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        LinearLayout bkRow = new LinearLayout(ctx);
        bkRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView expBtn = UiKit.makeButton(ctx, "Экспорт JSON", th.bg, th.text, th.border, 12f);
        expBtn.setOnClickListener(v -> host.exportBackup());
        bkRow.addView(expBtn, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) expBtn.getLayoutParams()).weight = 1f;

        TextView impBtn = UiKit.makeButton(ctx, "Импорт JSON", th.bg, th.text, th.border, 12f);
        impBtn.setOnClickListener(v -> host.importBackup());
        bkRow.addView(impBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nCard.addView(bkRow);
        contentCol.addView(nCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 5. OTA Updates ("По воздуху")
        LinearLayout otaCard = UiKit.makeCard(ctx, th, glass, 14f);
        LinearLayout otaTop = new LinearLayout(ctx);
        otaTop.setOrientation(LinearLayout.HORIZONTAL);
        otaTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView otaLbl = new TextView(ctx);
        otaLbl.setText("Обновления «по воздуху»");
        otaLbl.setTextColor(th.text);
        otaLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        otaLbl.setTypeface(null, Typeface.BOLD);
        otaTop.addView(otaLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView verBadge = UiKit.makeButton(ctx, "v" + getVerName(), th.secondary, th.onSecondary, 0, 99f);
        verBadge.setMinHeight(0);
        verBadge.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 10), UiKit.dp(ctx, 4));
        otaTop.addView(verBadge);
        otaCard.addView(otaTop, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        EditText otaInput = UiKit.makeInput(ctx, th, "URL manifest.json или GitHub Releases API", prefs.otaUrl, 1);
        otaCard.addView(otaInput, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        LinearLayout otaBtns = new LinearLayout(ctx);
        otaBtns.setOrientation(LinearLayout.HORIZONTAL);
        otaBtns.setGravity(Gravity.CENTER_VERTICAL);
        TextView otaStat = new TextView(ctx);
        otaStat.setText(otaStatusMessage);
        otaStat.setTextColor(th.mutedText);
        otaStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        otaBtns.addView(otaStat, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) otaStat.getLayoutParams()).weight = 1f;

        TextView checkBtn = UiKit.makeButton(ctx, "Проверить", th.primary, th.onPrimary, 0, 12f);
        checkBtn.setOnClickListener(v -> {
            String url = otaInput.getText().toString().trim();
            prefs.otaUrl = url;
            repo.savePrefs();
            if (url.isEmpty()) {
                host.toast("Вставьте URL манифеста или GitHub Releases");
                return;
            }
            otaStatusMessage = "Проверяю сервер...";
            otaHasInstallable = false;
            render();
            host.checkOta(url);
        });
        otaBtns.addView(checkBtn);
        otaCard.addView(otaBtns);

        if (otaHasInstallable) {
            TextView instBtn = UiKit.makeButton(ctx, otaDownloadBtnLabel, th.secondary, th.onSecondary, th.primary, 12f);
            instBtn.setEnabled(!otaDownloading);
            instBtn.setOnClickListener(v -> host.installPendingOta());
            otaCard.addView(instBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 8), 0, 0));
        }
        contentCol.addView(otaCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 6. About & Author Card
        LinearLayout aboutCard = UiKit.makeCard(ctx, th, glass, 14f);
        LinearLayout abRow = new LinearLayout(ctx);
        abRow.setOrientation(LinearLayout.HORIZONTAL);
        abRow.setGravity(Gravity.CENTER_VERTICAL);

        abRow.addView(UiKit.makeAppIconView(ctx, repo.getAppIconBitmap(UiKit.dp(ctx, 44)), th, 44),
                UiKit.lpMargin(UiKit.dp(ctx, 44), UiKit.dp(ctx, 44), 0, 0, UiKit.dp(ctx, 12), 0));

        LinearLayout abMeta = new LinearLayout(ctx);
        abMeta.setOrientation(LinearLayout.VERTICAL);
        abMeta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView abTitle = new TextView(ctx);
        abTitle.setText("Vanilla · Нативный Android");
        abTitle.setTextColor(th.text);
        abTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        abTitle.setTypeface(null, Typeface.BOLD);
        abMeta.addView(abTitle);

        TextView abSub = new TextView(ctx);
        abSub.setText("Автор приложения: TheBestLol2 · v" + getVerName());
        abSub.setTextColor(th.mutedText);
        abSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        abMeta.addView(abSub);
        abRow.addView(abMeta);

        if (prefs.appIconPhotoId != null && !prefs.appIconPhotoId.isEmpty()) {
            TextView resetIcon = UiKit.makeButton(ctx, "Сброс иконки", th.bg, th.text, th.border, 10f);
            resetIcon.setOnClickListener(v -> {
                prefs.appIconPhotoId = "";
                repo.savePrefs();
                host.toast("Стандартная иконка");
                host.renderAll();
            });
            abRow.addView(resetIcon);
        }
        aboutCard.addView(abRow);
        contentCol.addView(aboutCard);
    }

    private void toggleBreathing() {
        if (breathRunning) {
            stopBreathing();
            return;
        }
        breathRunning = true;
        if (breathBtn != null) breathBtn.setText("Стоп");
        long[][] steps = "box".equals(breathMode)
                ? new long[][]{{4000, 100, 0}, {4000, 100, 1}, {4000, 56, 2}, {4000, 56, 3}}
                : new long[][]{{4000, 100, 0}, {7000, 100, 1}, {8000, 56, 2}};
        runBreathStep(steps, 0);
    }

    private void runBreathStep(long[][] steps, int idx) {
        if (!breathRunning) return;
        long dur = steps[idx][0];
        float scale = steps[idx][1] / 100f;
        int kind = (int) steps[idx][2];
        String label = kind == 0 ? "Вдох" : kind == 2 ? "Выдох" : "Пауза";
        String full = (kind == 1 ? ("478".equals(breathMode) ? "Задержка" : "Пауза") : label) + " (" + (dur / 1000) + " сек)";

        if (breathOrb != null) breathOrb.animatePhase(scale, dur, label);
        if (breathPhaseTv != null) breathPhaseTv.setText(full);
        if (breathOrb != null) host.haptic(breathOrb);

        handler.postDelayed(() -> {
            if (!breathRunning) return;
            int next = (idx + 1) % steps.length;
            if (next == 0) {
                breathCycles++;
                if (breathCountTv != null) breathCountTv.setText("Циклов: " + breathCycles);
            }
            runBreathStep(steps, next);
        }, dur);
    }

    private void stopBreathing() {
        breathRunning = false;
        handler.removeCallbacksAndMessages(null);
        if (breathOrb != null) breathOrb.resetIdle();
        if (breathBtn != null) breathBtn.setText("Начать");
        if (breathPhaseTv != null) breathPhaseTv.setText("Нажмите «Начать»");
    }

    private void startFocusTimer() {
        if (focusTimer != null) focusTimer.cancel();
        timerRunning = true;
        focusTimer = new CountDownTimer(timerLeftMs, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                timerLeftMs = millisUntilFinished;
                syncTimerUi();
            }

            @Override
            public void onFinish() {
                timerRunning = false;
                timerLeftMs = timerTotalMs;
                syncTimerUi();
                ReminderReceiver.showInstantNotification(
                        ctx,
                        "Vanilla · Таймер завершён ⏱",
                        timerTaskName.isEmpty() ? "Спокойное время фокуса закончилось — можно передохнуть!" : "Дело «" + timerTaskName + "» — время вышло!",
                        true
                );
                host.toast("Время фокуса завершено!");
                if (timerRing != null) {
                    host.haptic(timerRing);
                    host.burstAt(timerRing);
                }
                render();
            }
        }.start();
    }

    private void stopFocusTimer() {
        timerRunning = false;
        if (focusTimer != null) {
            focusTimer.cancel();
            focusTimer = null;
        }
    }

    private interface TimeChosenListener {
        void onPicked(int hour, int minute);
    }

    private View makeDailySlotRow(String label, boolean enabled, int hour, int minute,
                                  TimeChosenListener onTime, Runnable onToggle, ThemePalette th) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 12f, 1f));
        row.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6));

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextColor(enabled ? th.text : th.mutedText);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        lbl.setTypeface(null, enabled ? Typeface.BOLD : Typeface.NORMAL);
        row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String timeStr = String.format(Locale.US, "%02d:%02d", hour, minute);
        TextView tBtn = UiKit.makeButton(ctx, timeStr, th.cardSolid, th.text, th.border, 10f);
        tBtn.setMinHeight(UiKit.dp(ctx, 32));
        tBtn.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 10), UiKit.dp(ctx, 4));
        tBtn.setOnClickListener(v -> new TimePickerDialog(ctx, (view, hh, mm) -> onTime.onPicked(hh, mm), hour, minute, true).show());
        row.addView(tBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));

        TextView tog = UiKit.makeButton(ctx, enabled ? "Вкл" : "Выкл",
                enabled ? th.primary : th.cardSolid,
                enabled ? th.onPrimary : th.mutedText,
                enabled ? 0 : th.border, 10f);
        tog.setMinHeight(UiKit.dp(ctx, 32));
        tog.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 4), UiKit.dp(ctx, 10), UiKit.dp(ctx, 4));
        tog.setOnClickListener(v -> {
            host.haptic(v);
            onToggle.run();
        });
        row.addView(tog);
        return row;
    }

    private String getVerName() {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "4.0";
        }
    }

    private void syncTimerUi() {
        if (timerRing == null) return;
        int totalSec = (int) (timerLeftMs / 1000L);
        String lbl = String.format(Locale.US, "%d:%02d", totalSec / 60, totalSec % 60);
        float prog = timerTotalMs > 0 ? (float) timerLeftMs / timerTotalMs : 0f;
        timerRing.setProgressAnimated(prog, lbl, 0.25f);
    }
}
