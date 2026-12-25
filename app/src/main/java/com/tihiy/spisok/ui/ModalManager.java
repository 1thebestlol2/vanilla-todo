package com.tihiy.spisok.ui;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.tihiy.spisok.MainActivity;
import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels;
import com.tihiy.spisok.model.AppModels.CustomTheme;
import com.tihiy.spisok.model.AppModels.PhotoItem;
import com.tihiy.spisok.model.AppModels.Section;
import com.tihiy.spisok.model.AppModels.Subsection;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.model.AppModels.UserPrefs;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class ModalManager {
    private static final String[] SECTION_ICONS = {"vl-logo", "📁", "📚", "🌿", "🎮", "✨", "🦊", "☕", "🎯", "🧠", "📌"};
    private static final String[] COLOR_SWATCHES = {"#3B785F", "#2C73A8", "#8A66EC", "#D95D8D", "#E59D4B", "#20E0B0", "#E57373", "#559CF7"};

    private ModalManager() {}

    public static void showThemeSheet(Context ctx, AppHost host) {
        AppRepository repo = host.repo();
        UserPrefs prefs = repo.prefs;
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        final Dialog[] dlgRef = new Dialog[1];

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("Темы, стекло и анимации");
        title.setTextColor(th.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        title.setTypeface(null, Typeface.BOLD);
        hdr.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView newCustomBtn = UiKit.makeButton(ctx, "+ Своя тема", th.secondary, th.onSecondary, 0, 12f);
        newCustomBtn.setOnClickListener(v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showCustomThemeSheet(ctx, host);
        });
        hdr.addView(newCustomBtn);
        box.addView(hdr, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        // Theme list grid (2 columns, deletable built-in & custom themes!)
        List<ThemePalette> visible = new ArrayList<>();
        for (ThemePalette bt : AppModels.getBuiltinThemes()) {
            if (!prefs.hiddenThemes.contains(bt.id)) visible.add(bt);
        }
        for (CustomTheme ct : prefs.customThemes) {
            visible.add(AppModels.buildCustomPalette(ct));
        }

        if (visible.isEmpty()) {
            TextView emp = new TextView(ctx);
            emp.setText("Все темы скрыты — восстановите стандартные или создайте свою.");
            emp.setTextColor(th.mutedText);
            emp.setGravity(Gravity.CENTER);
            box.addView(emp, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
        } else {
            for (int i = 0; i < visible.size(); i += 2) {
                LinearLayout pair = new LinearLayout(ctx);
                pair.setOrientation(LinearLayout.HORIZONTAL);
                pair.addView(makeThemeTile(ctx, host, visible.get(i), dlgRef), UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 4), 0));
                ((LinearLayout.LayoutParams) pair.getChildAt(0).getLayoutParams()).weight = 1f;
                if (i + 1 < visible.size()) {
                    pair.addView(makeThemeTile(ctx, host, visible.get(i + 1), dlgRef), UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 4), 0, 0, 0));
                    ((LinearLayout.LayoutParams) pair.getChildAt(1).getLayoutParams()).weight = 1f;
                } else {
                    View spacer = new View(ctx);
                    pair.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
                }
                box.addView(pair, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));
            }
        }

        if (!prefs.hiddenThemes.isEmpty()) {
            TextView restBtn = UiKit.makeButton(ctx, "Восстановить удалённые стандартные темы", th.bg, th.text, th.border, 12f);
            restBtn.setOnClickListener(v -> {
                prefs.hiddenThemes.clear();
                repo.savePrefs();
                host.toast("Стандартные темы возвращены");
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                showThemeSheet(ctx, host);
            });
            box.addView(restBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));
        }

        // Liquid glass switch
        LinearLayout glassRow = new LinearLayout(ctx);
        glassRow.setOrientation(LinearLayout.HORIZONTAL);
        glassRow.setGravity(Gravity.CENTER_VERTICAL);
        glassRow.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 14f, 1f));
        glassRow.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 8));
        TextView gLbl = new TextView(ctx);
        gLbl.setText("Эффект «Жидкое стекло»");
        gLbl.setTextColor(th.text);
        gLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        glassRow.addView(gLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch gSw = new Switch(ctx);
        gSw.setChecked(prefs.liquidGlass);
        gSw.setOnCheckedChangeListener((btn, checked) -> {
            prefs.liquidGlass = checked;
            repo.savePrefs();
            host.renderAll();
        });
        glassRow.addView(gSw);
        box.addView(glassRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        // Animation speed chooser
        TextView spdLbl = new TextView(ctx);
        spdLbl.setText("Скорость анимаций и волн");
        spdLbl.setTextColor(th.mutedText);
        spdLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        box.addView(spdLbl, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 6)));

        LinearLayout spdRow = new LinearLayout(ctx);
        spdRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] spds = {"Спокойно", "Плавно", "Быстро"};
        for (int i = 0; i < spds.length; i++) {
            final int sVal = i;
            TextView sb = UiKit.makeChip(ctx, spds[i], th, prefs.animSpeed == sVal);
            sb.setOnClickListener(v -> {
                prefs.animSpeed = sVal;
                repo.savePrefs();
                host.renderAll();
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                showThemeSheet(ctx, host);
            });
            spdRow.addView(sb, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, i < 2 ? UiKit.dp(ctx, 6) : 0, 0));
            ((LinearLayout.LayoutParams) sb.getLayoutParams()).weight = 1f;
        }
        box.addView(spdRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // Haptics switch
        LinearLayout hapRow = new LinearLayout(ctx);
        hapRow.setOrientation(LinearLayout.HORIZONTAL);
        hapRow.setGravity(Gravity.CENTER_VERTICAL);
        hapRow.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 14f, 1f));
        hapRow.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 8), UiKit.dp(ctx, 12), UiKit.dp(ctx, 8));
        TextView hLbl = new TextView(ctx);
        hLbl.setText("Тактильный отклик (вибрация)");
        hLbl.setTextColor(th.text);
        hLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hapRow.addView(hLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch hSw = new Switch(ctx);
        hSw.setChecked(prefs.hapticsEnabled);
        hSw.setOnCheckedChangeListener((btn, checked) -> {
            prefs.hapticsEnabled = checked;
            repo.savePrefs();
        });
        hapRow.addView(hSw);
        box.addView(hapRow);

        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, glass, host.animMul(), box);
    }

    private static View makeThemeTile(Context ctx, AppHost host, ThemePalette tp, Dialog[] dlgRef) {
        AppRepository repo = host.repo();
        UserPrefs prefs = repo.prefs;
        ThemePalette cur = host.theme();
        boolean selected = tp.id.equals(prefs.themeId);

        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setBackground(UiKit.makeSolidRoundBg(
                ctx,
                selected ? cur.secondary : cur.bg,
                selected ? cur.primary : cur.border,
                14f,
                selected ? 1.6f : 1f
        ));
        tile.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8));

        View dot = new View(ctx);
        dot.setBackground(UiKit.makeSolidRoundBg(ctx, tp.primary, 0, 99f, 0f));
        tile.addView(dot, UiKit.lpMargin(UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), 0, 0, UiKit.dp(ctx, 8), 0));

        TextView nm = new TextView(ctx);
        nm.setText(tp.name);
        nm.setTextColor(cur.text);
        nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        nm.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        nm.setSingleLine(true);
        tile.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView del = UiKit.makeButton(ctx, "✕", 0, cur.danger, 0, 8f);
        del.setMinHeight(0);
        del.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 2), UiKit.dp(ctx, 6), UiKit.dp(ctx, 2));
        del.setOnClickListener(v -> {
            if (tp.id.startsWith("custom-")) {
                for (int i = 0; i < prefs.customThemes.size(); i++) {
                    if (prefs.customThemes.get(i).id.equals(tp.id)) {
                        prefs.customThemes.remove(i);
                        break;
                    }
                }
            } else {
                if (!prefs.hiddenThemes.contains(tp.id)) prefs.hiddenThemes.add(tp.id);
            }
            if (tp.id.equals(prefs.themeId)) {
                prefs.themeId = "";
                prefs.themeId = AppModels.resolveTheme(prefs).id;
            }
            repo.savePrefs();
            host.renderAll();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showThemeSheet(ctx, host);
        });
        tile.addView(del);

        tile.setOnClickListener(v -> {
            host.haptic(v);
            prefs.themeId = tp.id;
            repo.savePrefs();
            host.renderAll();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showThemeSheet(ctx, host);
        });
        return tile;
    }

    private static void showCustomThemeSheet(Context ctx, AppHost host) {
        ThemePalette th = host.theme();
        AppRepository repo = host.repo();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView title = new TextView(ctx);
        title.setText("Создать свою тему");
        title.setTextColor(th.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        title.setTypeface(null, Typeface.BOLD);
        box.addView(title, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        EditText nameIn = UiKit.makeInput(ctx, th, "Название темы...", "", 1);
        box.addView(nameIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        final boolean[] isDark = {true};
        final String[] selAccent = {COLOR_SWATCHES[5]};
        final String[] selOrb = {COLOR_SWATCHES[2]};

        LinearLayout modeRow = new LinearLayout(ctx);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView dBtn = UiKit.makeChip(ctx, "Тёмная основа", th, true);
        TextView lBtn = UiKit.makeChip(ctx, "Светлая основа", th, false);
        dBtn.setOnClickListener(v -> {
            isDark[0] = true;
            dBtn.setBackground(UiKit.makeSolidRoundBg(ctx, th.primary, th.primary, 99f, 1f));
            dBtn.setTextColor(th.onPrimary);
            lBtn.setBackground(UiKit.makeSolidRoundBg(ctx, th.cardSolid, th.border, 99f, 1f));
            lBtn.setTextColor(th.mutedText);
        });
        lBtn.setOnClickListener(v -> {
            isDark[0] = false;
            lBtn.setBackground(UiKit.makeSolidRoundBg(ctx, th.primary, th.primary, 99f, 1f));
            lBtn.setTextColor(th.onPrimary);
            dBtn.setBackground(UiKit.makeSolidRoundBg(ctx, th.cardSolid, th.border, 99f, 1f));
            dBtn.setTextColor(th.mutedText);
        });
        modeRow.addView(dBtn, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) dBtn.getLayoutParams()).weight = 1f;
        modeRow.addView(lBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(modeRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        TextView accLbl = new TextView(ctx);
        accLbl.setText("Цвет акцента");
        accLbl.setTextColor(th.mutedText);
        accLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        box.addView(accLbl, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 6)));
        box.addView(buildColorPickerStrip(ctx, th, selAccent), UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        TextView orbLbl = new TextView(ctx);
        orbLbl.setText("Цвет перелива фона");
        orbLbl.setTextColor(th.mutedText);
        orbLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        box.addView(orbLbl, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 6)));
        box.addView(buildColorPickerStrip(ctx, th, selOrb), UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 16)));

        final Dialog[] dlgRef = new Dialog[1];
        TextView save = UiKit.makeButton(ctx, "Создать и применить", th.primary, th.onPrimary, 0, 14f);
        save.setOnClickListener(v -> {
            String n = nameIn.getText().toString().trim();
            CustomTheme ct = new CustomTheme();
            ct.id = "custom-" + AppRepository.uid();
            ct.name = n.isEmpty() ? "Своя тема" : n;
            ct.dark = isDark[0];
            ct.accentHex = selAccent[0];
            ct.orbHex = selOrb[0];
            repo.prefs.customThemes.add(ct);
            repo.prefs.themeId = ct.id;
            repo.savePrefs();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.toast("Своя тема создана!");
            host.renderAll();
        });
        box.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }

    private static View buildColorPickerStrip(Context ctx, ThemePalette th, String[] targetHex) {
        HorizontalScrollView hsv = UiKit.makeCleanHScroll(ctx);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        List<View> dots = new ArrayList<>();
        Runnable refresh = () -> {
            for (int i = 0; i < dots.size(); i++) {
                boolean sel = COLOR_SWATCHES[i].equalsIgnoreCase(targetHex[0]);
                dots.get(i).setBackground(UiKit.makeSolidRoundBg(
                        ctx,
                        Color.parseColor(COLOR_SWATCHES[i]),
                        sel ? th.text : th.border,
                        99f,
                        sel ? 2.5f : 1f
                ));
            }
        };
        for (String hex : COLOR_SWATCHES) {
            View d = new View(ctx);
            int sz = UiKit.dp(ctx, 34);
            d.setOnClickListener(v -> {
                targetHex[0] = hex;
                refresh.run();
            });
            dots.add(d);
            row.addView(d, UiKit.lpMargin(sz, sz, 0, 0, UiKit.dp(ctx, 8), 0));
        }
        refresh.run();
        hsv.addView(row);
        return hsv;
    }

    public static void showWelcomeSheet(Context ctx, AppHost host) {
        ThemePalette th = host.theme();
        UserPrefs prefs = host.repo().prefs;
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView head = new TextView(ctx);
        head.setText("Приветствие при входе");
        head.setTextColor(th.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        head.setTypeface(null, Typeface.BOLD);
        box.addView(head, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        CheckBox enCb = new CheckBox(ctx);
        enCb.setText("Показывать экран приветствия при запуске");
        enCb.setTextColor(th.text);
        enCb.setButtonTintList(android.content.res.ColorStateList.valueOf(th.primary));
        enCb.setChecked(prefs.welcomeEnabled);
        box.addView(enCb, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        EditText nameIn = UiKit.makeInput(ctx, th, "Как к вам обращаться...", prefs.welcomeName, 1);
        box.addView(nameIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        EditText txtIn = UiKit.makeInput(ctx, th, "Спокойная фраза при входе...", prefs.welcomeText, 3);
        box.addView(txtIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        CheckBox phCb = new CheckBox(ctx);
        phCb.setText("Случайное фото и свайп-галерея на приветствии");
        phCb.setTextColor(th.text);
        phCb.setButtonTintList(android.content.res.ColorStateList.valueOf(th.primary));
        phCb.setChecked(prefs.welcomeShowPhoto);
        box.addView(phCb, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        final Dialog[] dlgRef = new Dialog[1];
        TextView save = UiKit.makeButton(ctx, "Сохранить", th.primary, th.onPrimary, 0, 14f);
        save.setOnClickListener(v -> {
            prefs.welcomeEnabled = enCb.isChecked();
            prefs.welcomeName = nameIn.getText().toString().trim();
            String wt = txtIn.getText().toString().trim();
            if (!wt.isEmpty()) prefs.welcomeText = wt;
            prefs.welcomeShowPhoto = phCb.isChecked();
            host.repo().savePrefs();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.toast("Приветствие настроено");
        });
        box.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }

    public static void showTaskSheet(Context ctx, AppHost host, TaskItem existing, String presetSecId, String presetSubId) {
        ThemePalette th = host.theme();
        AppRepository repo = host.repo();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView head = new TextView(ctx);
        head.setText(existing != null ? "Изменить задачу" : "Новая задача");
        head.setTextColor(th.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        head.setTypeface(null, Typeface.BOLD);
        box.addView(head, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        EditText tIn = UiKit.makeInput(ctx, th, "Что нужно сделать?", existing != null ? existing.title : "", 1);
        box.addView(tIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        EditText dIn = UiKit.makeInput(ctx, th, "Подробности или заметка...", existing != null ? existing.description : "", 3);
        box.addView(dIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        // Section & Subsection Spinners
        List<String> secLabels = new ArrayList<>();
        List<String> secIds = new ArrayList<>();
        secLabels.add("Без раздела");
        secIds.add("");
        for (Section s : repo.state.sections) {
            secLabels.add(("vl-logo".equals(s.icon) ? "🦊 " : s.icon + " ") + s.name);
            secIds.add(s.id);
        }

        Spinner secSpin = new Spinner(ctx);
        secSpin.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 12f, 1f));
        secSpin.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, secLabels));
        box.addView(secSpin, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        Spinner subSpin = new Spinner(ctx);
        subSpin.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 12f, 1f));
        box.addView(subSpin, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        final List<String> subIds = new ArrayList<>();
        Runnable populateSubs = () -> {
            subIds.clear();
            List<String> subLabels = new ArrayList<>();
            subLabels.add("Без подраздела");
            subIds.add("");
            String sid = secIds.get(secSpin.getSelectedItemPosition());
            for (Section s : repo.state.sections) {
                if (s.id.equals(sid)) {
                    for (Subsection sb : s.subsections) {
                        subLabels.add(sb.name);
                        subIds.add(sb.id);
                    }
                    break;
                }
            }
            subSpin.setAdapter(makeThemedSpinnerAdapter(ctx, th, subLabels));
        };

        secSpin.setAdapter(makeThemedSpinnerAdapter(ctx, th, secLabels));
        String targetSec = existing != null ? existing.sectionId : (presetSecId != null ? presetSecId : "");
        int sIdx = secIds.indexOf(targetSec);
        secSpin.setSelection(Math.max(0, sIdx));
        populateSubs.run();
        String targetSub = existing != null ? existing.subsectionId : (presetSubId != null ? presetSubId : "");
        int sbIdx = subIds.indexOf(targetSub);
        if (sbIdx >= 0) subSpin.setSelection(sbIdx);

        secSpin.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            boolean init = true;
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                if (init) { init = false; return; }
                populateSubs.run();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        final String[] energy = {existing != null ? existing.energy : "light"};
        HorizontalScrollView eHsv = UiKit.makeCleanHScroll(ctx);
        LinearLayout eRow = new LinearLayout(ctx);
        eRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] eOpts = {{"light", "Лёгкая (5 мин)"}, {"normal", "Обычная"}, {"deep", "Сложная"}};
        List<TextView> eChips = new ArrayList<>();
        Runnable syncE = () -> {
            for (int i = 0; i < eOpts.length; i++) {
                boolean act = eOpts[i][0].equals(energy[0]);
                eChips.get(i).setBackground(UiKit.makeSolidRoundBg(ctx, act ? th.primary : th.cardSolid, act ? th.primary : th.border, 99f, 1f));
                eChips.get(i).setTextColor(act ? th.onPrimary : th.mutedText);
            }
        };
        for (String[] eo : eOpts) {
            TextView ch = UiKit.makeChip(ctx, eo[1], th, eo[0].equals(energy[0]));
            ch.setOnClickListener(v -> {
                energy[0] = eo[0];
                syncE.run();
            });
            eChips.add(ch);
            eRow.addView(ch, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
        }
        eHsv.addView(eRow);
        box.addView(eHsv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        final long[] taskRemindAt = {existing != null ? existing.remindAt : 0L};
        CheckBox focusCb = new CheckBox(ctx);
        focusCb.setText("Показывать на «Главной» (в фокусе)");
        focusCb.setTextColor(th.text);
        focusCb.setButtonTintList(android.content.res.ColorStateList.valueOf(th.primary));
        focusCb.setChecked(existing != null ? existing.inFocus : (presetSecId == null || presetSecId.isEmpty()));
        box.addView(focusCb, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        TextView remPickBtn = UiKit.makeButton(ctx,
                taskRemindAt[0] > System.currentTimeMillis()
                        ? "🔔 " + new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(new Date(taskRemindAt[0]))
                        : "🔔 Добавить уведомление к задаче",
                th.bg, th.text, th.border, 12f);
        remPickBtn.setOnClickListener(v -> pickDateTime(ctx, taskRemindAt[0], ts -> {
            taskRemindAt[0] = ts;
            remPickBtn.setText(ts > 0L
                    ? "🔔 " + new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(new Date(ts))
                    : "🔔 Добавить уведомление к задаче");
        }));
        box.addView(remPickBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        final Dialog[] dlgRef = new Dialog[1];
        TextView save = UiKit.makeButton(ctx, "Сохранить", th.primary, th.onPrimary, 0, 14f);
        save.setOnClickListener(v -> {
            String title = tIn.getText().toString().trim();
            if (title.isEmpty()) {
                host.toast("Введите название задачи");
                return;
            }
            String desc = dIn.getText().toString().trim();
            String secId = secIds.get(secSpin.getSelectedItemPosition());
            String subId = subIds.get(subSpin.getSelectedItemPosition());
            TaskItem targetTask;
            if (existing != null) {
                existing.title = title;
                existing.description = desc;
                existing.sectionId = secId;
                existing.subsectionId = subId;
                existing.energy = energy[0];
                existing.inFocus = focusCb.isChecked();
                existing.remindAt = taskRemindAt[0];
                targetTask = existing;
            } else {
                TaskItem nt = new TaskItem();
                nt.id = "t-" + AppRepository.uid();
                nt.title = title;
                nt.description = desc;
                nt.sectionId = secId;
                nt.subsectionId = subId;
                nt.energy = energy[0];
                nt.inFocus = focusCb.isChecked();
                nt.remindAt = taskRemindAt[0];
                nt.createdAt = System.currentTimeMillis();
                repo.state.tasks.add(0, nt);
                targetTask = nt;
            }
            repo.saveState();
            host.scheduleTaskReminder(targetTask);
            host.notifyWidgetChanged();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.renderAll();
        });
        box.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }

    public static void showSectionSheet(Context ctx, AppHost host, String sectionId) {
        ThemePalette th = host.theme();
        AppRepository repo = host.repo();
        Section existing = null;
        if (sectionId != null) {
            for (Section s : repo.state.sections) if (s.id.equals(sectionId)) existing = s;
        }
        final Section target = existing;

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView head = new TextView(ctx);
        head.setText(target != null ? "Настроить или удалить раздел" : "Новый раздел");
        head.setTextColor(th.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        head.setTypeface(null, Typeface.BOLD);
        box.addView(head, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        EditText nameIn = UiKit.makeInput(ctx, th, "Название раздела...", target != null ? target.name : "", 1);
        box.addView(nameIn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        final String[] selIcon = {target != null ? target.icon : "📁"};
        HorizontalScrollView icoHsv = UiKit.makeCleanHScroll(ctx);
        LinearLayout icoRow = new LinearLayout(ctx);
        icoRow.setOrientation(LinearLayout.HORIZONTAL);
        List<FrameLayout> icoBoxes = new ArrayList<>();
        Runnable syncIcons = () -> {
            for (int i = 0; i < SECTION_ICONS.length; i++) {
                boolean act = SECTION_ICONS[i].equals(selIcon[0]);
                icoBoxes.get(i).setBackground(UiKit.makeSolidRoundBg(
                        ctx,
                        act ? th.secondary : th.bg,
                        act ? th.primary : th.border,
                        12f,
                        act ? 1.8f : 1f
                ));
            }
        };
        for (String ic : SECTION_ICONS) {
            FrameLayout wrap = new FrameLayout(ctx);
            wrap.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4));
            View iv = UiKit.makeSectionIconView(ctx, ic, th, 32);
            if (iv instanceof TextView) iv.setBackground(null);
            wrap.addView(iv);
            wrap.setOnClickListener(v -> {
                selIcon[0] = ic;
                syncIcons.run();
            });
            icoBoxes.add(wrap);
            icoRow.addView(wrap, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
        }
        syncIcons.run();
        icoHsv.addView(icoRow);
        box.addView(icoHsv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        final Dialog[] dlgRef = new Dialog[1];
        LinearLayout actRow = new LinearLayout(ctx);
        actRow.setOrientation(LinearLayout.HORIZONTAL);

        if (target != null) {
            TextView del = UiKit.makeButton(ctx, "Удалить раздел", th.bg, th.danger, th.border, 12f);
            del.setOnClickListener(v -> {
                repo.state.sections.remove(target);
                for (TaskItem t : repo.state.tasks) {
                    if (target.id.equals(t.sectionId)) {
                        t.sectionId = "";
                        t.subsectionId = "";
                    }
                }
                repo.saveState();
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                host.toast("Раздел удалён");
                host.renderAll();
            });
            actRow.addView(del, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        }

        TextView save = UiKit.makeButton(ctx, "Сохранить", th.primary, th.onPrimary, 0, 12f);
        save.setOnClickListener(v -> {
            String n = nameIn.getText().toString().trim();
            if (n.isEmpty()) return;
            if (target != null) {
                target.name = n;
                target.icon = selIcon[0];
            } else {
                Section ns = new Section("sec-" + AppRepository.uid(), n, selIcon[0]);
                ns.subsections.add(new Subsection("sub-" + AppRepository.uid(), "Общее"));
                repo.state.sections.add(ns);
            }
            repo.saveState();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            host.renderAll();
        });
        actRow.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actRow);
        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }

    public static void showPhotoLightbox(Context ctx, AppHost host, PhotoItem photo) {
        ThemePalette th = host.theme();
        AppRepository repo = host.repo();
        Dialog dlg = new Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.argb(242, 10, 13, 16));
        int p = UiKit.dp(ctx, 16);
        root.setPadding(p, UiKit.dp(ctx, 36), p, p);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView delBtn = UiKit.makeButton(ctx, "Удалить", Color.argb(70, 230, 80, 80), Color.WHITE, 0, 12f);
        delBtn.setOnClickListener(v -> {
            repo.deletePhoto(photo);
            dlg.dismiss();
            host.toast("Фото удалено");
            host.renderAll();
        });
        top.addView(delBtn);

        View spacer = new View(ctx);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView closeBtn = UiKit.makeButton(ctx, "Закрыть", Color.argb(55, 255, 255, 255), Color.WHITE, 0, 12f);
        closeBtn.setOnClickListener(v -> dlg.dismiss());
        top.addView(closeBtn);
        root.addView(top);

        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap bmp = BitmapFactory.decodeFile(repo.getPhotoFile(photo).getAbsolutePath());
        if (bmp != null) iv.setImageBitmap(bmp);
        root.addView(iv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, 0, 0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12)));
        ((LinearLayout.LayoutParams) iv.getLayoutParams()).weight = 1f;

        // Icon actions strip
        HorizontalScrollView actScroll = UiKit.makeCleanHScroll(ctx);
        LinearLayout actRow = new LinearLayout(ctx);
        actRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView setInnerBtn = UiKit.makeButton(ctx, "🦊 Иконка внутри", th.primary, th.onPrimary, 0, 12f);
        setInnerBtn.setOnClickListener(v -> {
            repo.prefs.appIconPhotoId = photo.id;
            repo.savePrefs();
            host.toast("Фото поставлено на иконку внутри!");
            host.renderAll();
            dlg.dismiss();
        });
        actRow.addView(setInnerBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));

        TextView pinBtn = UiKit.makeButton(ctx, "📌 Ярлык на рабочий стол", Color.argb(55, 255, 255, 255), Color.WHITE, Color.argb(90, 255, 255, 255), 12f);
        pinBtn.setOnClickListener(v -> {
            repo.prefs.appIconPhotoId = photo.id;
            repo.savePrefs();
            Bitmap iconBmp = repo.getAppIconBitmap(256);
            boolean ok = createPinnedShortcut(ctx, iconBmp, "Vanilla");
            host.toast(ok ? "Запрос на ярлык отправлен!" : "Лаунчер не поддерживает авто-ярлыки");
            host.renderAll();
        });
        actRow.addView(pinBtn);
        actScroll.addView(actRow);
        root.addView(actScroll, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        LinearLayout capRow = new LinearLayout(ctx);
        capRow.setOrientation(LinearLayout.HORIZONTAL);
        capRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText capIn = UiKit.makeInput(ctx, th, "Подпись к фото...", photo.caption, 1);
        capIn.setTextColor(Color.WHITE);
        capIn.setHintTextColor(Color.argb(170, 255, 255, 255));
        capIn.setBackground(UiKit.makeSolidRoundBg(ctx, Color.argb(40, 255, 255, 255), Color.argb(70, 255, 255, 255), 12f, 1f));
        capRow.addView(capIn, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        ((LinearLayout.LayoutParams) capIn.getLayoutParams()).weight = 1f;

        TextView saveCap = UiKit.makeButton(ctx, "Ок", th.primary, th.onPrimary, 0, 12f);
        saveCap.setOnClickListener(v -> {
            photo.caption = capIn.getText().toString().trim();
            repo.savePhotosMeta();
            host.toast("Подпись сохранена");
            host.renderAll();
        });
        capRow.addView(saveCap);
        root.addView(capRow);

        dlg.setContentView(root);
        dlg.show();
    }

    private static boolean createPinnedShortcut(Context ctx, Bitmap bmp, String label) {
        try {
            if (bmp == null || !ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)) return false;
            Intent launch = new Intent(ctx, MainActivity.class);
            launch.setAction(Intent.ACTION_MAIN);
            ShortcutInfoCompat shortcut = new ShortcutInfoCompat.Builder(ctx, "custom-icon-" + System.currentTimeMillis())
                    .setShortLabel(label)
                    .setIcon(IconCompat.createWithBitmap(bmp))
                    .setIntent(launch)
                    .build();
            ShortcutManagerCompat.requestPinShortcut(ctx, shortcut, null);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void showWelcomeOverlay(Context ctx, AppHost host) {
        AppRepository repo = host.repo();
        UserPrefs prefs = repo.prefs;
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();

        Dialog dlg = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= 31 && glass) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    w.getAttributes().setBlurBehindRadius(24);
                } catch (Exception ignored) {}
            }
        }

        FrameLayout backdrop = new FrameLayout(ctx);
        backdrop.setBackgroundColor(Color.argb(135, 0, 0, 0));
        int p = UiKit.dp(ctx, 20);
        backdrop.setPadding(p, p, p, p);

        LinearLayout card = UiKit.makeCard(ctx, th, glass, 20f);
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout appIco = UiKit.makeAppIconView(ctx, repo.getAppIconBitmap(UiKit.dp(ctx, 48)), th, 48);
        card.addView(appIco, UiKit.lpMargin(UiKit.dp(ctx, 48), UiKit.dp(ctx, 48), 0, 0, 0, UiKit.dp(ctx, 8)));

        TextView badge = new TextView(ctx);
        badge.setText("Добро пожаловать");
        badge.setTextColor(th.primary);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        badge.setTypeface(null, Typeface.BOLD);
        card.addView(badge, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        // Swipeable random gallery carousel
        if (prefs.welcomeShowPhoto && !repo.photos.isEmpty()) {
            final List<PhotoItem> phs = repo.photos;
            ViewPager pager = new ViewPager(ctx);
            int carH = UiKit.dp(ctx, 210);
            pager.setLayoutParams(UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, carH, 0, 0, 0, UiKit.dp(ctx, 6)));
            pager.setBackground(UiKit.makeSolidRoundBg(ctx, th.bg, th.border, 18f, 1f));
            UiKit.clipRounded(pager, 18f);

            TextView capTv = new TextView(ctx);
            capTv.setTextColor(th.mutedText);
            capTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            capTv.setGravity(Gravity.CENTER);

            LinearLayout dotsRow = new LinearLayout(ctx);
            dotsRow.setOrientation(LinearLayout.HORIZONTAL);
            dotsRow.setGravity(Gravity.CENTER);

            pager.setAdapter(new PagerAdapter() {
                @Override public int getCount() { return phs.size(); }
                @Override public boolean isViewFromObject(@NonNull View view, @NonNull Object object) { return view == object; }
                @NonNull
                @Override
                public Object instantiateItem(@NonNull ViewGroup container, int position) {
                    ImageView iv = new ImageView(ctx);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    Bitmap b = BitmapFactory.decodeFile(repo.getPhotoFile(phs.get(position)).getAbsolutePath());
                    if (b != null) iv.setImageBitmap(b);
                    container.addView(iv, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    return iv;
                }
                @Override public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
                    container.removeView((View) object);
                }
            });

            Runnable syncCarouselUi = () -> {
                int pos = pager.getCurrentItem();
                String cp = phs.get(pos).caption;
                capTv.setText(cp != null ? cp : "");
                capTv.setVisibility(cp != null && !cp.trim().isEmpty() ? View.VISIBLE : View.GONE);
                dotsRow.removeAllViews();
                if (phs.size() > 1) {
                    for (int i = 0; i < phs.size(); i++) {
                        View d = new View(ctx);
                        boolean act = i == pos;
                        d.setBackground(UiKit.makeSolidRoundBg(ctx, act ? th.primary : th.border, 0, 99f, 0f));
                        dotsRow.addView(d, UiKit.lpMargin(UiKit.dp(ctx, act ? 16 : 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 3), 0, UiKit.dp(ctx, 3), 0));
                    }
                }
            };

            pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
                @Override public void onPageSelected(int position) { syncCarouselUi.run(); }
            });

            // RANDOM photo on entry!
            int rndIdx = phs.size() > 1 ? new Random().nextInt(phs.size()) : 0;
            pager.setCurrentItem(rndIdx, false);
            syncCarouselUi.run();

            card.addView(pager);
            if (phs.size() > 1) {
                card.addView(dotsRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4)));
            }
            card.addView(capTv);
        }

        int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greet = hr < 12 ? "Доброе утро" : hr < 18 ? "Добрый день" : "Добрый вечер";
        if (prefs.welcomeName != null && !prefs.welcomeName.isEmpty()) greet += ", " + prefs.welcomeName;

        TextView headTv = new TextView(ctx);
        headTv.setText(greet);
        headTv.setTextColor(th.text);
        headTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        headTv.setTypeface(null, Typeface.BOLD);
        headTv.setGravity(Gravity.CENTER);
        card.addView(headTv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 6)));

        TextView bodyTv = new TextView(ctx);
        bodyTv.setText(prefs.welcomeText);
        bodyTv.setTextColor(th.mutedText);
        bodyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        bodyTv.setGravity(Gravity.CENTER);
        card.addView(bodyTv, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        TextView enterBtn = UiKit.makeButton(ctx, "Войти спокойно →", th.primary, th.onPrimary, 0, 14f);
        enterBtn.setOnClickListener(v -> dlg.dismiss());
        card.addView(enterBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        TextView cfgBtn = UiKit.makeButton(ctx, "Настроить приветствие", th.bg, th.text, th.border, 14f);
        cfgBtn.setOnClickListener(v -> {
            dlg.dismiss();
            showWelcomeSheet(ctx, host);
        });
        card.addView(cfgBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10)));

        TextView auth = new TextView(ctx);
        auth.setText("Vanilla · by TheBestLol2");
        auth.setTextColor(th.mutedText);
        auth.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        card.addView(auth);

        android.widget.ScrollView welScroll = UiKit.makeCleanScroll(ctx);
        welScroll.setFillViewport(false);
        welScroll.addView(card, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        backdrop.addView(welScroll, clp);
        dlg.setContentView(backdrop);
        dlg.show();
        UiKit.animateEnter(card, 0, host.animMul());
    }

    public static void showOnboardingOverlay(Context ctx, AppHost host, Runnable onFinish) {
        ThemePalette th = host.theme();
        boolean glass = host.isGlass();
        String[][] slides = {
                {"🦊", "Vanilla · by TheBestLol2", "Нативное Android-приложение с плавными 60fps анимациями, без давления и серверов."},
                {"🏠", "Главная, привычки и настроение", "Отмечайте привычки, отслеживайте серии и самочувствие, запускайте таймер фокуса."},
                {"🗂️", "Разделы и подразделы", "Vanilla Land, ЕГЭ и ваши разделы — можно свободно создавать и удалять любые из них."},
                {"🖼️", "Галерея и свайпы", "Добавляйте фото в реальных пропорциях, ставьте их на иконку и свайпайте при входе."},
                {"✨", "Жидкое стекло и капли", "10+ тем, свои палитры, дыхательные практики и обновления «по воздуху»."}
        };

        Dialog dlg = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = dlg.getWindow();
        if (w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);

        FrameLayout backdrop = new FrameLayout(ctx);
        backdrop.setBackgroundColor(Color.argb(140, 0, 0, 0));
        int p = UiKit.dp(ctx, 20);
        backdrop.setPadding(p, p, p, p);

        LinearLayout card = UiKit.makeCard(ctx, th, glass, 20f);
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        ViewPager pager = new ViewPager(ctx);
        pager.setLayoutParams(UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 185), 0, 0, 0, UiKit.dp(ctx, 8)));

        pager.setAdapter(new PagerAdapter() {
            @Override public int getCount() { return slides.length; }
            @Override public boolean isViewFromObject(@NonNull View view, @NonNull Object object) { return view == object; }
            @NonNull
            @Override
            public Object instantiateItem(@NonNull ViewGroup container, int pos) {
                LinearLayout page = new LinearLayout(ctx);
                page.setOrientation(LinearLayout.VERTICAL);
                page.setGravity(Gravity.CENTER);
                TextView ico = new TextView(ctx);
                ico.setText(slides[pos][0]);
                ico.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f);
                ico.setGravity(Gravity.CENTER);
                page.addView(ico);

                TextView ttl = new TextView(ctx);
                ttl.setText(slides[pos][1]);
                ttl.setTextColor(th.text);
                ttl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
                ttl.setTypeface(null, Typeface.BOLD);
                ttl.setGravity(Gravity.CENTER);
                page.addView(ttl, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 6)));

                TextView dsc = new TextView(ctx);
                dsc.setText(slides[pos][2]);
                dsc.setTextColor(th.mutedText);
                dsc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                dsc.setGravity(Gravity.CENTER);
                page.addView(dsc);
                container.addView(page);
                return page;
            }
            @Override public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
                container.removeView((View) object);
            }
        });
        card.addView(pager);

        LinearLayout dotsRow = new LinearLayout(ctx);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        card.addView(dotsRow, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 14)));

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView skip = UiKit.makeButton(ctx, "Пропустить", th.bg, th.text, th.border, 12f);
        TextView next = UiKit.makeButton(ctx, "Далее →", th.primary, th.onPrimary, 0, 12f);
        btnRow.addView(skip, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 8), 0));
        btnRow.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(btnRow);

        Runnable syncUi = () -> {
            int pos = pager.getCurrentItem();
            next.setText(pos == slides.length - 1 ? "Начать! →" : "Далее →");
            dotsRow.removeAllViews();
            for (int i = 0; i < slides.length; i++) {
                View d = new View(ctx);
                boolean act = i == pos;
                d.setBackground(UiKit.makeSolidRoundBg(ctx, act ? th.primary : th.border, 0, 99f, 0f));
                dotsRow.addView(d, UiKit.lpMargin(UiKit.dp(ctx, act ? 18 : 7), UiKit.dp(ctx, 7), UiKit.dp(ctx, 3), 0, UiKit.dp(ctx, 3), 0));
            }
        };
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override public void onPageSelected(int position) { syncUi.run(); }
        });
        syncUi.run();

        skip.setOnClickListener(v -> {
            host.repo().prefs.onboardingDone = true;
            host.repo().savePrefs();
            dlg.dismiss();
            if (onFinish != null) onFinish.run();
        });
        next.setOnClickListener(v -> {
            int pos = pager.getCurrentItem();
            if (pos < slides.length - 1) pager.setCurrentItem(pos + 1, true);
            else {
                host.repo().prefs.onboardingDone = true;
                host.repo().savePrefs();
                dlg.dismiss();
                if (onFinish != null) onFinish.run();
            }
        });

        android.widget.ScrollView welScroll = UiKit.makeCleanScroll(ctx);
        welScroll.setFillViewport(false);
        welScroll.addView(card, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        backdrop.addView(welScroll, clp);
        dlg.setContentView(backdrop);
        dlg.setCancelable(false);
        dlg.show();
    }

    public static void showTaskReminderSheet(Context ctx, AppHost host, TaskItem task) {
        ThemePalette th = host.theme();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(ctx, 18);
        box.setPadding(p, UiKit.dp(ctx, 6), p, p);

        TextView head = new TextView(ctx);
        head.setText("Напомнить о задаче");
        head.setTextColor(th.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        head.setTypeface(null, Typeface.BOLD);
        box.addView(head, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 4)));

        TextView sub = new TextView(ctx);
        sub.setText(task.title);
        sub.setTextColor(th.mutedText);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        box.addView(sub, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        final Dialog[] dlgRef = new Dialog[1];
        long[][] presets = {
                {15 * 60 * 1000L},
                {60 * 60 * 1000L},
                {3 * 60 * 60 * 1000L}
        };
        String[] labels = {"Через 15 минут", "Через 1 час", "Через 3 часа"};
        for (int i = 0; i < presets.length; i++) {
            final long delta = presets[i][0];
            TextView b = UiKit.makeButton(ctx, "🔔 " + labels[i], th.secondary, th.onSecondary, 0, 12f);
            b.setOnClickListener(v -> {
                task.remindAt = System.currentTimeMillis() + delta;
                host.repo().saveState();
                host.scheduleTaskReminder(task);
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                host.renderAll();
            });
            box.addView(b, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));
        }

        TextView pickBtn = UiKit.makeButton(ctx, "📅 Выбрать дату и время", th.primary, th.onPrimary, 0, 12f);
        pickBtn.setOnClickListener(v -> pickDateTime(ctx, task.remindAt, ts -> {
            if (ts > 0L) {
                task.remindAt = ts;
                host.repo().saveState();
                host.scheduleTaskReminder(task);
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                host.renderAll();
            }
        }));
        box.addView(pickBtn, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 8)));

        if (task.remindAt > System.currentTimeMillis()) {
            TextView clearBtn = UiKit.makeButton(ctx, "Убрать напоминание", th.bg, th.danger, th.border, 12f);
            clearBtn.setOnClickListener(v -> {
                task.remindAt = 0L;
                host.repo().saveState();
                host.scheduleTaskReminder(task);
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                host.toast("Напоминание убрано");
                host.renderAll();
            });
            box.addView(clearBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        dlgRef[0] = UiKit.showGlassBottomSheet(ctx, th, host.isGlass(), host.animMul(), box);
    }

    private interface TimestampListener {
        void onChosen(long ts);
    }

    private static void pickDateTime(Context ctx, long initialMs, TimestampListener listener) {
        Calendar cal = Calendar.getInstance();
        if (initialMs > System.currentTimeMillis()) cal.setTimeInMillis(initialMs);
        else cal.add(Calendar.MINUTE, 30);

        new DatePickerDialog(ctx, (dp, y, m, d) -> {
            cal.set(Calendar.YEAR, y);
            cal.set(Calendar.MONTH, m);
            cal.set(Calendar.DAY_OF_MONTH, d);
            new TimePickerDialog(ctx, (tp, hh, mm) -> {
                cal.set(Calendar.HOUR_OF_DAY, hh);
                cal.set(Calendar.MINUTE, mm);
                cal.set(Calendar.SECOND, 0);
                listener.onChosen(cal.getTimeInMillis());
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static ArrayAdapter<String> makeThemedSpinnerAdapter(Context ctx, ThemePalette th, List<String> items) {
        return new ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(th.text);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                tv.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 10), UiKit.dp(ctx, 12), UiKit.dp(ctx, 10));
                return tv;
            }

            @Override
            public View getDropDownView(int position, View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setTextColor(th.text);
                tv.setBackgroundColor(th.cardSolid);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                tv.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 12), UiKit.dp(ctx, 14), UiKit.dp(ctx, 12));
                return tv;
            }
        };
    }
}
