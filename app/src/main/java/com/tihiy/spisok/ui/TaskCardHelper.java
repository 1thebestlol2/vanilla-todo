package com.tihiy.spisok.ui;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.Section;
import com.tihiy.spisok.model.AppModels.Subsection;
import com.tihiy.spisok.model.AppModels.SubtaskItem;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

public final class TaskCardHelper {
    private TaskCardHelper() {}

    public static String energyLabel(String energy) {
        if ("deep".equals(energy)) return "Сложная";
        if ("normal".equals(energy)) return "Обычная";
        return "Лёгкая · 5 мин";
    }

    public static View buildTaskCard(Context ctx, AppHost host, TaskItem task,
                                     boolean showSectionTag, Set<String> expandedSet,
                                     int animIndex, Runnable onSingleFocus) {
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();
        AppRepository repo = host.repo();

        LinearLayout card = UiKit.makeCard(ctx, th, glass, 14f);
        card.setAlpha(task.done ? 0.62f : 1f);

        LinearLayout topRow = new LinearLayout(ctx);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.TOP);

        // Checkbox circle
        TextView checkBtn = new TextView(ctx);
        int cSize = UiKit.dp(ctx, 24);
        checkBtn.setLayoutParams(UiKit.lpMargin(cSize, cSize, 0, UiKit.dp(ctx, 2), UiKit.dp(ctx, 12), 0));
        checkBtn.setGravity(Gravity.CENTER);
        checkBtn.setText(task.done ? "✓" : "");
        checkBtn.setTextColor(th.onPrimary);
        checkBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        checkBtn.setTypeface(null, Typeface.BOLD);
        checkBtn.setBackground(UiKit.makeSolidRoundBg(
                ctx,
                task.done ? th.primary : 0,
                th.primary,
                8f,
                2f
        ));
        checkBtn.setOnClickListener(v -> {
            host.haptic(v);
            task.done = !task.done;
            task.doneDayKey = task.done ? AppRepository.todayKey() : "";
            if (task.done && task.remindAt > 0L) {
                task.remindAt = 0L;
                host.scheduleTaskReminder(task);
            }
            repo.saveState();
            host.notifyWidgetChanged();
            if (task.done) {
                UiKit.bounce(checkBtn);
                host.burstAt(checkBtn);
                host.toast("Шаг сделан! Отлично!");
            }
            host.renderAll();
        });
        topRow.addView(checkBtn);

        LinearLayout bodyCol = new LinearLayout(ctx);
        bodyCol.setOrientation(LinearLayout.VERTICAL);
        bodyCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleTv = new TextView(ctx);
        titleTv.setText(task.title);
        titleTv.setTextColor(task.done ? th.mutedText : th.text);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        titleTv.setTypeface(null, Typeface.BOLD);
        if (task.done) {
            titleTv.setPaintFlags(titleTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        bodyCol.addView(titleTv);

        // Tags horizontal scroll strip so badges never wrap/squeeze weirdly
        android.widget.HorizontalScrollView hsv = UiKit.makeCleanHScroll(ctx);
        LinearLayout tagsRow = new LinearLayout(ctx);
        tagsRow.setOrientation(LinearLayout.HORIZONTAL);
        tagsRow.setGravity(Gravity.CENTER_VERTICAL);

        tagsRow.addView(makeTag(ctx, energyLabel(task.energy), th.secondary, th.onSecondary, 0));

        if (showSectionTag) {
            Section sec = findSection(repo, task.sectionId);
            if (sec != null) {
                LinearLayout secBadge = new LinearLayout(ctx);
                secBadge.setOrientation(LinearLayout.HORIZONTAL);
                secBadge.setGravity(Gravity.CENTER_VERTICAL);
                secBadge.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 99f, 1f));
                secBadge.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 3), UiKit.dp(ctx, 9), UiKit.dp(ctx, 3));
                View ico = UiKit.makeSectionIconView(ctx, sec.icon, th, 16);
                if (ico instanceof TextView) {
                    ico.setBackground(null);
                    ((TextView) ico).setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                }
                secBadge.addView(ico, UiKit.lpMargin(UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), 0, 0, UiKit.dp(ctx, 4), 0));
                TextView sTxt = new TextView(ctx);
                sTxt.setText(sec.name);
                sTxt.setTextColor(th.mutedText);
                sTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                sTxt.setSingleLine(true);
                secBadge.addView(sTxt);
                tagsRow.addView(secBadge, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 6), 0, 0, 0));
            }
        }

        String subName = findSubsectionName(repo, task.sectionId, task.subsectionId);
        if (!subName.isEmpty()) {
            View subTag = makeTag(ctx, subName, th.bg, th.mutedText, th.border);
            tagsRow.addView(subTag, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 6), 0, 0, 0));
        }

        if (!task.subtasks.isEmpty()) {
            int doneCnt = 0;
            for (SubtaskItem st : task.subtasks) if (st.done) doneCnt++;
            View cntTag = makeTag(ctx, "Шаги: " + doneCnt + "/" + task.subtasks.size(), th.secondary, th.onSecondary, 0);
            tagsRow.addView(cntTag, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 6), 0, 0, 0));
        }

        if (!task.done && task.remindAt > System.currentTimeMillis()) {
            String fmt = new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(new Date(task.remindAt));
            View remTag = makeTag(ctx, "🔔 " + fmt, th.secondary, th.primary, th.accentBorder);
            tagsRow.addView(remTag, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 6), 0, 0, 0));
        }

        hsv.addView(tagsRow);
        bodyCol.addView(hsv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 7), 0, 0));

        topRow.addView(bodyCol);
        card.addView(topRow);

        boolean isExpanded = expandedSet.contains(task.id);
        bodyCol.setOnClickListener(v -> {
            host.haptic(v);
            if (isExpanded) expandedSet.remove(task.id);
            else expandedSet.add(task.id);
            host.renderAll();
        });

        if (isExpanded) {
            LinearLayout expBox = new LinearLayout(ctx);
            expBox.setOrientation(LinearLayout.VERTICAL);
            View div = new View(ctx);
            div.setBackgroundColor(th.border);
            expBox.addView(div, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 1), 0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10)));

            if (task.description != null && !task.description.trim().isEmpty()) {
                TextView descTv = new TextView(ctx);
                descTv.setText(task.description);
                descTv.setTextColor(th.mutedText);
                descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                descTv.setLineSpacing(0f, 1.25f);
                expBox.addView(descTv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));
            }

            // Subtasks list
            for (SubtaskItem st : task.subtasks) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 12f, 1f));
                row.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));

                CheckBox cb = new CheckBox(ctx);
                cb.setChecked(st.done);
                cb.setButtonTintList(android.content.res.ColorStateList.valueOf(th.primary));
                cb.setOnCheckedChangeListener((btn, checked) -> {
                    host.haptic(btn);
                    st.done = checked;
                    repo.saveState();
                    host.renderAll();
                });
                row.addView(cb);

                TextView sLbl = new TextView(ctx);
                sLbl.setText(st.text);
                sLbl.setTextColor(st.done ? th.mutedText : th.text);
                sLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                if (st.done) sLbl.setPaintFlags(sLbl.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                row.addView(sLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView delSub = UiKit.makeButton(ctx, "✕", 0, th.danger, 0, 8f);
                delSub.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
                delSub.setOnClickListener(v -> {
                    task.subtasks.remove(st);
                    repo.saveState();
                    host.renderAll();
                });
                row.addView(delSub);
                expBox.addView(row, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 6)));
            }

            // Quick add subtask row
            LinearLayout addSubRow = new LinearLayout(ctx);
            addSubRow.setOrientation(LinearLayout.HORIZONTAL);
            addSubRow.setGravity(Gravity.CENTER_VERTICAL);
            EditText subInput = UiKit.makeInput(ctx, th, "Маленький шаг...", "", 1);
            addSubRow.addView(subInput, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
            ((LinearLayout.LayoutParams) subInput.getLayoutParams()).weight = 1f;
            TextView addSubBtn = UiKit.makeButton(ctx, "+ Шаг", th.secondary, th.onSecondary, 0, 12f);
            addSubBtn.setOnClickListener(v -> {
                String txt = subInput.getText().toString().trim();
                if (txt.isEmpty()) return;
                task.subtasks.add(new SubtaskItem(AppRepository.uid(), txt, false));
                repo.saveState();
                host.renderAll();
            });
            addSubRow.addView(addSubBtn);
            expBox.addView(addSubRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 2), 0, UiKit.dp(ctx, 10)));

            // Action strip (horizontally scrollable so buttons never compress or wrap awkwardly)
            android.widget.HorizontalScrollView actScroll = UiKit.makeCleanHScroll(ctx);
            LinearLayout actRow = new LinearLayout(ctx);
            actRow.setOrientation(LinearLayout.HORIZONTAL);

            if (!task.done) {
                TextView timerBtn = UiKit.makeButton(ctx, "⏱ 15 мин", th.secondary, th.onSecondary, 0, 12f);
                timerBtn.setOnClickListener(v -> host.startFocusTimer(15, task.title));
                actRow.addView(timerBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));

                TextView remBtn = UiKit.makeButton(ctx, task.remindAt > System.currentTimeMillis() ? "🔔 Изм." : "🔔 Напомнить", th.secondary, th.onSecondary, 0, 12f);
                remBtn.setOnClickListener(v -> ModalManager.showTaskReminderSheet(ctx, host, task));
                actRow.addView(remBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));

                if (onSingleFocus != null) {
                    TextView focBtn = UiKit.makeButton(ctx, "🎯 Фокус 1 задачи", th.secondary, th.onSecondary, 0, 12f);
                    focBtn.setOnClickListener(v -> onSingleFocus.run());
                    actRow.addView(focBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
                }
            }

            TextView togHome = UiKit.makeButton(ctx, task.inFocus ? "Убрать с «Главной»" : "На «Главную»", th.bg, th.text, th.border, 12f);
            togHome.setOnClickListener(v -> {
                task.inFocus = !task.inFocus;
                if (task.inFocus) task.parked = false;
                repo.saveState();
                host.notifyWidgetChanged();
                host.renderAll();
            });
            actRow.addView(togHome, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));

            TextView editBtn = UiKit.makeButton(ctx, "Изменить", th.bg, th.text, th.border, 12f);
            editBtn.setOnClickListener(v -> host.openTaskSheet(task, task.sectionId, task.subsectionId));
            actRow.addView(editBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));

            TextView delBtn = UiKit.makeButton(ctx, "Удалить", th.bg, th.danger, th.border, 12f);
            delBtn.setOnClickListener(v -> {
                task.remindAt = 0L;
                host.scheduleTaskReminder(task);
                repo.state.tasks.remove(task);
                repo.saveState();
                host.notifyWidgetChanged();
                host.toast("Задача удалена");
                host.renderAll();
            });
            actRow.addView(delBtn);

            actScroll.addView(actRow);
            expBox.addView(actScroll);
            card.addView(expBox);
        }

        if (host.isEntranceAnimActive()) UiKit.animateEnter(card, animIndex, host.animMul());
        return card;
    }

    private static View makeTag(Context ctx, String text, int bg, int fg, int stroke) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setSingleLine(true);
        tv.setBackground(UiKit.makeSolidRoundBg(ctx, bg, stroke, 99f, stroke != 0 ? 1f : 0f));
        tv.setPadding(UiKit.dp(ctx, 9), UiKit.dp(ctx, 3.5f), UiKit.dp(ctx, 9), UiKit.dp(ctx, 3.5f));
        return tv;
    }

    private static Section findSection(AppRepository repo, String secId) {
        for (Section s : repo.state.sections) if (s.id.equals(secId)) return s;
        return null;
    }

    private static String findSubsectionName(AppRepository repo, String secId, String subId) {
        Section s = findSection(repo, secId);
        if (s == null) return "";
        for (Subsection sb : s.subsections) if (sb.id.equals(subId)) return sb.name;
        return "";
    }
}
