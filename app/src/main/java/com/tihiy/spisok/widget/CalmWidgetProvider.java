package com.tihiy.spisok.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import com.tihiy.spisok.MainActivity;
import com.tihiy.spisok.R;
import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.HabitItem;
import com.tihiy.spisok.model.AppModels.TaskItem;

public class CalmWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateAll(context);
    }

    public static void updateAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, CalmWidgetProvider.class));
        if (ids == null || ids.length == 0) return;

        AppRepository repo = new AppRepository(context);
        String today = AppRepository.todayKey();
        int totH = repo.state.habits.size();
        int doneH = 0;
        for (HabitItem h : repo.state.habits) {
            if (h.completedDates.contains(today)) doneH++;
        }

        StringBuilder tasksSb = new StringBuilder();
        int count = 0;
        for (TaskItem t : repo.state.tasks) {
            if (t.inFocus && !t.parked && !t.done) {
                if (count > 0) tasksSb.append('\n');
                tasksSb.append("• ").append(t.title);
                count++;
                if (count >= 3) break;
            }
        }
        String body = count > 0 ? tasksSb.toString() : "Сегодня всё спокойно — свободный день!";

        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                context, 200, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_calm);
            rv.setTextViewText(R.id.widgetHabitsBadge, "Привычки " + doneH + "/" + totH);
            rv.setTextViewText(R.id.widgetTasksText, body);
            rv.setOnClickPendingIntent(R.id.widgetRoot, pi);
            mgr.updateAppWidget(id, rv);
        }
    }
}
