package com.tihiy.spisok.ui.tabs;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.NoteItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.model.AppModels.WorryItem;
import com.tihiy.spisok.ui.AppHost;
import com.tihiy.spisok.ui.UiKit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MineTabController {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView rootScroll;
    private final LinearLayout contentCol;
    private String mode = "notes"; // "notes", "thoughts", "all"

    public MineTabController(Context ctx, AppHost host) {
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

        // 3-way Segment Control
        LinearLayout segWrap = new LinearLayout(ctx);
        segWrap.setOrientation(LinearLayout.HORIZONTAL);
        segWrap.setBackground(UiKit.makeGlassBg(ctx, th, glass, 18f, false));
        int sp = UiKit.dp(ctx, 4);
        segWrap.setPadding(sp, sp, sp, sp);

        String[][] tabs = {{"notes", "Заметки"}, {"thoughts", "Мысли"}, {"all", "Всё"}};
        for (String[] t : tabs) {
            boolean act = t[0].equals(mode);
            TextView b = UiKit.makeButton(ctx, t[1], act ? th.primary : 0, act ? th.onPrimary : th.mutedText, 0, 14f);
            b.setOnClickListener(v -> {
                host.haptic(v);
                mode = t[0];
                render();
            });
            segWrap.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        contentCol.addView(segWrap, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // Note creator
        if (!"thoughts".equals(mode)) {
            LinearLayout nCard = UiKit.makeCard(ctx, th, glass, 14f);
            LinearLayout nh = new LinearLayout(ctx);
            nh.setOrientation(LinearLayout.HORIZONTAL);
            nh.setGravity(Gravity.CENTER_VERTICAL);
            TextView nLbl = new TextView(ctx);
            nLbl.setText("Новая заметка");
            nLbl.setTextColor(th.text);
            nLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            nLbl.setTypeface(null, Typeface.BOLD);
            nh.addView(nLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView detailBtn = UiKit.makeButton(ctx, "Подробно", th.secondary, th.onSecondary, 0, 10f);
            detailBtn.setOnClickListener(v -> openNoteSheet(null));
            nh.addView(detailBtn);
            nCard.addView(nh, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

            LinearLayout nRow = new LinearLayout(ctx);
            nRow.setOrientation(LinearLayout.HORIZONTAL);
            nRow.setGravity(Gravity.CENTER_VERTICAL);
            EditText qnInput = UiKit.makeInput(ctx, th, "Заметка, координаты, идея...", "", 1);
            nRow.addView(qnInput, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
            ((LinearLayout.LayoutParams) qnInput.getLayoutParams()).weight = 1f;

            TextView addBtn = UiKit.makeButton(ctx, "Добавить", th.primary, th.onPrimary, 0, 12f);
            addBtn.setOnClickListener(v -> {
                String txt = qnInput.getText().toString().trim();
                if (txt.isEmpty()) return;
                NoteItem ni = new NoteItem();
                ni.id = "note-" + AppRepository.uid();
                ni.title = txt;
                ni.createdAt = System.currentTimeMillis();
                repo.state.notes.add(0, ni);
                repo.saveState();
                host.toast("Заметка сохранена");
                render();
            });
            nRow.addView(addBtn);
            nCard.addView(nRow);
            contentCol.addView(nCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
        }

        // Worry creator
        if (!"notes".equals(mode)) {
            LinearLayout wCard = UiKit.makeCard(ctx, th, glass, 14f);
            TextView wLbl = new TextView(ctx);
            wLbl.setText("Выгрузить тревожную мысль");
            wLbl.setTextColor(th.text);
            wLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            wLbl.setTypeface(null, Typeface.BOLD);
            wCard.addView(wLbl, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

            LinearLayout wRow = new LinearLayout(ctx);
            wRow.setOrientation(LinearLayout.HORIZONTAL);
            wRow.setGravity(Gravity.CENTER_VERTICAL);
            EditText qwInput = UiKit.makeInput(ctx, th, "Что сейчас крутится в голове?", "", 1);
            wRow.addView(qwInput, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
            ((LinearLayout.LayoutParams) qwInput.getLayoutParams()).weight = 1f;

            TextView parkBtn = UiKit.makeButton(ctx, "Выдохнуть", th.secondary, th.onSecondary, 0, 12f);
            parkBtn.setOnClickListener(v -> {
                String txt = qwInput.getText().toString().trim();
                if (txt.isEmpty()) return;
                WorryItem wi = new WorryItem();
                wi.id = AppRepository.uid();
                wi.text = txt;
                wi.createdAt = System.currentTimeMillis();
                repo.state.worries.add(0, wi);
                repo.saveState();
                host.toast("Мысль выгружена — голове легче");
                render();
            });
            wRow.addView(parkBtn);
            wCard.addView(wRow);
            contentCol.addView(wCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
        }

        boolean anyRendered = false;
        int idx = 0;

        if (!"thoughts".equals(mode)) {
            List<NoteItem> sortedNotes = new ArrayList<>(repo.state.notes);
            Collections.sort(sortedNotes, (a, b) -> {
                int p = Boolean.compare(b.pinned, a.pinned);
                return p != 0 ? p : Long.compare(b.createdAt, a.createdAt);
            });
            for (NoteItem n : sortedNotes) {
                anyRendered = true;
                LinearLayout card = UiKit.makeCard(ctx, th, glass, 14f);
                if (n.pinned) {
                    card.setBackground(UiKit.makeGlassBg(ctx, th, glass, 20f, true));
                }

                LinearLayout top = new LinearLayout(ctx);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                TextView tTv = new TextView(ctx);
                tTv.setText((n.pinned ? "📌 " : "") + n.title);
                tTv.setTextColor(th.text);
                tTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tTv.setTypeface(null, Typeface.BOLD);
                top.addView(tTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView pinBtn = UiKit.makeButton(ctx, "📌", 0, n.pinned ? th.primary : th.mutedText, 0, 8f);
                pinBtn.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
                pinBtn.setOnClickListener(v -> {
                    n.pinned = !n.pinned;
                    repo.saveState();
                    render();
                });
                top.addView(pinBtn);

                TextView copyBtn = UiKit.makeButton(ctx, "Коп.", th.bg, th.text, th.border, 8f);
                copyBtn.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
                copyBtn.setOnClickListener(v -> {
                    ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Заметка", n.title + (n.body.isEmpty() ? "" : "\n" + n.body)));
                        host.toast("Скопировано");
                    }
                });
                top.addView(copyBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4), 0));

                TextView editBtn = UiKit.makeButton(ctx, "Изм.", th.bg, th.text, th.border, 8f);
                editBtn.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
                editBtn.setOnClickListener(v -> openNoteSheet(n));
                top.addView(editBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 4), 0));

                TextView delBtn = UiKit.makeButton(ctx, "✕", 0, th.danger, 0, 8f);
                delBtn.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 4));
                delBtn.setOnClickListener(v -> {
                    repo.state.notes.remove(n);
                    repo.saveState();
                    render();
                });
                top.addView(delBtn);
                card.addView(top);

                if (n.body != null && !n.body.trim().isEmpty()) {
                    TextView bTv = new TextView(ctx);
                    bTv.setText(n.body);
                    bTv.setTextColor(th.mutedText);
                    bTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    bTv.setLineSpacing(0f, 1.25f);
                    card.addView(bTv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 6), 0, 0));
                }

                if (host.isEntranceAnimActive()) UiKit.animateEnter(card, idx, host.animMul());
                idx++;
                contentCol.addView(card, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
            }
        }

        if (!"notes".equals(mode)) {
            for (WorryItem w : new ArrayList<>(repo.state.worries)) {
                anyRendered = true;
                LinearLayout card = UiKit.makeCard(ctx, th, glass, 14f);
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                TextView txt = new TextView(ctx);
                txt.setText("💭 " + w.text);
                txt.setTextColor(th.text);
                txt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView relBtn = UiKit.makeButton(ctx, "Отпустить", th.bg, th.danger, th.border, 10f);
                relBtn.setOnClickListener(v -> {
                    host.haptic(v);
                    card.animate()
                            .translationY(-UiKit.dp(ctx, 24))
                            .alpha(0f)
                            .scaleX(0.94f)
                            .scaleY(0.94f)
                            .setDuration((long) (320 * host.animMul()))
                            .withEndAction(() -> {
                                repo.state.worries.remove(w);
                                repo.saveState();
                                host.toast("Мысль отпущена");
                                render();
                            })
                            .start();
                });
                row.addView(relBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 8), 0, 0, 0));
                card.addView(row);
                if (host.isEntranceAnimActive()) UiKit.animateEnter(card, idx, host.animMul());
                idx++;
                contentCol.addView(card, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
            }
        }

        if (!anyRendered) {
            LinearLayout emp = UiKit.makeCard(ctx, th, glass, 22f);
            TextView et = new TextView(ctx);
            et.setText("В разделе «Моё» пока пусто.\nДобавьте заметку или выгрузите мысль.");
            et.setTextColor(th.mutedText);
            et.setGravity(Gravity.CENTER);
            emp.addView(et);
            contentCol.addView(emp);
        }
        rootScroll.post(() -> rootScroll.setScrollY(prevScrollY));
    }

    public void openNoteSheet(NoteItem existing) {
        ThemePalette th = host.theme();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView head = new TextView(ctx);
        head.setText(existing != null ? "Изменить заметку" : "Новая заметка");
        head.setTextColor(th.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        head.setTypeface(null, Typeface.BOLD);
        box.addView(head, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        EditText tIn = UiKit.makeInput(ctx, th, "Заголовок...", existing != null ? existing.title : "", 1);
        box.addView(tIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        EditText bIn = UiKit.makeInput(ctx, th, "Текст заметки...", existing != null ? existing.body : "", 5);
        box.addView(bIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        CheckBox pinCb = new CheckBox(ctx);
        pinCb.setText("Закрепить сверху 📌");
        pinCb.setTextColor(th.text);
        pinCb.setButtonTintList(android.content.res.ColorStateList.valueOf(th.primary));
        pinCb.setChecked(existing != null && existing.pinned);
        box.addView(pinCb, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        final Dialog[] dlgRef = new Dialog[1];
        TextView save = UiKit.makeButton(ctx, "Сохранить заметку", th.primary, th.onPrimary, 0, 14f);
        save.setOnClickListener(v -> {
            String title = tIn.getText().toString().trim();
            String body = bIn.getText().toString().trim();
            if (title.isEmpty() && body.isEmpty()) return;
            if (existing != null) {
                existing.title = title.isEmpty() ? "Заметка" : title;
                existing.body = body;
                existing.pinned = pinCb.isChecked();
            } else {
                NoteItem ni = new NoteItem();
                ni.id = "note-" + AppRepository.uid();
                ni.title = title.isEmpty() ? "Заметка" : title;
                ni.body = body;
                ni.pinned = pinCb.isChecked();
                ni.createdAt = System.currentTimeMillis();
                host.repo().state.notes.add(0, ni);
            }
            host.repo().saveState();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.toast("Заметка сохранена");
            render();
        });
        box.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }
}
