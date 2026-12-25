package com.tihiy.spisok.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import com.tihiy.spisok.model.AppModels;
import com.tihiy.spisok.model.AppModels.AppState;
import com.tihiy.spisok.model.AppModels.CustomTheme;
import com.tihiy.spisok.model.AppModels.HabitItem;
import com.tihiy.spisok.model.AppModels.NoteItem;
import com.tihiy.spisok.model.AppModels.PhotoItem;
import com.tihiy.spisok.model.AppModels.Section;
import com.tihiy.spisok.model.AppModels.Subsection;
import com.tihiy.spisok.model.AppModels.SubtaskItem;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.UserPrefs;
import com.tihiy.spisok.model.AppModels.WorryItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class AppRepository {
    private static final String STATE_FILE = "tihiy_state.json";
    private static final String PREFS_FILE = "tihiy_prefs.json";
    private static final String GALLERY_FILE = "tihiy_gallery.json";

    private final Context ctx;
    private final File galleryDir;

    public AppState state;
    public UserPrefs prefs;
    public List<PhotoItem> photos = new ArrayList<>();

    public AppRepository(Context context) {
        this.ctx = context.getApplicationContext();
        this.galleryDir = new File(ctx.getFilesDir(), "gallery");
        if (!galleryDir.exists()) galleryDir.mkdirs();
        loadAll();
    }

    public static String uid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    public static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static int calcStreak(HabitItem habit) {
        if (habit.completedDates == null || habit.completedDates.isEmpty()) return 0;
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        String today = fmt.format(cal.getTime());
        int streak = 0;
        if (!habit.completedDates.contains(today)) {
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }
        for (int i = 0; i < 365; i++) {
            String key = fmt.format(cal.getTime());
            if (habit.completedDates.contains(key)) {
                streak++;
                cal.add(Calendar.DAY_OF_YEAR, -1);
            } else {
                break;
            }
        }
        return streak;
    }

    public static int compareSemver(String a, String b) {
        String[] pa = (a == null ? "0" : a).replaceAll("[^0-9.]", "").split("\\.");
        String[] pb = (b == null ? "0" : b).replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length && !pa[i].isEmpty() ? parseIntSafe(pa[i]) : 0;
            int vb = i < pb.length && !pb[i].isEmpty() ? parseIntSafe(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    public synchronized void loadAll() {
        state = loadStateInternal();
        prefs = loadPrefsInternal();
        photos = loadPhotosInternal();
        checkDailyReset();
    }

    public static long nextMidnightMs() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    public long getMsUntilDailyReset() {
        long target = prefs.nextDailyResetAt > 0L ? prefs.nextDailyResetAt : nextMidnightMs();
        return Math.max(0L, target - System.currentTimeMillis());
    }

    public synchronized boolean checkDailyReset() {
        String today = todayKey();
        long now = System.currentTimeMillis();
        if (prefs.lastDailyDayKey == null || prefs.lastDailyDayKey.isEmpty()) {
            prefs.lastDailyDayKey = today;
            if (prefs.nextDailyResetAt <= now) {
                prefs.nextDailyResetAt = nextMidnightMs();
            }
            savePrefs();
            return false;
        }
        boolean dayChanged = !today.equals(prefs.lastDailyDayKey);
        boolean periodElapsed = prefs.nextDailyResetAt > 0L && now >= prefs.nextDailyResetAt;
        if (!dayChanged && !periodElapsed) {
            return false;
        }

        // 24h cycle rollover: reset daily progress while preserving habit streaks & task history in sections
        boolean stateChanged = false;
        for (TaskItem t : state.tasks) {
            if (t.inFocus && t.done && !today.equals(t.doneDayKey)) {
                t.inFocus = false;
                stateChanged = true;
            }
        }
        prefs.lastDailyDayKey = today;
        long next = nextMidnightMs();
        while (next <= now) next += 24L * 60L * 60L * 1000L;
        prefs.nextDailyResetAt = next;

        if (stateChanged) saveState();
        savePrefs();
        return true;
    }

    private AppState defaultState() {
        AppState s = new AppState();

        Section vl = new Section("sec-vanilla", "Vanilla Land", "vl-logo");
        vl.subsections.add(new Subsection("sub-vl-1", "Идеи и планы"));
        vl.subsections.add(new Subsection("sub-vl-2", "Постройки и мир"));
        s.sections.add(vl);

        Section ege = new Section("sec-ege", "ЕГЭ", "📚");
        ege.subsections.add(new Subsection("sub-ege-1", "План и темы"));
        ege.subsections.add(new Subsection("sub-ege-2", "Пробники"));
        s.sections.add(ege);

        Section personal = new Section("sec-personal", "Личное", "🌿");
        personal.subsections.add(new Subsection("sub-p-1", "Общее"));
        s.sections.add(personal);

        long now = System.currentTimeMillis();
        TaskItem t1 = new TaskItem();
        t1.id = "t-vl-1";
        t1.title = "Настроить подразделы под Vanilla Land";
        t1.description = "Откройте вкладку «Разделы» → Vanilla Land → «+ Подраздел».";
        t1.sectionId = "sec-vanilla";
        t1.subsectionId = "sub-vl-1";
        t1.energy = "light";
        t1.inFocus = true;
        t1.createdAt = now;
        s.tasks.add(t1);

        TaskItem t2 = new TaskItem();
        t2.id = "t-ege-1";
        t2.title = "Добавить предметы в ЕГЭ";
        t2.description = "Для каждого предмета можно создать свой подраздел и отслеживать шаги без спешки.";
        t2.sectionId = "sec-ege";
        t2.subsectionId = "sub-ege-1";
        t2.energy = "light";
        t2.inFocus = true;
        t2.createdAt = now - 2000;
        s.tasks.add(t2);

        HabitItem h1 = new HabitItem();
        h1.id = "hab-1";
        h1.name = "Сделать 1 небольшой шаг без давления";
        s.habits.add(h1);

        HabitItem h2 = new HabitItem();
        h2.id = "hab-2";
        h2.name = "Попить воды и выдохнуть";
        s.habits.add(h2);

        NoteItem n1 = new NoteItem();
        n1.id = "note-1";
        n1.title = "Личная заметка";
        n1.body = "Здесь можно сохранять всё нужное: координаты в Vanilla Land, формулы для ЕГЭ и важные мысли.";
        n1.pinned = true;
        n1.colorTag = 1;
        n1.createdAt = now;
        s.notes.add(n1);

        return s;
    }

    private AppState loadStateInternal() {
        File f = new File(ctx.getFilesDir(), STATE_FILE);
        if (!f.exists()) {
            AppState d = defaultState();
            saveStateInternal(d);
            return d;
        }
        try {
            return parseStateJson(new JSONObject(readFileString(f)));
        } catch (Exception e) {
            return defaultState();
        }
    }

    private AppState parseStateJson(JSONObject obj) {
        AppState s = new AppState();
        JSONArray secs = obj.optJSONArray("sections");
        if (secs != null) {
            for (int i = 0; i < secs.length(); i++) {
                JSONObject sj = secs.optJSONObject(i);
                if (sj == null) continue;
                String ico = sj.optString("icon", "📁");
                if ("sec-vanilla".equals(sj.optString("id")) && "🍦".equals(ico)) ico = "vl-logo";
                Section sec = new Section(sj.optString("id"), sj.optString("name"), ico);
                JSONArray subs = sj.optJSONArray("subsections");
                if (subs != null) {
                    for (int j = 0; j < subs.length(); j++) {
                        JSONObject sb = subs.optJSONObject(j);
                        if (sb != null) sec.subsections.add(new Subsection(sb.optString("id"), sb.optString("name")));
                    }
                }
                s.sections.add(sec);
            }
        }
        JSONArray ts = obj.optJSONArray("tasks");
        if (ts != null) {
            for (int i = 0; i < ts.length(); i++) {
                JSONObject tj = ts.optJSONObject(i);
                if (tj == null) continue;
                TaskItem t = new TaskItem();
                t.id = tj.optString("id", uid());
                t.title = tj.optString("title", "");
                t.description = tj.optString("description", "");
                t.sectionId = tj.optString("sectionId", "");
                t.subsectionId = tj.optString("subsectionId", "");
                t.energy = tj.optString("energy", "light");
                t.inFocus = tj.optBoolean("inFocus", true);
                t.parked = tj.optBoolean("parked", false);
                t.done = tj.optBoolean("done", false);
                t.doneDayKey = tj.optString("doneDayKey", "");
                t.remindAt = tj.optLong("remindAt", 0L);
                t.createdAt = tj.optLong("createdAt", System.currentTimeMillis());
                JSONArray subA = tj.optJSONArray("subtasks");
                if (subA != null) {
                    for (int j = 0; j < subA.length(); j++) {
                        JSONObject st = subA.optJSONObject(j);
                        if (st != null) {
                            t.subtasks.add(new SubtaskItem(st.optString("id", uid()), st.optString("text", ""), st.optBoolean("done", false)));
                        }
                    }
                }
                s.tasks.add(t);
            }
        }
        JSONArray hs = obj.optJSONArray("habits");
        if (hs != null) {
            for (int i = 0; i < hs.length(); i++) {
                JSONObject hj = hs.optJSONObject(i);
                if (hj == null) continue;
                HabitItem h = new HabitItem();
                h.id = hj.optString("id", uid());
                h.name = hj.optString("name", "");
                JSONArray dates = hj.optJSONArray("completedDates");
                if (dates != null) {
                    for (int j = 0; j < dates.length(); j++) h.completedDates.add(dates.optString(j));
                }
                s.habits.add(h);
            }
        }
        JSONArray ns = obj.optJSONArray("notes");
        if (ns != null) {
            for (int i = 0; i < ns.length(); i++) {
                JSONObject nj = ns.optJSONObject(i);
                if (nj == null) continue;
                NoteItem n = new NoteItem();
                n.id = nj.optString("id", uid());
                n.title = nj.optString("title", "");
                n.body = nj.optString("body", "");
                n.pinned = nj.optBoolean("pinned", false);
                n.colorTag = nj.optInt("colorTag", 0);
                n.createdAt = nj.optLong("createdAt", System.currentTimeMillis());
                s.notes.add(n);
            }
        }
        JSONArray ws = obj.optJSONArray("worries");
        if (ws != null) {
            for (int i = 0; i < ws.length(); i++) {
                JSONObject wj = ws.optJSONObject(i);
                if (wj == null) continue;
                WorryItem w = new WorryItem();
                w.id = wj.optString("id", uid());
                w.text = wj.optString("text", "");
                w.createdAt = wj.optLong("createdAt", System.currentTimeMillis());
                s.worries.add(w);
            }
        }
        JSONObject moods = obj.optJSONObject("moodByDate");
        if (moods != null) {
            Iterator<String> keys = moods.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                s.moodByDate.put(k, moods.optInt(k, 0));
            }
        }
        return s;
    }

    private JSONObject serializeStateJson(AppState s) throws Exception {
        JSONObject obj = new JSONObject();
        JSONArray secs = new JSONArray();
        for (Section sec : s.sections) {
            JSONObject sj = new JSONObject();
            sj.put("id", sec.id);
            sj.put("name", sec.name);
            sj.put("icon", sec.icon);
            JSONArray subs = new JSONArray();
            for (Subsection sb : sec.subsections) {
                JSONObject sbj = new JSONObject();
                sbj.put("id", sb.id);
                sbj.put("name", sb.name);
                subs.put(sbj);
            }
            sj.put("subsections", subs);
            secs.put(sj);
        }
        obj.put("sections", secs);

        JSONArray ts = new JSONArray();
        for (TaskItem t : s.tasks) {
            JSONObject tj = new JSONObject();
            tj.put("id", t.id);
            tj.put("title", t.title);
            tj.put("description", t.description);
            tj.put("sectionId", t.sectionId);
            tj.put("subsectionId", t.subsectionId);
            tj.put("energy", t.energy);
            tj.put("inFocus", t.inFocus);
            tj.put("parked", t.parked);
            tj.put("done", t.done);
            tj.put("doneDayKey", t.doneDayKey);
            tj.put("remindAt", t.remindAt);
            tj.put("createdAt", t.createdAt);
            JSONArray subA = new JSONArray();
            for (SubtaskItem st : t.subtasks) {
                JSONObject stj = new JSONObject();
                stj.put("id", st.id);
                stj.put("text", st.text);
                stj.put("done", st.done);
                subA.put(stj);
            }
            tj.put("subtasks", subA);
            ts.put(tj);
        }
        obj.put("tasks", ts);

        JSONArray hs = new JSONArray();
        for (HabitItem h : s.habits) {
            JSONObject hj = new JSONObject();
            hj.put("id", h.id);
            hj.put("name", h.name);
            JSONArray ds = new JSONArray();
            for (String d : h.completedDates) ds.put(d);
            hj.put("completedDates", ds);
            hs.put(hj);
        }
        obj.put("habits", hs);

        JSONArray ns = new JSONArray();
        for (NoteItem n : s.notes) {
            JSONObject nj = new JSONObject();
            nj.put("id", n.id);
            nj.put("title", n.title);
            nj.put("body", n.body);
            nj.put("pinned", n.pinned);
            nj.put("colorTag", n.colorTag);
            nj.put("createdAt", n.createdAt);
            ns.put(nj);
        }
        obj.put("notes", ns);

        JSONArray ws = new JSONArray();
        for (WorryItem w : s.worries) {
            JSONObject wj = new JSONObject();
            wj.put("id", w.id);
            wj.put("text", w.text);
            wj.put("createdAt", w.createdAt);
            ws.put(wj);
        }
        obj.put("worries", ws);

        JSONObject moods = new JSONObject();
        for (String k : s.moodByDate.keySet()) {
            Integer v = s.moodByDate.get(k);
            if (v != null) moods.put(k, v);
        }
        obj.put("moodByDate", moods);
        return obj;
    }

    public synchronized void saveState() {
        saveStateInternal(state);
    }

    private void saveStateInternal(AppState s) {
        try {
            writeFileString(new File(ctx.getFilesDir(), STATE_FILE), serializeStateJson(s).toString());
        } catch (Exception ignored) {}
    }

    private UserPrefs loadPrefsInternal() {
        File f = new File(ctx.getFilesDir(), PREFS_FILE);
        UserPrefs p = new UserPrefs();
        if (!f.exists()) return p;
        try {
            JSONObject o = new JSONObject(readFileString(f));
            p.themeId = o.optString("themeId", "sage");
            JSONArray hid = o.optJSONArray("hiddenThemes");
            if (hid != null) {
                for (int i = 0; i < hid.length(); i++) p.hiddenThemes.add(hid.optString(i));
            }
            JSONArray cts = o.optJSONArray("customThemes");
            if (cts != null) {
                for (int i = 0; i < cts.length(); i++) {
                    JSONObject cj = cts.optJSONObject(i);
                    if (cj == null) continue;
                    CustomTheme ct = new CustomTheme();
                    ct.id = cj.optString("id", "custom-" + uid());
                    ct.name = cj.optString("name", "Своя тема");
                    ct.dark = cj.optBoolean("dark", true);
                    ct.accentHex = cj.optString("accentHex", "#5AD2B4");
                    ct.orbHex = cj.optString("orbHex", "#7B7CF0");
                    p.customThemes.add(ct);
                }
            }
            p.liquidGlass = o.optBoolean("liquidGlass", true);
            p.onboardingDone = o.optBoolean("onboardingDone", false);
            p.welcomeEnabled = o.optBoolean("welcomeEnabled", false);
            p.welcomeName = o.optString("welcomeName", "");
            p.welcomeText = o.optString("welcomeText", p.welcomeText);
            p.welcomeShowPhoto = o.optBoolean("welcomeShowPhoto", true);
            p.appIconPhotoId = o.optString("appIconPhotoId", "");
            String loadedOta = o.optString("otaUrl", "");
            p.otaUrl = loadedOta.isEmpty() ? p.otaUrl : loadedOta;
            p.animSpeed = o.optInt("animSpeed", 0);
            p.hapticsEnabled = o.optBoolean("hapticsEnabled", true);
            p.reminderEnabled = o.optBoolean("reminderEnabled", false);
            p.reminderHour = o.optInt("reminderHour", 9);
            p.reminderMinute = o.optInt("reminderMinute", 0);
            p.middayReminderEnabled = o.optBoolean("middayReminderEnabled", false);
            p.middayHour = o.optInt("middayHour", 14);
            p.middayMinute = o.optInt("middayMinute", 30);
            p.eveningReminderEnabled = o.optBoolean("eveningReminderEnabled", false);
            p.eveningHour = o.optInt("eveningHour", 20);
            p.eveningMinute = o.optInt("eveningMinute", 30);
            p.lastDailyDayKey = o.optString("lastDailyDayKey", "");
            p.nextDailyResetAt = o.optLong("nextDailyResetAt", 0L);
        } catch (Exception ignored) {}
        return p;
    }

    public synchronized void savePrefs() {
        try {
            JSONObject o = new JSONObject();
            o.put("themeId", prefs.themeId);
            JSONArray hid = new JSONArray();
            for (String h : prefs.hiddenThemes) hid.put(h);
            o.put("hiddenThemes", hid);

            JSONArray cts = new JSONArray();
            for (CustomTheme ct : prefs.customThemes) {
                JSONObject cj = new JSONObject();
                cj.put("id", ct.id);
                cj.put("name", ct.name);
                cj.put("dark", ct.dark);
                cj.put("accentHex", ct.accentHex);
                cj.put("orbHex", ct.orbHex);
                cts.put(cj);
            }
            o.put("customThemes", cts);
            o.put("liquidGlass", prefs.liquidGlass);
            o.put("onboardingDone", prefs.onboardingDone);
            o.put("welcomeEnabled", prefs.welcomeEnabled);
            o.put("welcomeName", prefs.welcomeName);
            o.put("welcomeText", prefs.welcomeText);
            o.put("welcomeShowPhoto", prefs.welcomeShowPhoto);
            o.put("appIconPhotoId", prefs.appIconPhotoId);
            o.put("otaUrl", prefs.otaUrl);
            o.put("animSpeed", prefs.animSpeed);
            o.put("hapticsEnabled", prefs.hapticsEnabled);
            o.put("reminderEnabled", prefs.reminderEnabled);
            o.put("reminderHour", prefs.reminderHour);
            o.put("reminderMinute", prefs.reminderMinute);
            o.put("middayReminderEnabled", prefs.middayReminderEnabled);
            o.put("middayHour", prefs.middayHour);
            o.put("middayMinute", prefs.middayMinute);
            o.put("eveningReminderEnabled", prefs.eveningReminderEnabled);
            o.put("eveningHour", prefs.eveningHour);
            o.put("eveningMinute", prefs.eveningMinute);
            o.put("lastDailyDayKey", prefs.lastDailyDayKey);
            o.put("nextDailyResetAt", prefs.nextDailyResetAt);
            writeFileString(new File(ctx.getFilesDir(), PREFS_FILE), o.toString());
        } catch (Exception ignored) {}
    }

    private List<PhotoItem> loadPhotosInternal() {
        List<PhotoItem> list = new ArrayList<>();
        File f = new File(ctx.getFilesDir(), GALLERY_FILE);
        if (!f.exists()) return list;
        try {
            JSONArray arr = new JSONArray(readFileString(f));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                PhotoItem p = new PhotoItem();
                p.id = o.optString("id");
                p.fileName = o.optString("fileName");
                p.caption = o.optString("caption", "");
                p.width = o.optInt("width", 1000);
                p.height = o.optInt("height", 1000);
                p.createdAt = o.optLong("createdAt", 0L);
                if (getPhotoFile(p).exists()) list.add(p);
            }
            Collections.sort(list, (a, b) -> Long.compare(b.createdAt, a.createdAt));
        } catch (Exception ignored) {}
        return list;
    }

    public synchronized void savePhotosMeta() {
        try {
            JSONArray arr = new JSONArray();
            for (PhotoItem p : photos) {
                JSONObject o = new JSONObject();
                o.put("id", p.id);
                o.put("fileName", p.fileName);
                o.put("caption", p.caption);
                o.put("width", p.width);
                o.put("height", p.height);
                o.put("createdAt", p.createdAt);
                arr.put(o);
            }
            writeFileString(new File(ctx.getFilesDir(), GALLERY_FILE), arr.toString());
        } catch (Exception ignored) {}
    }

    public File getPhotoFile(PhotoItem p) {
        return new File(galleryDir, p.fileName);
    }

    public PhotoItem importPhotoFromUri(Uri uri) {
        try {
            ContentResolver cr = ctx.getContentResolver();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = cr.openInputStream(uri)) {
                if (is == null) return null;
                BitmapFactory.decodeStream(is, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int maxDim = 1280;
            int sample = 1;
            while ((bounds.outWidth / sample) > maxDim * 2 || (bounds.outHeight / sample) > maxDim * 2) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap decoded;
            try (InputStream is = cr.openInputStream(uri)) {
                decoded = BitmapFactory.decodeStream(is, null, opts);
            }
            if (decoded == null) return null;

            int rotation = 0;
            try (InputStream is = cr.openInputStream(uri)) {
                if (is != null) {
                    ExifInterface exif = new ExifInterface(is);
                    int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (ori == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
                }
            } catch (Exception ignored) {}

            Bitmap oriented = decoded;
            if (rotation != 0) {
                Matrix m = new Matrix();
                m.postRotate(rotation);
                oriented = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
                if (oriented != decoded) decoded.recycle();
            }

            int w = oriented.getWidth(), h = oriented.getHeight();
            Bitmap finalBmp = oriented;
            if (w > maxDim || h > maxDim) {
                float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                int nw = Math.max(1, Math.round(w * scale));
                int nh = Math.max(1, Math.round(h * scale));
                finalBmp = Bitmap.createScaledBitmap(oriented, nw, nh, true);
                if (finalBmp != oriented) oriented.recycle();
            }

            String id = "ph-" + uid();
            String fileName = id + ".jpg";
            File outFile = new File(galleryDir, fileName);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 86, fos);
            }

            PhotoItem item = new PhotoItem();
            item.id = id;
            item.fileName = fileName;
            item.width = finalBmp.getWidth();
            item.height = finalBmp.getHeight();
            item.createdAt = System.currentTimeMillis();
            finalBmp.recycle();

            photos.add(0, item);
            savePhotosMeta();
            return item;
        } catch (Exception e) {
            return null;
        }
    }

    public void deletePhoto(PhotoItem item) {
        if (item == null) return;
        File f = getPhotoFile(item);
        if (f.exists()) f.delete();
        photos.remove(item);
        if (item.id.equals(prefs.appIconPhotoId)) {
            prefs.appIconPhotoId = "";
            savePrefs();
        }
        savePhotosMeta();
    }

    public Bitmap getAppIconBitmap(int targetSizePx) {
        if (prefs.appIconPhotoId == null || prefs.appIconPhotoId.isEmpty()) return null;
        PhotoItem target = null;
        for (PhotoItem p : photos) {
            if (p.id.equals(prefs.appIconPhotoId)) {
                target = p;
                break;
            }
        }
        if (target == null) return null;
        File f = getPhotoFile(target);
        if (!f.exists()) return null;
        Bitmap raw = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (raw == null) return null;
        int side = Math.min(raw.getWidth(), raw.getHeight());
        int x = (raw.getWidth() - side) / 2;
        int y = (raw.getHeight() - side) / 2;
        Bitmap square = Bitmap.createBitmap(raw, x, y, side, side);
        Bitmap scaled = Bitmap.createScaledBitmap(square, targetSizePx, targetSizePx, true);
        if (square != raw) raw.recycle();
        if (scaled != square) square.recycle();
        return scaled;
    }

    public String exportBackupJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "Vanilla");
            root.put("version", 4);
            root.put("exportedAt", System.currentTimeMillis());
            root.put("state", serializeStateJson(state));
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    public boolean importBackupJson(String json) {
        try {
            JSONObject root = new JSONObject(json);
            JSONObject st = root.has("state") ? root.getJSONObject("state") : root;
            if (!st.has("sections") && !st.has("tasks")) return false;
            AppState parsed = parseStateJson(st);
            this.state = parsed;
            saveState();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String readFileString(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
            return bos.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void writeFileString(File f, String content) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}
