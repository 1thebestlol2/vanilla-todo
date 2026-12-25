package com.tihiy.spisok.ui;

import android.view.View;

import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.PhotoItem;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;

public interface AppHost {
    AppRepository repo();
    ThemePalette theme();
    boolean isGlass();
    float animMul();
    boolean isEntranceAnimActive();
    void toast(String msg);
    void haptic(View v);
    void burstAt(View anchor);
    void renderAll();
    void goToTab(int tabIndex);
    void openTaskSheet(TaskItem existing, String presetSectionId, String presetSubId);
    void openSectionSheet(String sectionId);
    void openThemeSheet();
    void openWelcomeSheet();
    void showWelcomeOverlay(boolean force);
    void showOnboardingOverlay();
    void pickPhotos();
    void openPhotoLightbox(PhotoItem photo);
    void startFocusTimer(int minutes, String label);
    void exportBackup();
    void importBackup();
    void checkOta(String url);
    void installPendingOta();
    void syncNotificationsAndAlarms();
    void scheduleTaskReminder(TaskItem task);
    void sendTestNotification();
    void notifyWidgetChanged();
}
