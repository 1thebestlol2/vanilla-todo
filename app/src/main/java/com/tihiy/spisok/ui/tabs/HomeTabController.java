package com.tihiy.spisok.ui.tabs;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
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
import com.tihiy.spisok.model.AppModels.HabitItem;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.ui.AppHost;
import com.tihiy.spisok.ui.ProgressRingView;
import com.tihiy.spisok.ui.TaskCardHelper;
import com.tihiy.spisok.ui.UiKit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HomeTabController {
    private static final String[] QUOTES = {
            "Не нужно делать всё сразу. Достаточно одного маленького шага.",
            "Чек-лист — это опора для памяти, а не список претензий к себе.",
            "Если тревожно — уменьшите первый шаг до 2 минут.",
            "Прогресс бывает тихим и неспешным. Вы уже двигаетесь вперёд."
    };
    private static final String[] MOODS = {"😌 Спокойно", "🙂 Нормально", "🫧 Усталость", "😟 Тревожно", "✨ Вдохновение"};

    private final Context ctx;
    private final AppHost host;
    private final ScrollView rootScroll;
    private final LinearLayout contentCol;
    private final Set<String> expandedTasks = new HashSet<>();
    private String energyFilter = "all";
    private int quoteIdx = 0;

    public HomeTabController(Context ctx, AppHost host) {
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

    public void render() {
        final int prevScrollY = rootScroll.getScrollY();
        contentCol.removeAllViews();
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();
        AppRepository repo = host.repo();
        String today = AppRepository.todayKey();

        // 1. Habits & Daily Progress Card
        LinearLayout progCard = UiKit.makeCard(ctx, th, glass, 14f);

        LinearLayout headerRow = new LinearLayout(ctx);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        int totHabits = repo.state.habits.size();
        int doneHabits = 0;
        Set<String> activeDays = new HashSet<>();
        for (HabitItem h : repo.state.habits) {
            if (h.completedDates.contains(today)) doneHabits++;
            activeDays.addAll(h.completedDates);
        }

        ProgressRingView ring = new ProgressRingView(ctx);
        ring.setColors(th.border, th.primary, th.text);
        int rSz = UiKit.dp(ctx, 56);
        ring.setLayoutParams(UiKit.lpMargin(rSz, rSz, 0, 0, UiKit.dp(ctx, 12), 0));
        ring.setProgressAnimated(totHabits == 0 ? 0f : (float) doneHabits / totHabits, doneHabits + "/" + totHabits, host.animMul());
        headerRow.addView(ring);

        LinearLayout pMeta = new LinearLayout(ctx);
        pMeta.setOrientation(LinearLayout.VERTICAL);
        pMeta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pTitle = new TextView(ctx);
        pTitle.setText("Прогресс дня");
        pTitle.setTextColor(th.text);
        pTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        pTitle.setTypeface(null, Typeface.BOLD);
        pMeta.addView(pTitle);

        long leftMs = repo.getMsUntilDailyReset();
        long leftH = leftMs / (60L * 60L * 1000L);
        long leftM = (leftMs % (60L * 60L * 1000L)) / (60L * 1000L);
        String resetNote = String.format(java.util.Locale.US, "сброс через %02dч %02dм", leftH, leftM);

        TextView pSub = new TextView(ctx);
        pSub.setText((totHabits == 0 ? "Добавьте привычку" : (doneHabits == totHabits ? "Всё отмечено" : "Сегодня: " + doneHabits + " из " + totHabits)) + " · " + resetNote);
        pSub.setTextColor(th.mutedText);
        pSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        pMeta.addView(pSub);
        headerRow.addView(pMeta);

        TextView addHabBtn = UiKit.makeButton(ctx, "+ Привычка", th.secondary, th.onSecondary, 0, 12f);
        addHabBtn.setOnClickListener(v -> openAddHabitSheet());
        headerRow.addView(addHabBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 8), 0, 0, 0));
        progCard.addView(headerRow);

        // 3 stat boxes (24h daily stats + preserved active rhythm days)
        int doneTodayTasks = 0;
        for (TaskItem t : repo.state.tasks) {
            if (t.done && today.equals(t.doneDayKey)) doneTodayTasks++;
        }

        LinearLayout statsRow = new LinearLayout(ctx);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statsRow.addView(makeStatTile(doneHabits + "/" + totHabits, "Привычек (24ч)", th), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View sp1 = new View(ctx);
        statsRow.addView(sp1, new LinearLayout.LayoutParams(UiKit.dp(ctx, 8), 1));
        statsRow.addView(makeStatTile(String.valueOf(doneTodayTasks), "Задач (24ч)", th), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View sp2 = new View(ctx);
        statsRow.addView(sp2, new LinearLayout.LayoutParams(UiKit.dp(ctx, 8), 1));
        statsRow.addView(makeStatTile(String.valueOf(activeDays.size()), "Дней ритма", th), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        progCard.addView(statsRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 6)));

        // Habits list with streak
        for (HabitItem h : new ArrayList<>(repo.state.habits)) {
            boolean doneToday = h.completedDates.contains(today);
            int streak = AppRepository.calcStreak(h);

            LinearLayout hRow = new LinearLayout(ctx);
            hRow.setOrientation(LinearLayout.HORIZONTAL);
            hRow.setGravity(Gravity.CENTER_VERTICAL);
            hRow.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 14f, 1f));
            hRow.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8));
            hRow.setAlpha(doneToday ? 0.68f : 1f);

            TextView chk = new TextView(ctx);
            int chkSz = UiKit.dp(ctx, 22);
            chk.setLayoutParams(UiKit.lpMargin(chkSz, chkSz, 0, 0, UiKit.dp(ctx, 10), 0));
            chk.setGravity(Gravity.CENTER);
            chk.setText(doneToday ? "✓" : "");
            chk.setTextColor(th.onPrimary);
            chk.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            chk.setTypeface(null, Typeface.BOLD);
            chk.setBackground(UiKit.makeSolidRoundBg(ctx, doneToday ? th.primary : 0, th.primary, 99f, 2f));
            hRow.addView(chk);

            TextView hName = new TextView(ctx);
            hName.setText(h.name);
            hName.setTextColor(doneToday ? th.mutedText : th.text);
            hName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            hName.setTypeface(null, Typeface.BOLD);
            if (doneToday) hName.setPaintFlags(hName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            hRow.addView(hName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (streak > 0) {
                TextView stBadge = new TextView(ctx);
                stBadge.setText("🔥" + streak);
                stBadge.setTextColor(th.onSecondary);
                stBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                stBadge.setSingleLine(true);
                stBadge.setBackground(UiKit.makeSolidRoundBg(ctx, th.secondary, 0, 99f, 0f));
                stBadge.setPadding(UiKit.dp(ctx, 7), UiKit.dp(ctx, 2), UiKit.dp(ctx, 7), UiKit.dp(ctx, 2));
                hRow.addView(stBadge, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4), 0));
            }

            TextView hDel = UiKit.makeButton(ctx, "✕", 0, th.danger, 0, 8f);
            hDel.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
            hDel.setOnClickListener(v -> {
                repo.state.habits.remove(h);
                repo.saveState();
                host.notifyWidgetChanged();
                render();
            });
            hRow.addView(hDel);

            hRow.setOnClickListener(v -> {
                host.haptic(v);
                if (h.completedDates.contains(today)) {
                    h.completedDates.remove(today);
                } else {
                    h.completedDates.add(today);
                    UiKit.bounce(chk);
                    host.burstAt(chk);
                    host.toast("Привычка отмечена!");
                }
                repo.saveState();
                host.notifyWidgetChanged();
                render();
            });
            progCard.addView(hRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 6), 0, 0));
        }

        contentCol.addView(progCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 2. Daily Emotional Weather (Compact Mood Selector)
        LinearLayout moodCard = UiKit.makeCard(ctx, th, glass, 12f);
        Integer curMood = repo.state.moodByDate.get(today);
        TextView mTitle = new TextView(ctx);
        mTitle.setText("Самочувствие сегодня" + (curMood != null && curMood >= 0 && curMood < MOODS.length ? " · " + MOODS[curMood] : ""));
        mTitle.setTextColor(th.text);
        mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        mTitle.setTypeface(null, Typeface.BOLD);
        moodCard.addView(mTitle, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        HorizontalScrollView moodScroll = UiKit.makeCleanHScroll(ctx);
        LinearLayout moodRow = new LinearLayout(ctx);
        moodRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < MOODS.length; i++) {
            final int idx = i;
            boolean active = curMood != null && curMood == idx;
            TextView mChip = UiKit.makeChip(ctx, MOODS[i], th, active);
            mChip.setOnClickListener(v -> {
                host.haptic(v);
                repo.state.moodByDate.put(today, idx);
                repo.saveState();
                host.toast("Состояние сохранено");
                render();
            });
            moodRow.addView(mChip, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
        }
        moodScroll.addView(moodRow);
        moodCard.addView(moodScroll);
        contentCol.addView(moodCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 3. Anti-Anxiety Quote Strip
        LinearLayout qCard = UiKit.makeCard(ctx, th, glass, 12f);
        LinearLayout qRow = new LinearLayout(ctx);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        qRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView qText = new TextView(ctx);
        qText.setText("Спокойно: " + QUOTES[quoteIdx % QUOTES.length]);
        qText.setTextColor(th.mutedText);
        qText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        qRow.addView(qText, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) qText.getLayoutParams()).weight = 1f;

        TextView qBtn = UiKit.makeButton(ctx, "Ещё", th.bg, th.text, th.border, 10f);
        qBtn.setOnClickListener(v -> {
            host.haptic(v);
            quoteIdx = (quoteIdx + 1) % QUOTES.length;
            render();
        });
        qRow.addView(qBtn);
        qCard.addView(qRow);
        contentCol.addView(qCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 4. Energy Filter Chips
        HorizontalScrollView filterScroll = UiKit.makeCleanHScroll(ctx);
        LinearLayout filterRow = new LinearLayout(ctx);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] filters = {{"all", "Любые силы"}, {"light", "Лёгкие (5 мин)"}, {"normal", "Обычные"}, {"deep", "Сложные"}};
        for (String[] f : filters) {
            TextView ch = UiKit.makeChip(ctx, f[1], th, f[0].equals(energyFilter));
            ch.setOnClickListener(v -> {
                host.haptic(v);
                energyFilter = f[0];
                render();
            });
            filterRow.addView(ch, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
        }
        filterScroll.addView(filterRow);
        contentCol.addView(filterScroll, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // 5. Focus Tasks List
        List<TaskItem> items = new ArrayList<>();
        for (TaskItem t : repo.state.tasks) {
            if (t.inFocus && !t.parked) {
                if ("all".equals(energyFilter) || energyFilter.equals(t.energy)) {
                    items.add(t);
                }
            }
        }
        Collections.sort(items, (a, b) -> {
            int c = Boolean.compare(a.done, b.done);
            return c != 0 ? c : Long.compare(b.createdAt, a.createdAt);
        });

        if (items.isEmpty()) {
            LinearLayout emp = UiKit.makeCard(ctx, th, glass, 20f);
            TextView et = new TextView(ctx);
            et.setText("На «Главной» пока свободно.\nНажмите +, чтобы добавить 1–2 спокойных дела.");
            et.setTextColor(th.mutedText);
            et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            et.setGravity(Gravity.CENTER);
            emp.addView(et);
            contentCol.addView(emp);
        } else {
            int idx = 0;
            for (TaskItem t : items) {
                View card = TaskCardHelper.buildTaskCard(ctx, host, t, true, expandedTasks, idx++, () -> showSingleFocusDialog(t));
                contentCol.addView(card, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
            }
        }
        rootScroll.post(() -> rootScroll.setScrollY(prevScrollY));
    }

    private View makeStatTile(String value, String label, ThemePalette th) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 14f, 1f));
        box.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8));

        TextView vTv = new TextView(ctx);
        vTv.setText(value);
        vTv.setTextColor(th.primary);
        vTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        vTv.setTypeface(null, Typeface.BOLD);
        box.addView(vTv);

        TextView lTv = new TextView(ctx);
        lTv.setText(label);
        lTv.setTextColor(th.mutedText);
        lTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        lTv.setSingleLine(true);
        box.addView(lTv);
        return box;
    }

    private void openAddHabitSheet() {
        ThemePalette th = host.theme();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView h = new TextView(ctx);
        h.setText("Новая привычка");
        h.setTextColor(th.text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        h.setTypeface(null, Typeface.BOLD);
        box.addView(h, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        EditText input = UiKit.makeInput(ctx, th, "Например: стакан воды, 10 минут прогулки...", "", 1);
        box.addView(input, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        final Dialog[] dlgRef = new Dialog[1];
        TextView saveBtn = UiKit.makeButton(ctx, "Добавить привычку", th.primary, th.onPrimary, 0, 14f);
        saveBtn.setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) return;
            HabitItem hi = new HabitItem();
            hi.id = "hab-" + AppRepository.uid();
            hi.name = name;
            host.repo().state.habits.add(hi);
            host.repo().saveState();
            host.notifyWidgetChanged();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            render();
        });
        box.addView(saveBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }

    private void showSingleFocusDialog(TaskItem task) {
        ThemePalette th = host.theme();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = UiKit.dp(ctx, 22);
        box.setPadding(p, UiKit.dp(ctx, 14), p, UiKit.dp(ctx, 24));

        TextView tag = new TextView(ctx);
        tag.setText("🎯 ФОКУС НА ОДНОЙ ЗАДАЧЕ");
        tag.setTextColor(th.primary);
        tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tag.setTypeface(null, Typeface.BOLD);
        box.addView(tag);

        TextView title = new TextView(ctx);
        title.setText(task.title);
        title.setTextColor(th.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 8)));

        if (task.description != null && !task.description.trim().isEmpty()) {
            TextView desc = new TextView(ctx);
            desc.setText(task.description);
            desc.setTextColor(th.mutedText);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            desc.setGravity(Gravity.CENTER);
            box.addView(desc, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));
        }

        final Dialog[] dlgRef = new Dialog[1];
        TextView doneBtn = UiKit.makeButton(ctx, "✓ Сделано! Выдохнуть", th.primary, th.onPrimary, 0, 14f);
        doneBtn.setOnClickListener(v -> {
            host.haptic(v);
            task.done = true;
            task.doneDayKey = AppRepository.todayKey();
            host.repo().saveState();
            host.notifyWidgetChanged();
            host.burstAt(v);
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.toast("Шаг выполнен!");
            host.renderAll();
        });
        box.addView(doneBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        TextView timerBtn = UiKit.makeButton(ctx, "⏱ Запустить спокойный таймер (15 мин)", th.secondary, th.onSecondary, 0, 14f);
        timerBtn.setOnClickListener(v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.startFocusTimer(15, task.title);
        });
        box.addView(timerBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        TextView closeBtn = UiKit.makeButton(ctx, "Вернуться к списку", th.bg, th.text, th.border, 14f);
        closeBtn.setOnClickListener(v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        box.addView(closeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }
}
