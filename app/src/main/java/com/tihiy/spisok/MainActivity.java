package com.tihiy.spisok;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels;
import com.tihiy.spisok.model.AppModels.PhotoItem;
import com.tihiy.spisok.model.AppModels.Section;
import com.tihiy.spisok.model.AppModels.TaskItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.receiver.ReminderReceiver;
import com.tihiy.spisok.ui.AmbientOrbsView;
import com.tihiy.spisok.ui.AppHost;
import com.tihiy.spisok.ui.ConfettiBurstView;
import com.tihiy.spisok.ui.ModalManager;
import com.tihiy.spisok.ui.UiKit;
import com.tihiy.spisok.ui.tabs.CalmTabController;
import com.tihiy.spisok.ui.tabs.GalleryTabController;
import com.tihiy.spisok.ui.tabs.HomeTabController;
import com.tihiy.spisok.ui.tabs.MineTabController;
import com.tihiy.spisok.ui.tabs.SectionsTabController;
import com.tihiy.spisok.widget.CalmWidgetProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements AppHost {
    private static final String[][] NAV_ITEMS = {
            {"🏠", "Главная"},
            {"🗂️", "Разделы"},
            {"🖼️", "Галерея"},
            {"📝", "Моё"},
            {"🫧", "Уют"}
    };

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AppRepository repo;
    private ThemePalette currentTheme;

    // Root & Overlay Layers
    private FrameLayout rootOverlayFrame;
    private AmbientOrbsView ambientOrbs;
    private ConfettiBurstView confettiView;
    private TextView toastTv;
    private Runnable toastHideTask;

    // Header
    private LinearLayout topBar;
    private TextView backBtn;
    private FrameLayout appIconSlot;
    private LinearLayout topTitleRow;
    private TextView topSubTv;
    private TextView quickBreatheBtn;
    private TextView themeBtn;

    // ViewPager & 5 Tabs
    private ViewPager viewPager;
    private HomeTabController homeTab;
    private SectionsTabController sectionsTab;
    private GalleryTabController galleryTab;
    private MineTabController mineTab;
    private CalmTabController calmTab;
    private int currentTabIndex = 0;
    private boolean entranceAnimActive = true;

    // Locked Bottom Dock & Sliding Pill
    private FrameLayout bottomDockWrap;
    private FrameLayout bottomNavBox;
    private View slidingNavPill;
    private TextView[] navIcons = new TextView[5];
    private TextView[] navLabels = new TextView[5];
    private TextView fabBtn;

    // System Insets
    private int statusInsetPx = 0;
    private int navInsetPx = 0;
    private int imeInsetPx = 0;

    // OTA State
    private String pendingApkUrl = "";
    private final Runnable dailyTicker = new Runnable() {
        @Override
        public void run() {
            if (repo != null && repo.checkDailyReset()) {
                notifyWidgetChanged();
                renderAll();
                toast("Прошёл 24-часовой цикл — прогресс дня обновлён");
            } else if (homeTab != null && currentTabIndex == 0) {
                homeTab.render();
            }
            mainHandler.postDelayed(this, 60_000L);
        }
    };

    // Activity Result Launchers
    private ActivityResultLauncher<String[]> photoPickerLauncher;
    private ActivityResultLauncher<String> exportBackupLauncher;
    private ActivityResultLauncher<String[]> importBackupLauncher;
    private ActivityResultLauncher<String> notificationPermLauncher;
    private Runnable pendingNotifRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        repo = new AppRepository(this);
        currentTheme = AppModels.resolveTheme(repo.prefs);
        ReminderReceiver.ensureChannels(this);
        ReminderReceiver.scheduleAllAlarms(this, repo);

        registerActivityLaunchers();
        buildRootUi();
        setupInsets();
        setupBackHandling();

        applyThemeAndRenderAll();

        if (!repo.prefs.onboardingDone) {
            mainHandler.post(() -> ModalManager.showOnboardingOverlay(this, this, () -> {
                if (repo.prefs.welcomeEnabled) ModalManager.showWelcomeOverlay(this, this);
            }));
        } else if (repo.prefs.welcomeEnabled) {
            mainHandler.post(() -> ModalManager.showWelcomeOverlay(this, this));
        }
    }

    private void registerActivityLaunchers() {
        photoPickerLauncher = registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
            if (uris == null || uris.isEmpty()) return;
            toast("Добавляем фото...");
            executor.execute(() -> {
                int added = 0;
                for (Uri uri : uris) {
                    if (repo.importPhotoFromUri(uri) != null) added++;
                }
                final int finalAdded = added;
                mainHandler.post(() -> {
                    renderAll();
                    toast(finalAdded > 0 ? "Добавлено фото: " + finalAdded : "Не удалось загрузить фото");
                });
            });
        });

        exportBackupLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
            if (uri == null) return;
            executor.execute(() -> {
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        os.write(repo.exportBackupJson().getBytes(StandardCharsets.UTF_8));
                        mainHandler.post(() -> toast("Резервная копия сохранена!"));
                    }
                } catch (Exception e) {
                    mainHandler.post(() -> toast("Ошибка сохранения файла"));
                }
            });
        });

        importBackupLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) return;
            executor.execute(() -> {
                try (InputStream is = getContentResolver().openInputStream(uri);
                     ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                    if (is == null) return;
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                    boolean ok = repo.importBackupJson(bos.toString(StandardCharsets.UTF_8.name()));
                    mainHandler.post(() -> {
                        if (ok) {
                            notifyWidgetChanged();
                            renderAll();
                            toast("Данные восстановлены!");
                        } else {
                            toast("Неверный формат резервной копии");
                        }
                    });
                } catch (Exception e) {
                    mainHandler.post(() -> toast("Не удалось прочитать файл"));
                }
            });
        });

        notificationPermLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                if (pendingNotifRunnable != null) {
                    pendingNotifRunnable.run();
                    pendingNotifRunnable = null;
                }
            } else {
                pendingNotifRunnable = null;
                repo.prefs.reminderEnabled = false;
                repo.prefs.middayReminderEnabled = false;
                repo.prefs.eveningReminderEnabled = false;
                repo.savePrefs();
                renderAll();
                toast("Разрешите уведомления в настройках приложения");
            }
        });
    }

    private void buildRootUi() {
        rootOverlayFrame = new FrameLayout(this);

        // 1. Living Ambient Gradient Orbs Layer
        ambientOrbs = new AmbientOrbsView(this);
        rootOverlayFrame.addView(ambientOrbs, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2. Main Vertical Scaffold (Locked Header + Swiping ViewPager + Locked Bottom Dock)
        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);

        // Header
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        int hp = UiKit.dp(this, 14);
        topBar.setPadding(hp, UiKit.dp(this, 10), hp, UiKit.dp(this, 10));

        backBtn = UiKit.makeButton(this, "←", 0, currentTheme.text, currentTheme.border, 12f);
        backBtn.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 6), UiKit.dp(this, 12), UiKit.dp(this, 6));
        backBtn.setVisibility(View.GONE);
        backBtn.setOnClickListener(v -> {
            haptic(v);
            if (sectionsTab.goBackFromDetail()) renderHeaderAndFab();
        });
        topBar.addView(backBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(this, 8), 0));

        appIconSlot = new FrameLayout(this);
        topBar.addView(appIconSlot, UiKit.lpMargin(UiKit.dp(this, 36), UiKit.dp(this, 36), 0, 0, UiKit.dp(this, 10), 0));

        LinearLayout titleMeta = new LinearLayout(this);
        titleMeta.setOrientation(LinearLayout.VERTICAL);
        titleMeta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        topTitleRow = new LinearLayout(this);
        topTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        topTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleMeta.addView(topTitleRow);

        topSubTv = new TextView(this);
        topSubTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        topSubTv.setSingleLine(true);
        titleMeta.addView(topSubTv);
        topBar.addView(titleMeta);

        quickBreatheBtn = UiKit.makeButton(this, "Подышать", currentTheme.secondary, currentTheme.onSecondary, 0, 99f);
        quickBreatheBtn.setOnClickListener(v -> {
            haptic(v);
            goToTab(4);
            calmTab.startBreathingQuick();
        });
        topBar.addView(quickBreatheBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(this, 6), 0, UiKit.dp(this, 6), 0));

        themeBtn = UiKit.makeButton(this, "🎨", currentTheme.cardSolid, currentTheme.text, currentTheme.border, 12f);
        themeBtn.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 6), UiKit.dp(this, 10), UiKit.dp(this, 6));
        themeBtn.setOnClickListener(v -> {
            haptic(v);
            openThemeSheet();
        });
        topBar.addView(themeBtn);
        mainCol.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 5 Tab ViewPager
        homeTab = new HomeTabController(this, this);
        sectionsTab = new SectionsTabController(this, this, this::renderHeaderAndFab);
        galleryTab = new GalleryTabController(this, this);
        mineTab = new MineTabController(this, this);
        calmTab = new CalmTabController(this, this);

        final View[] tabViews = {
                homeTab.getView(),
                sectionsTab.getView(),
                galleryTab.getView(),
                mineTab.getView(),
                calmTab.getView()
        };

        viewPager = new ViewPager(this);
        viewPager.setOverScrollMode(View.OVER_SCROLL_NEVER);
        viewPager.setOffscreenPageLimit(4);
        viewPager.setAdapter(new PagerAdapter() {
            @Override public int getCount() { return tabViews.length; }
            @Override public boolean isViewFromObject(@NonNull View view, @NonNull Object object) { return view == object; }
            @NonNull
            @Override
            public Object instantiateItem(@NonNull ViewGroup container, int position) {
                View v = tabViews[position];
                if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
                container.addView(v, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                return v;
            }
            @Override public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {}
        });

        viewPager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {
                float exactPos = position + positionOffset;
                ambientOrbs.setScrollParallax(exactPos);
                updateSlidingPillPosition(exactPos);
            }

            @Override
            public void onPageSelected(int position) {
                currentTabIndex = position;
                updateNavColors();
                renderHeaderAndFab();
                entranceAnimActive = true;
                if (position == 0) homeTab.render();
                else if (position == 1) sectionsTab.render();
                else if (position == 2) galleryTab.render();
                else if (position == 3) mineTab.render();
                else calmTab.render();
                entranceAnimActive = false;
            }
        });
        mainCol.addView(viewPager, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Locked Liquid Glass Bottom Navigation Dock
        bottomDockWrap = new FrameLayout(this);
        int dp12 = UiKit.dp(this, 12);
        bottomDockWrap.setPadding(dp12, UiKit.dp(this, 4), dp12, dp12);

        bottomNavBox = new FrameLayout(this);
        int dockH = UiKit.dp(this, 64);

        slidingNavPill = new View(this);
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(UiKit.dp(this, 64), UiKit.dp(this, 50));
        pillLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        bottomNavBox.addView(slidingNavPill, pillLp);

        LinearLayout navBtnsRow = new LinearLayout(this);
        navBtnsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);

            TextView ico = new TextView(this);
            ico.setText(NAV_ITEMS[i][0]);
            ico.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
            ico.setGravity(Gravity.CENTER);
            navIcons[i] = ico;
            item.addView(ico);

            TextView lbl = new TextView(this);
            lbl.setText(NAV_ITEMS[i][1]);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            lbl.setSingleLine(true);
            lbl.setGravity(Gravity.CENTER);
            navLabels[i] = lbl;
            item.addView(lbl);

            item.setOnClickListener(v -> {
                haptic(v);
                if (idx == 1 && currentTabIndex == 1 && sectionsTab.activeSectionId != null) {
                    sectionsTab.goBackFromDetail();
                    return;
                }
                goToTab(idx);
            });
            navBtnsRow.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        bottomNavBox.addView(navBtnsRow, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        bottomDockWrap.addView(bottomNavBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dockH));
        mainCol.addView(bottomDockWrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        rootOverlayFrame.addView(mainCol, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Floating Action Button (+)
        fabBtn = new TextView(this);
        fabBtn.setText("+");
        fabBtn.setGravity(Gravity.CENTER);
        fabBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
        fabBtn.setTypeface(null, Typeface.BOLD);
        fabBtn.setElevation(UiKit.dp(this, 8));
        int fabSz = UiKit.dp(this, 56);
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(fabSz, fabSz);
        fabLp.gravity = Gravity.BOTTOM | Gravity.END;
        fabLp.setMargins(0, 0, UiKit.dp(this, 16), UiKit.dp(this, 88));
        fabBtn.setOnClickListener(v -> {
            haptic(v);
            UiKit.bounce(fabBtn);
            if (currentTabIndex == 2) pickPhotos();
            else if (currentTabIndex == 3) mineTab.openNoteSheet(null);
            else if (currentTabIndex == 1 && sectionsTab.activeSectionId != null) {
                openTaskSheet(null, sectionsTab.activeSectionId, "all".equals(sectionsTab.activeSubId) ? "" : sectionsTab.activeSubId);
            } else {
                openTaskSheet(null, "", "");
            }
        });
        rootOverlayFrame.addView(fabBtn, fabLp);

        // Toast Pill
        toastTv = new TextView(this);
        toastTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        toastTv.setTypeface(null, Typeface.BOLD);
        toastTv.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 9), UiKit.dp(this, 16), UiKit.dp(this, 9));
        toastTv.setAlpha(0f);
        toastTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        tlp.setMargins(0, 0, 0, UiKit.dp(this, 92));
        rootOverlayFrame.addView(toastTv, tlp);

        // Non-blocking Confetti burst layer for task/habit/timer completion
        confettiView = new ConfettiBurstView(this);
        rootOverlayFrame.addView(confettiView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootOverlayFrame);
    }

    private void updateSlidingPillPosition(float exactPage) {
        int totalW = bottomNavBox.getWidth();
        if (totalW <= 0) return;
        float itemW = totalW / 5f;
        int pillW = Math.max(UiKit.dp(this, 56), Math.round(itemW * 0.84f));
        ViewGroup.LayoutParams lp = slidingNavPill.getLayoutParams();
        if (lp.width != pillW) {
            lp.width = pillW;
            slidingNavPill.setLayoutParams(lp);
        }
        float centerX = (exactPage + 0.5f) * itemW;
        slidingNavPill.setTranslationX(centerX - pillW * 0.5f);
    }

    private void setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootOverlayFrame, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            statusInsetPx = sys.top;
            navInsetPx = sys.bottom;
            imeInsetPx = ime.bottom;

            int hp = UiKit.dp(this, 14);
            topBar.setPadding(hp, statusInsetPx + UiKit.dp(this, 10), hp, UiKit.dp(this, 10));

            int dp12 = UiKit.dp(this, 12);
            int botPad = Math.max(navInsetPx, imeInsetPx) + dp12;
            if (imeInsetPx > navInsetPx + UiKit.dp(this, 40)) {
                bottomDockWrap.setVisibility(View.GONE);
                fabBtn.setVisibility(View.GONE);
                viewPager.setPadding(0, 0, 0, imeInsetPx);
            } else {
                bottomDockWrap.setVisibility(View.VISIBLE);
                fabBtn.setVisibility(currentTabIndex == 4 ? View.GONE : View.VISIBLE);
                bottomDockWrap.setPadding(dp12, UiKit.dp(this, 4), dp12, navInsetPx + UiKit.dp(this, 10));
                viewPager.setPadding(0, 0, 0, 0);
            }
            updateFabMargin(botPad);
            return insets;
        });
    }

    private void updateFabMargin(int botPad) {
        FrameLayout.LayoutParams fabLp = (FrameLayout.LayoutParams) fabBtn.getLayoutParams();
        fabLp.bottomMargin = UiKit.dp(this, 78) + navInsetPx;
        fabBtn.setLayoutParams(fabLp);

        FrameLayout.LayoutParams tlp = (FrameLayout.LayoutParams) toastTv.getLayoutParams();
        tlp.bottomMargin = UiKit.dp(this, 86) + navInsetPx;
        toastTv.setLayoutParams(tlp);
    }

    private void setupBackHandling() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentTabIndex == 1 && sectionsTab.goBackFromDetail()) {
                    renderHeaderAndFab();
                    return;
                }
                if (currentTabIndex != 0) {
                    goToTab(0);
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private void applyThemeAndRenderAll() {
        currentTheme = AppModels.resolveTheme(repo.prefs);
        boolean glass = repo.prefs.liquidGlass;

        rootOverlayFrame.setBackgroundColor(currentTheme.bg);
        ambientOrbs.setColors(currentTheme.orb1, currentTheme.orb2);
        ambientOrbs.startDrift(animMul());

        WindowInsetsControllerCompat ctrl = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (ctrl != null) {
            ctrl.setAppearanceLightStatusBars(!currentTheme.dark);
            ctrl.setAppearanceLightNavigationBars(!currentTheme.dark);
        }

        // TopBar glass
        topBar.setBackgroundColor(glass ? androidx.core.graphics.ColorUtils.setAlphaComponent(currentTheme.cardSolid, currentTheme.dark ? 204 : 214) : currentTheme.cardSolid);
        backBtn.setTextColor(currentTheme.text);
        backBtn.setBackground(UiKit.makeSolidRoundBg(this, currentTheme.cardSolid, currentTheme.border, 12f, 1f));
        quickBreatheBtn.setTextColor(currentTheme.onSecondary);
        quickBreatheBtn.setBackground(UiKit.makeSolidRoundBg(this, currentTheme.secondary, 0, 99f, 0f));
        themeBtn.setTextColor(currentTheme.text);
        themeBtn.setBackground(UiKit.makeSolidRoundBg(this, currentTheme.cardSolid, currentTheme.border, 12f, 1f));

        // Bottom Dock Liquid Glass Border + Sliding Pill
        bottomNavBox.setBackground(UiKit.makeGlassBg(this, currentTheme, glass, 26f, true));
        slidingNavPill.setBackground(UiKit.makeSolidRoundBg(this, currentTheme.secondary, 0, 20f, 0f));
        bottomNavBox.post(() -> updateSlidingPillPosition(currentTabIndex));

        // FAB & Toast
        fabBtn.setTextColor(currentTheme.onPrimary);
        fabBtn.setBackground(UiKit.makeSolidRoundBg(this, currentTheme.primary, 0, 18f, 0f));
        toastTv.setTextColor(currentTheme.bg);
        toastTv.setBackground(UiKit.makeSolidRoundBg(this, currentTheme.text, 0, 99f, 0f));

        updateNavColors();
        renderHeaderAndFab();
        homeTab.render();
        sectionsTab.render();
        galleryTab.render();
        mineTab.render();
        calmTab.render();
        entranceAnimActive = false;
    }

    private void updateNavColors() {
        for (int i = 0; i < 5; i++) {
            boolean act = i == currentTabIndex;
            navLabels[i].setTextColor(act ? currentTheme.primary : currentTheme.mutedText);
            navLabels[i].setTypeface(null, act ? Typeface.BOLD : Typeface.NORMAL);
            navIcons[i].setAlpha(act ? 1f : 0.72f);
        }
    }

    private void renderHeaderAndFab() {
        appIconSlot.removeAllViews();
        Bitmap customIcon = repo.getAppIconBitmap(UiKit.dp(this, 36));
        appIconSlot.addView(UiKit.makeAppIconView(this, customIcon, currentTheme, 36));

        topTitleRow.removeAllViews();
        backBtn.setVisibility(View.GONE);
        fabBtn.setVisibility(currentTabIndex == 4 ? View.GONE : View.VISIBLE);

        if (currentTabIndex == 0) {
            addHeaderTitle("Главная", null);
            topSubTv.setText("Привычки, состояние и фокус");
        } else if (currentTabIndex == 1) {
            Section activeSec = sectionsTab.getActiveSection();
            if (activeSec != null) {
                backBtn.setVisibility(View.VISIBLE);
                addHeaderTitle(activeSec.name, activeSec.icon);
                topSubTv.setText("Подразделы и задачи");
            } else {
                addHeaderTitle("Разделы", null);
                topSubTv.setText("Vanilla Land, ЕГЭ и ваши категории");
            }
        } else if (currentTabIndex == 2) {
            addHeaderTitle("Мини-галерея", null);
            topSubTv.setText("Фото: " + repo.photos.size());
        } else if (currentTabIndex == 3) {
            addHeaderTitle("Моё", null);
            topSubTv.setText("Заметки и выгрузка мыслей");
        } else {
            addHeaderTitle("Уют и спокойствие", null);
            topSubTv.setText("Vanilla · by TheBestLol2");
        }
        topSubTv.setTextColor(currentTheme.mutedText);
    }

    private void addHeaderTitle(String text, String sectionIcon) {
        if ("vl-logo".equals(sectionIcon)) {
            View ico = UiKit.makeSectionIconView(this, "vl-logo", currentTheme, 22);
            topTitleRow.addView(ico, UiKit.lpMargin(UiKit.dp(this, 22), UiKit.dp(this, 22), 0, 0, UiKit.dp(this, 6), 0));
        } else if (sectionIcon != null && !sectionIcon.isEmpty()) {
            text = sectionIcon + " " + text;
        }
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(currentTheme.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        topTitleRow.addView(tv);
    }

    // --- AppHost Implementation ---
    @Override public AppRepository repo() { return repo; }
    @Override public ThemePalette theme() { return currentTheme; }
    @Override public boolean isGlass() { return repo.prefs.liquidGlass; }
    @Override public float animMul() { return repo.prefs.animMultiplier(); }
    @Override public boolean isEntranceAnimActive() { return entranceAnimActive; }

    @Override
    public void toast(String msg) {
        mainHandler.post(() -> {
            toastTv.setText(msg);
            toastTv.setVisibility(View.VISIBLE);
            toastTv.animate().cancel();
            toastTv.setAlpha(0f);
            toastTv.setTranslationY(UiKit.dp(this, 12));
            toastTv.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
            if (toastHideTask != null) mainHandler.removeCallbacks(toastHideTask);
            toastHideTask = () -> toastTv.animate().alpha(0f).translationY(UiKit.dp(this, 10)).setDuration(200)
                    .withEndAction(() -> toastTv.setVisibility(View.GONE)).start();
            mainHandler.postDelayed(toastHideTask, 2300);
        });
    }

    @Override
    public void haptic(View v) {
        UiKit.haptic(v, repo.prefs.hapticsEnabled);
    }

    @Override
    public void burstAt(View anchor) {
        if (anchor == null || confettiView == null) return;
        int[] locA = new int[2];
        int[] locR = new int[2];
        anchor.getLocationInWindow(locA);
        confettiView.getLocationInWindow(locR);
        float cx = locA[0] - locR[0] + anchor.getWidth() * 0.5f;
        float cy = locA[1] - locR[1] + anchor.getHeight() * 0.5f;
        confettiView.burst(cx, cy, currentTheme.primary, currentTheme.orb2);
    }

    @Override public void renderAll() { applyThemeAndRenderAll(); }
    @Override public void goToTab(int tabIndex) { viewPager.setCurrentItem(tabIndex, true); }
    @Override public void openTaskSheet(TaskItem existing, String secId, String subId) { ModalManager.showTaskSheet(this, this, existing, secId, subId); }
    @Override public void openSectionSheet(String sectionId) { ModalManager.showSectionSheet(this, this, sectionId); }
    @Override public void openThemeSheet() { ModalManager.showThemeSheet(this, this); }
    @Override public void openWelcomeSheet() { ModalManager.showWelcomeSheet(this, this); }
    @Override public void showWelcomeOverlay(boolean force) { ModalManager.showWelcomeOverlay(this, this); }
    @Override public void showOnboardingOverlay() { ModalManager.showOnboardingOverlay(this, this, null); }
    @Override public void pickPhotos() { photoPickerLauncher.launch(new String[]{"image/*"}); }
    @Override public void openPhotoLightbox(PhotoItem photo) { ModalManager.showPhotoLightbox(this, this, photo); }

    @Override
    public void startFocusTimer(int minutes, String label) {
        goToTab(4);
        calmTab.startFocusTimerPreset(minutes, label);
        toast("Таймер запущен: " + minutes + " мин");
    }

    @Override
    public void exportBackup() {
        exportBackupLauncher.launch("Vanilla-backup.json");
    }

    @Override
    public void importBackup() {
        importBackupLauncher.launch(new String[]{"application/json", "text/plain", "*/*"});
    }

    private void runWithNotificationPerm(Runnable action) {
        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingNotifRunnable = action;
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        action.run();
    }

    @Override
    public void syncNotificationsAndAlarms() {
        runWithNotificationPerm(() -> {
            ReminderReceiver.ensureChannels(this);
            ReminderReceiver.scheduleAllAlarms(this, repo);
            boolean anyOn = repo.prefs.reminderEnabled || repo.prefs.middayReminderEnabled || repo.prefs.eveningReminderEnabled;
            toast(anyOn ? "Уведомления обновлены" : "Ежедневные уведомления выкл.");
        });
    }

    @Override
    public void scheduleTaskReminder(TaskItem task) {
        if (task == null) return;
        if (task.remindAt <= System.currentTimeMillis()) {
            ReminderReceiver.cancelTaskAlarm(this, task.id);
            return;
        }
        runWithNotificationPerm(() -> {
            ReminderReceiver.ensureChannels(this);
            ReminderReceiver.scheduleTaskAlarm(this, task);
            String when = new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(new Date(task.remindAt));
            toast("Напоминание: " + when);
        });
    }

    @Override
    public void sendTestNotification() {
        runWithNotificationPerm(() -> {
            ReminderReceiver.showInstantNotification(
                    this,
                    "Vanilla · Уведомления работают! 🦊",
                    "Напоминания о задачах, привычках и таймере будут приходить прямо сюда.",
                    false
            );
            toast("Тестовое уведомление отправлено");
        });
    }

    @Override
    public void notifyWidgetChanged() {
        CalmWidgetProvider.updateAll(this);
    }

    @Override
    public void checkOta(String manifestUrl) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(manifestUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("User-Agent", "Vanilla-Native/4.1");

                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) throw new Exception("HTTP " + code);

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject raw = new JSONObject(sb.toString());
                String remoteVer = "";
                int remoteCode = 0;
                String apkUrl = "";
                boolean isGh = false;

                if (raw.has("tag_name") && raw.has("assets")) {
                    isGh = true;
                    String tag = raw.optString("tag_name", "").replaceAll("^[^0-9]*", "");
                    remoteVer = tag.isEmpty() ? raw.optString("tag_name", "new") : tag;
                    JSONArray assets = raw.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            String u = assets.getJSONObject(i).optString("browser_download_url", "");
                            if (u.endsWith(".apk")) { apkUrl = u; break; }
                        }
                    }
                } else {
                    remoteVer = raw.optString("versionName", "1.0");
                    remoteCode = raw.optInt("versionCode", 0);
                    apkUrl = raw.optString("apkUrl", "");
                }

                PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
                long localCode = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
                String localVer = info.versionName;

                boolean newer = isGh
                        ? AppRepository.compareSemver(remoteVer, localVer) > 0
                        : ((remoteCode > localCode) || AppRepository.compareSemver(remoteVer, localVer) > 0);

                final String finalVer = remoteVer;
                final String finalApk = apkUrl;
                mainHandler.post(() -> {
                    if (!newer) {
                        pendingApkUrl = "";
                        calmTab.updateOtaStatus("У вас актуальная версия v" + localVer, false, false, null);
                    } else {
                        pendingApkUrl = finalApk;
                        boolean canInstall = !finalApk.isEmpty();
                        calmTab.updateOtaStatus(
                                canInstall ? "Доступно обновление v" + finalVer + "!" : "Версия v" + finalVer + " найдена, но .apk отсутствует.",
                                canInstall,
                                false,
                                "Скачать и установить v" + finalVer
                        );
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> calmTab.updateOtaStatus("Ошибка проверки: " + e.getMessage(), false, false, null));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    @Override
    public void installPendingOta() {
        if (pendingApkUrl == null || pendingApkUrl.isEmpty()) return;
        final String targetUrl = pendingApkUrl;
        calmTab.updateOtaStatus("Скачиваем обновление...", true, true, "Загрузка 0%...");

        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                File dir = new File(getCacheDir(), "ota");
                if (!dir.exists()) dir.mkdirs();
                File outApk = new File(dir, "update.apk");

                URL url = new URL(targetUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("User-Agent", "Vanilla-Native/4.1");

                int total = conn.getContentLength();
                InputStream in = conn.getInputStream();
                FileOutputStream fos = new FileOutputStream(outApk);
                byte[] buf = new byte[8192];
                long readSum = 0;
                int n;
                int lastPct = -1;
                while ((n = in.read(buf)) != -1) {
                    fos.write(buf, 0, n);
                    readSum += n;
                    if (total > 0) {
                        int pct = (int) ((readSum * 100) / total);
                        if (pct != lastPct) {
                            lastPct = pct;
                            final int fp = pct;
                            mainHandler.post(() -> calmTab.updateOtaStatus("Скачивание APK...", true, true, "Загрузка " + fp + "%..."));
                        }
                    }
                }
                fos.flush();
                fos.close();
                in.close();

                mainHandler.post(() -> {
                    calmTab.updateOtaStatus("Готово к установке", true, false, "Установить обновление");
                    Uri apkUri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".fileprovider", outApk);
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                });
            } catch (Exception e) {
                mainHandler.post(() -> calmTab.updateOtaStatus("Ошибка загрузки: " + e.getMessage(), true, false, "Повторить загрузку"));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (repo != null && repo.checkDailyReset()) {
            notifyWidgetChanged();
            renderAll();
            toast("Новый день — прогресс дня сброшен!");
        }
        mainHandler.removeCallbacks(dailyTicker);
        mainHandler.postDelayed(dailyTicker, 60_000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        mainHandler.removeCallbacks(dailyTicker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacks(dailyTicker);
        calmTab.releaseTimers();
        executor.shutdownNow();
    }
}
