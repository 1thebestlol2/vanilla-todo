package com.tihiy.spisok.receiver;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.tihiy.spisok.MainActivity;
import com.tihiy.spisok.R;
import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.HabitItem;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.UserPrefs;

import java.util.Calendar;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_REMINDERS = "vanilla_reminders";
    public static final String CHANNEL_TIMER = "vanilla_timer";

    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_SLOT = "slot";
    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_TASK_TITLE = "task_title";
    public static final String EXTRA_TASK_DESC = "task_desc";

    public static final String KIND_DAILY = "daily";
    public static final String KIND_TASK = "task";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            AppRepository repo = new AppRepository(context);
            scheduleAllAlarms(context, repo);
            return;
        }

        ensureChannels(context);
        if (!hasPostPermission(context)) return;

        String kind = intent != null ? intent.getStringExtra(EXTRA_KIND) : KIND_DAILY;
        if (KIND_TASK.equals(kind)) {
            String taskId = intent.getStringExtra(EXTRA_TASK_ID);
            String title = intent.getStringExtra(EXTRA_TASK_TITLE);
            String desc = intent.getStringExtra(EXTRA_TASK_DESC);

            AppRepository repo = new AppRepository(context);
            boolean stillValid = true;
            if (taskId != null) {
                for (TaskItem t : repo.state.tasks) {
                    if (taskId.equals(t.id)) {
                        if (t.done) stillValid = false;
                        t.remindAt = 0L;
                        repo.saveState();
                        break;
                    }
                }
            }
            if (!stillValid) return;

            String head = "🔔 Напоминание · Vanilla";
            String mainTxt = (title != null && !title.isEmpty()) ? title : "Время для спокойного шага";
            String bigTxt = (desc != null && !desc.trim().isEmpty()) ? mainTxt + "\n" + desc.trim() : mainTxt;
            int notifId = taskId != null ? Math.abs(taskId.hashCode()) + 600 : 601;
            postNotification(context, CHANNEL_REMINDERS, notifId, head, mainTxt, bigTxt);
            return;
        }

        // Daily check-in reminder (morning / midday / evening)
        String slot = intent != null ? intent.getStringExtra(EXTRA_SLOT) : "morning";
        AppRepository repo = new AppRepository(context);
        scheduleAllAlarms(context, repo);

        String today = AppRepository.todayKey();
        int openTasks = 0;
        for (TaskItem t : repo.state.tasks) {
            if (t.inFocus && !t.parked && !t.done) openTasks++;
        }
        int pendingHabits = 0;
        for (HabitItem h : repo.state.habits) {
            if (!h.completedDates.contains(today)) pendingHabits++;
        }

        String title;
        String body;
        int notifId;
        if ("midday".equals(slot)) {
            title = "Vanilla · Дневная пауза 🫧";
            body = "Сделайте глубокий вдох и проверьте 1 лёгкий шаг. Осталось дел: " + openTasks + ".";
            notifId = 402;
        } else if ("evening".equals(slot)) {
            title = "Vanilla · Вечерний итог 🌙";
            body = pendingHabits == 0 && openTasks == 0
                    ? "Отличный спокойный день — всё отмечено!"
                    : "Посмотрите итоги дня: привычек осталось " + pendingHabits + ", дел в фокусе " + openTasks + ".";
            notifId = 403;
        } else {
            title = "Vanilla · Утренний фокус 🦊";
            body = "Новый день! В фокусе дел: " + openTasks + ", привычек: " + pendingHabits + ". Начните с малого.";
            notifId = 401;
        }

        postNotification(context, CHANNEL_REMINDERS, notifId, title, body, body);
    }

    public static void ensureChannels(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;

        NotificationChannel remCh = new NotificationChannel(
                CHANNEL_REMINDERS,
                "Vanilla · Напоминания",
                NotificationManager.IMPORTANCE_HIGH
        );
        remCh.setDescription("Напоминания о задачах, привычках и спокойных паузах");
        nm.createNotificationChannel(remCh);

        NotificationChannel timerCh = new NotificationChannel(
                CHANNEL_TIMER,
                "Vanilla · Таймер фокуса",
                NotificationManager.IMPORTANCE_HIGH
        );
        timerCh.setDescription("Уведомление о завершении тихого таймера");
        nm.createNotificationChannel(timerCh);
    }

    public static boolean hasPostPermission(Context ctx) {
        if (Build.VERSION.SDK_INT < 33) return true;
        return ActivityCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void showInstantNotification(Context ctx, String title, String text, boolean isTimer) {
        ensureChannels(ctx);
        if (!hasPostPermission(ctx)) return;
        postNotification(
                ctx,
                isTimer ? CHANNEL_TIMER : CHANNEL_REMINDERS,
                isTimer ? 701 : 702,
                title,
                text,
                text
        );
    }

    private static void postNotification(Context ctx, String channel, int id, String title, String text, String bigText) {
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                ctx, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(R.drawable.vl_logo)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(bigText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .addAction(0, "Открыть Vanilla", pi);

        NotificationManagerCompat.from(ctx).notify(id, b.build());
    }

    public static void scheduleAllAlarms(Context ctx, AppRepository repo) {
        UserPrefs p = repo.prefs;
        scheduleDailySlot(ctx, 301, "morning", p.reminderEnabled, p.reminderHour, p.reminderMinute);
        scheduleDailySlot(ctx, 302, "midday", p.middayReminderEnabled, p.middayHour, p.middayMinute);
        scheduleDailySlot(ctx, 303, "evening", p.eveningReminderEnabled, p.eveningHour, p.eveningMinute);

        long now = System.currentTimeMillis();
        for (TaskItem t : repo.state.tasks) {
            if (!t.done && t.remindAt > now) {
                scheduleTaskAlarm(ctx, t);
            }
        }
    }

    private static void scheduleDailySlot(Context ctx, int reqCode, String slot, boolean enabled, int hour, int minute) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent intent = new Intent(ctx, ReminderReceiver.class);
        intent.putExtra(EXTRA_KIND, KIND_DAILY);
        intent.putExtra(EXTRA_SLOT, slot);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        am.cancel(pi);
        if (!enabled) return;

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis() + 5000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        setIdleSafeAlarm(am, cal.getTimeInMillis(), pi);
    }

    public static void scheduleTaskAlarm(Context ctx, TaskItem task) {
        if (task == null || task.id == null) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        int reqCode = 1000 + Math.abs(task.id.hashCode() % 100000);
        Intent intent = new Intent(ctx, ReminderReceiver.class);
        intent.putExtra(EXTRA_KIND, KIND_TASK);
        intent.putExtra(EXTRA_TASK_ID, task.id);
        intent.putExtra(EXTRA_TASK_TITLE, task.title);
        intent.putExtra(EXTRA_TASK_DESC, task.description);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        am.cancel(pi);
        if (task.done || task.remindAt <= System.currentTimeMillis()) return;
        setIdleSafeAlarm(am, task.remindAt, pi);
    }

    public static void cancelTaskAlarm(Context ctx, String taskId) {
        if (taskId == null) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        int reqCode = 1000 + Math.abs(taskId.hashCode() % 100000);
        Intent intent = new Intent(ctx, ReminderReceiver.class);
        intent.putExtra(EXTRA_KIND, KIND_TASK);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        am.cancel(pi);
    }

    private static void setIdleSafeAlarm(AlarmManager am, long triggerAtMs, PendingIntent pi) {
        if (Build.VERSION.SDK_INT >= 23) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
        }
    }
}
