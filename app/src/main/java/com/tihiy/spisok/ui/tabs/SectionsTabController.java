package com.tihiy.spisok.ui.tabs;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.tihiy.spisok.model.AppModels.Section;
import com.tihiy.spisok.model.AppModels.Subsection;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.ui.AppHost;
import com.tihiy.spisok.ui.TaskCardHelper;
import com.tihiy.spisok.ui.UiKit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SectionsTabController {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView rootScroll;
    private final LinearLayout contentCol;
    private final Set<String> expandedTasks = new HashSet<>();

    public String activeSectionId = null;
    public String activeSubId = "all";
    private String searchQuery = "";
    private Runnable onNavigationChanged;

    public SectionsTabController(Context ctx, AppHost host, Runnable onNavigationChanged) {
        this.ctx = ctx;
        this.host = host;
        this.onNavigationChanged = onNavigationChanged;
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

    public boolean goBackFromDetail() {
        if (activeSectionId != null) {
            activeSectionId = null;
            activeSubId = "all";
            searchQuery = "";
            render();
            if (onNavigationChanged != null) onNavigationChanged.run();
            return true;
        }
        return false;
    }

    public Section getActiveSection() {
        if (activeSectionId == null) return null;
        for (Section s : host.repo().state.sections) {
            if (s.id.equals(activeSectionId)) return s;
        }
        return null;
    }

    public void render() {
        final int prevScrollY = rootScroll.getScrollY();
        contentCol.removeAllViews();
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();
        AppRepository repo = host.repo();

        Section activeSec = getActiveSection();
        if (activeSectionId != null && activeSec == null) {
            activeSectionId = null;
            activeSubId = "all";
        }

        if (activeSec == null) {
            // Overview
            LinearLayout topRow = new LinearLayout(ctx);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView hint = new TextView(ctx);
            hint.setText("Можно создавать, менять и удалять любые разделы");
            hint.setTextColor(th.mutedText);
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            topRow.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView addSecBtn = UiKit.makeButton(ctx, "+ Раздел", th.secondary, th.onSecondary, 0, 12f);
            addSecBtn.setOnClickListener(v -> host.openSectionSheet(null));
            topRow.addView(addSecBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 8), 0, 0, 0));
            contentCol.addView(topRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

            if (repo.state.sections.isEmpty()) {
                LinearLayout emp = UiKit.makeCard(ctx, th, glass, 20f);
                TextView et = new TextView(ctx);
                et.setText("Все разделы удалены.\nНажмите «+ Раздел», чтобы создать новый.");
                et.setTextColor(th.mutedText);
                et.setGravity(Gravity.CENTER);
                emp.addView(et);
                contentCol.addView(emp);
            } else {
                int idx = 0;
                for (Section sec : repo.state.sections) {
                    int activeTasks = 0;
                    for (TaskItem t : repo.state.tasks) {
                        if (sec.id.equals(t.sectionId) && !t.parked && !t.done) activeTasks++;
                    }
                    LinearLayout card = UiKit.makeCard(ctx, th, glass, 14f);
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);

                    View ico = UiKit.makeSectionIconView(ctx, sec.icon, th, 44);
                    row.addView(ico, UiKit.lpMargin(UiKit.dp(ctx, 44), UiKit.dp(ctx, 44), 0, 0, UiKit.dp(ctx, 12), 0));

                    LinearLayout meta = new LinearLayout(ctx);
                    meta.setOrientation(LinearLayout.VERTICAL);
                    meta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    TextView nameTv = new TextView(ctx);
                    nameTv.setText(sec.name);
                    nameTv.setTextColor(th.text);
                    nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                    nameTv.setTypeface(null, Typeface.BOLD);
                    meta.addView(nameTv);

                    TextView subTv = new TextView(ctx);
                    subTv.setText("Подразделов: " + sec.subsections.size() + " · Активных: " + activeTasks);
                    subTv.setTextColor(th.mutedText);
                    subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                    meta.addView(subTv);
                    row.addView(meta);

                    TextView cfgBtn = UiKit.makeButton(ctx, "⚙️", th.bg, th.text, th.border, 12f);
                    cfgBtn.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 6), UiKit.dp(ctx, 10), UiKit.dp(ctx, 6));
                    cfgBtn.setOnClickListener(v -> host.openSectionSheet(sec.id));
                    row.addView(cfgBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 6), 0));

                    TextView arrow = new TextView(ctx);
                    arrow.setText("›");
                    arrow.setTextColor(th.mutedText);
                    arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
                    row.addView(arrow);

                    card.addView(row);
                    card.setOnClickListener(v -> {
                        host.haptic(v);
                        activeSectionId = sec.id;
                        activeSubId = "all";
                        searchQuery = "";
                        render();
                        if (onNavigationChanged != null) onNavigationChanged.run();
                    });
                    if (host.isEntranceAnimActive()) UiKit.animateEnter(card, idx, host.animMul());
                    idx++;
                    contentCol.addView(card, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
                }
            }
            return;
        }

        // Section Detail view
        HorizontalScrollView subScroll = UiKit.makeCleanHScroll(ctx);
        LinearLayout subRow = new LinearLayout(ctx);
        subRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView allChip = UiKit.makeChip(ctx, "Все", th, "all".equals(activeSubId));
        allChip.setOnClickListener(v -> {
            activeSubId = "all";
            render();
        });
        subRow.addView(allChip, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));

        for (Subsection sb : activeSec.subsections) {
            TextView ch = UiKit.makeChip(ctx, sb.name, th, sb.id.equals(activeSubId));
            ch.setOnClickListener(v -> {
                activeSubId = sb.id;
                render();
            });
            subRow.addView(ch, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
        }

        TextView addSubChip = UiKit.makeButton(ctx, "+ Подраздел", th.secondary, th.primary, th.primary, 99f);
        addSubChip.setOnClickListener(v -> openSubsectionSheet(activeSec, null));
        subRow.addView(addSubChip);
        subScroll.addView(subRow);
        contentCol.addView(subScroll, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // Active Subsection Manage Bar
        if (!"all".equals(activeSubId)) {
            Subsection curSub = null;
            for (Subsection sb : activeSec.subsections) if (sb.id.equals(activeSubId)) curSub = sb;
            if (curSub != null) {
                final Subsection targetSub = curSub;
                LinearLayout bar = UiKit.makeCard(ctx, th, glass, 10f);
                LinearLayout bRow = new LinearLayout(ctx);
                bRow.setOrientation(LinearLayout.HORIZONTAL);
                bRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView lbl = new TextView(ctx);
                lbl.setText("Подраздел: " + targetSub.name);
                lbl.setTextColor(th.text);
                lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                lbl.setTypeface(null, Typeface.BOLD);
                bRow.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView renBtn = UiKit.makeButton(ctx, "Переименовать", th.bg, th.text, th.border, 10f);
                renBtn.setOnClickListener(v -> openSubsectionSheet(activeSec, targetSub));
                bRow.addView(renBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 6), 0));

                TextView delSubBtn = UiKit.makeButton(ctx, "Удалить", th.bg, th.danger, th.border, 10f);
                delSubBtn.setOnClickListener(v -> {
                    activeSec.subsections.remove(targetSub);
                    for (TaskItem t : repo.state.tasks) {
                        if (targetSub.id.equals(t.subsectionId)) t.subsectionId = "";
                    }
                    activeSubId = "all";
                    repo.saveState();
                    host.toast("Подраздел удалён");
                    render();
                });
                bRow.addView(delSubBtn);
                bar.addView(bRow);
                contentCol.addView(bar, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
            }
        }

        // Search + Section Settings Row
        LinearLayout searchRow = new LinearLayout(ctx);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);

        EditText searchInput = UiKit.makeInput(ctx, th, "Поиск в разделе...", searchQuery, 1);
        searchInput.setSelection(searchQuery.length());
        searchRow.addView(searchInput, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) searchInput.getLayoutParams()).weight = 1f;

        TextView cfgSecBtn = UiKit.makeButton(ctx, "Настроить", th.cardSolid, th.text, th.border, 14f);
        cfgSecBtn.setOnClickListener(v -> host.openSectionSheet(activeSec.id));
        searchRow.addView(cfgSecBtn);
        contentCol.addView(searchRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        final LinearLayout taskListWrap = new LinearLayout(ctx);
        taskListWrap.setOrientation(LinearLayout.VERTICAL);
        contentCol.addView(taskListWrap);

        Runnable renderTaskSubset = () -> {
            taskListWrap.removeAllViews();
            String q = searchQuery.trim().toLowerCase(Locale.ROOT);
            List<TaskItem> items = new ArrayList<>();
            for (TaskItem t : repo.state.tasks) {
                if (activeSec.id.equals(t.sectionId) && !t.parked) {
                    if (!"all".equals(activeSubId) && !activeSubId.equals(t.subsectionId)) continue;
                    if (!q.isEmpty()) {
                        String hay = ((t.title != null ? t.title : "") + " " + (t.description != null ? t.description : "")).toLowerCase(Locale.ROOT);
                        if (!hay.contains(q)) continue;
                    }
                    items.add(t);
                }
            }
            Collections.sort(items, (a, b) -> {
                int c = Boolean.compare(a.done, b.done);
                return c != 0 ? c : Long.compare(b.createdAt, a.createdAt);
            });
            if (items.isEmpty()) {
                LinearLayout emp = UiKit.makeCard(ctx, th, glass, 18f);
                TextView et = new TextView(ctx);
                et.setText("В этом подразделе пока нет задач.\nНажмите +, чтобы добавить.");
                et.setTextColor(th.mutedText);
                et.setGravity(Gravity.CENTER);
                emp.addView(et);
                taskListWrap.addView(emp);
            } else {
                int idx = 0;
                for (TaskItem t : items) {
                    View card = TaskCardHelper.buildTaskCard(ctx, host, t, false, expandedTasks, idx++, null);
                    taskListWrap.addView(card, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
                }
            }
        };

        renderTaskSubset.run();
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s.toString();
                renderTaskSubset.run();
            }
        });
        rootScroll.post(() -> rootScroll.setScrollY(prevScrollY));
    }

    private void openSubsectionSheet(Section sec, Subsection existing) {
        ThemePalette th = host.theme();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView title = new TextView(ctx);
        title.setText(existing != null ? "Переименовать подраздел" : "Новый подраздел");
        title.setTextColor(th.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        title.setTypeface(null, Typeface.BOLD);
        box.addView(title, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        EditText input = UiKit.makeInput(ctx, th, "Например: Информатика, Стройки...", existing != null ? existing.name : "", 1);
        box.addView(input, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        final Dialog[] dlgRef = new Dialog[1];
        TextView save = UiKit.makeButton(ctx, "Готово", th.primary, th.onPrimary, 0, 14f);
        save.setOnClickListener(v -> {
            String n = input.getText().toString().trim();
            if (n.isEmpty()) return;
            if (existing != null) {
                existing.name = n;
            } else {
                Subsection sb = new Subsection("sub-" + AppRepository.uid(), n);
                sec.subsections.add(sb);
                activeSubId = sb.id;
            }
            host.repo().saveState();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            render();
        });
        box.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }
}
