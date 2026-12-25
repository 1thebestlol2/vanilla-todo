package com.tihiy.spisok.model;

import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AppModels {
    private AppModels() {}

    public static class Subsection {
        public String id;
        public String name;

        public Subsection(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    public static class Section {
        public String id;
        public String name;
        public String icon; // "vl-logo" or emoji
        public List<Subsection> subsections = new ArrayList<>();

        public Section(String id, String name, String icon) {
            this.id = id;
            this.name = name;
            this.icon = icon;
        }
    }

    public static class SubtaskItem {
        public String id;
        public String text;
        public boolean done;

        public SubtaskItem(String id, String text, boolean done) {
            this.id = id;
            this.text = text;
            this.done = done;
        }
    }

    public static class TaskItem {
        public String id;
        public String title;
        public String description = "";
        public String sectionId = "";
        public String subsectionId = "";
        public String energy = "light"; // "light", "normal", "deep"
        public boolean inFocus = true;
        public boolean parked = false;
        public boolean done = false;
        public String doneDayKey = "";
        public long remindAt = 0L;
        public List<SubtaskItem> subtasks = new ArrayList<>();
        public long createdAt;
    }

    public static class HabitItem {
        public String id;
        public String name;
        public List<String> completedDates = new ArrayList<>();
    }

    public static class NoteItem {
        public String id;
        public String title;
        public String body = "";
        public boolean pinned = false;
        public int colorTag = 0; // 0=default, 1=accent, 2=orb, 3=warm
        public long createdAt;
    }

    public static class WorryItem {
        public String id;
        public String text;
        public long createdAt;
    }

    public static class PhotoItem {
        public String id;
        public String fileName;
        public String caption = "";
        public int width = 1000;
        public int height = 1000;
        public long createdAt;
    }

    public static class CustomTheme {
        public String id;
        public String name;
        public boolean dark;
        public String accentHex;
        public String orbHex;
    }

    public static class AppState {
        public List<Section> sections = new ArrayList<>();
        public List<TaskItem> tasks = new ArrayList<>();
        public List<HabitItem> habits = new ArrayList<>();
        public List<NoteItem> notes = new ArrayList<>();
        public List<WorryItem> worries = new ArrayList<>();
        public Map<String, Integer> moodByDate = new HashMap<>();
    }

    public static class UserPrefs {
        public String themeId = "sage";
        public List<String> hiddenThemes = new ArrayList<>();
        public List<CustomTheme> customThemes = new ArrayList<>();
        public boolean liquidGlass = true;
        public boolean onboardingDone = false;
        public boolean welcomeEnabled = false;
        public String welcomeName = "";
        public String welcomeText = "Сегодня можно двигаться в своём темпе. Сделайте один маленький шаг.";
        public boolean welcomeShowPhoto = true;
        public String appIconPhotoId = "";
        public String otaUrl = "https://api.github.com/repos/1thebestlol2/vanilla-todo/releases/latest";
        public int animSpeed = 0; // 0 = Спокойно, 1 = Плавно, 2 = Быстро
        public boolean hapticsEnabled = true;
        public boolean reminderEnabled = false;
        public int reminderHour = 9;
        public int reminderMinute = 0;
        public boolean middayReminderEnabled = false;
        public int middayHour = 14;
        public int middayMinute = 30;
        public boolean eveningReminderEnabled = false;
        public int eveningHour = 20;
        public int eveningMinute = 30;
        public String lastDailyDayKey = "";
        public long nextDailyResetAt = 0L;

        public float animMultiplier() {
            if (animSpeed == 0) return 1.35f;
            if (animSpeed == 2) return 0.7f;
            return 1.0f;
        }
    }

    public static class ThemePalette {
        public String id;
        public String name;
        public boolean dark;
        public int bg;
        public int card;
        public int cardSolid;
        public int text;
        public int mutedText;
        public int primary;
        public int onPrimary;
        public int secondary;
        public int onSecondary;
        public int border;
        public int accentBorder;
        public int orb1;
        public int orb2;
        public int danger;
    }

    public static List<ThemePalette> getBuiltinThemes() {
        List<ThemePalette> list = new ArrayList<>();
        list.add(buildPalette("sage", "Шалфей", false, "#EAF1EC", "#F6FAF7", "#18221D", "#586A60", "#3B785F", "#82B496"));
        list.add(buildPalette("forest", "Ночной лес", true, "#0E1713", "#15231C", "#ECF4EF", "#93A89C", "#48C48E", "#367692"));
        list.add(buildPalette("ocean", "Океан", false, "#E9F3F8", "#F5FAFC", "#15232E", "#546B7A", "#2C73A8", "#50B9B4"));
        list.add(buildPalette("lavender", "Лаванда", true, "#151221", "#1F1A30", "#F3EFFE", "#A89EC2", "#A984F0", "#D186B6"));
        list.add(buildPalette("sunset", "Закат", false, "#FAF0EB", "#FFF8F4", "#2C1D16", "#785D51", "#D46E42", "#EBBE80"));
        list.add(buildPalette("cybermint", "Кибер-мята", true, "#0B1618", "#122326", "#E9FDFB", "#8AB2B4", "#20E0B0", "#2DB2E0"));
        list.add(buildPalette("sakura", "Сакура", false, "#FBEEF3", "#FFF7FA", "#2B1821", "#785966", "#D95D8D", "#B098E0"));
        list.add(buildPalette("midnight", "Полночь", true, "#0D1320", "#151E30", "#EEF3FC", "#91A1BD", "#559CF7", "#3EC4D6"));
        list.add(buildPalette("amber", "Янтарь", true, "#19130D", "#251C14", "#FCF4E8", "#B49F88", "#E59D4B", "#EBC270"));
        list.add(buildPalette("aurora", "Сияние", true, "#0E161C", "#16232D", "#ECF9FA", "#90AEB5", "#36D4BC", "#8A66EC"));
        return list;
    }

    public static ThemePalette buildPalette(String id, String name, boolean dark,
                                            String bgHex, String cardHex, String textHex,
                                            String mutedHex, String primaryHex, String orb2Hex) {
        ThemePalette p = new ThemePalette();
        p.id = id;
        p.name = name;
        p.dark = dark;
        p.bg = Color.parseColor(bgHex);
        p.cardSolid = Color.parseColor(cardHex);
        p.card = ColorUtils.setAlphaComponent(p.cardSolid, dark ? 212 : 222);
        p.text = Color.parseColor(textHex);
        p.mutedText = Color.parseColor(mutedHex);
        p.primary = Color.parseColor(primaryHex);
        p.onPrimary = ColorUtils.calculateLuminance(p.primary) > 0.45 ? Color.parseColor("#111714") : Color.WHITE;
        p.secondary = ColorUtils.setAlphaComponent(p.primary, dark ? 48 : 34);
        p.onSecondary = dark ? ColorUtils.blendARGB(p.primary, Color.WHITE, 0.35f) : ColorUtils.blendARGB(p.primary, Color.BLACK, 0.2f);
        p.border = dark ? Color.argb(46, 255, 255, 255) : Color.argb(34, 24, 34, 29);
        p.accentBorder = ColorUtils.setAlphaComponent(p.primary, dark ? 115 : 95);
        p.orb1 = p.primary;
        p.orb2 = Color.parseColor(orb2Hex);
        p.danger = dark ? Color.parseColor("#F07178") : Color.parseColor("#C94A4A");
        return p;
    }

    public static ThemePalette buildCustomPalette(CustomTheme ct) {
        String bg = ct.dark ? "#10141B" : "#F3F6F9";
        String card = ct.dark ? "#19202B" : "#FFFFFF";
        String text = ct.dark ? "#F0F4FA" : "#182028";
        String muted = ct.dark ? "#95A2B5" : "#5B6878";
        return buildPalette(ct.id, ct.name, ct.dark, bg, card, text, muted, ct.accentHex, ct.orbHex);
    }

    public static ThemePalette resolveTheme(UserPrefs prefs) {
        List<ThemePalette> builtins = getBuiltinThemes();
        for (ThemePalette t : builtins) {
            if (t.id.equals(prefs.themeId)) return t;
        }
        for (CustomTheme ct : prefs.customThemes) {
            if (ct.id.equals(prefs.themeId)) return buildCustomPalette(ct);
        }
        for (ThemePalette t : builtins) {
            if (!prefs.hiddenThemes.contains(t.id)) return t;
        }
        if (!prefs.customThemes.isEmpty()) return buildCustomPalette(prefs.customThemes.get(0));
        return builtins.get(0);
    }
}
