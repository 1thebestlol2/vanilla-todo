package com.tihiy.spisok.ui.tabs;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tihiy.spisok.data.AppRepository;
import com.tihiy.spisok.model.AppModels.PhotoItem;
import com.tihiy.spisok.model.AppModels.ThemePalette;
import com.tihiy.spisok.ui.AppHost;
import com.tihiy.spisok.ui.UiKit;

import java.io.File;

public class GalleryTabController {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView rootScroll;
    private final LinearLayout contentCol;
    private final LruCache<String, Bitmap> thumbCache = new LruCache<>((int) Math.min(24 * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8));

    public GalleryTabController(Context ctx, AppHost host) {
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

        LinearLayout hdrCard = UiKit.makeCard(ctx, th, glass, 14f);
        LinearLayout hRow = new LinearLayout(ctx);
        hRow.setOrientation(LinearLayout.HORIZONTAL);
        hRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout hMeta = new LinearLayout(ctx);
        hMeta.setOrientation(LinearLayout.VERTICAL);
        hMeta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hTitle = new TextView(ctx);
        hTitle.setText("Мини-галерея");
        hTitle.setTextColor(th.text);
        hTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        hTitle.setTypeface(null, Typeface.BOLD);
        hMeta.addView(hTitle);

        TextView hSub = new TextView(ctx);
        hSub.setText("Все фото целиком · свайп при входе и иконка");
        hSub.setTextColor(th.mutedText);
        hSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        hMeta.addView(hSub);
        hRow.addView(hMeta);

        TextView addBtn = UiKit.makeButton(ctx, "+ Фото", th.primary, th.onPrimary, 0, 12f);
        addBtn.setOnClickListener(v -> host.pickPhotos());
        hRow.addView(addBtn, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 8), 0, 0, 0));
        hdrCard.addView(hRow);
        contentCol.addView(hdrCard, UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 12)));

        if (repo.photos.isEmpty()) {
            LinearLayout emp = UiKit.makeCard(ctx, th, glass, 24f);
            TextView et = new TextView(ctx);
            et.setText("Пока нет фото.\nНажмите «+ Фото», чтобы добавить снимки или обои.");
            et.setTextColor(th.mutedText);
            et.setGravity(Gravity.CENTER);
            emp.addView(et);
            contentCol.addView(emp);
            return;
        }

        // True 2-column Masonry preserving 100% of every photo's natural aspect ratio
        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int colWidthPx = Math.max(180, (screenW - UiKit.dp(ctx, 44)) / 2);

        LinearLayout masonryRow = new LinearLayout(ctx);
        masonryRow.setOrientation(LinearLayout.HORIZONTAL);
        masonryRow.setBaselineAligned(false);

        LinearLayout leftCol = new LinearLayout(ctx);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout rightCol = new LinearLayout(ctx);
        rightCol.setOrientation(LinearLayout.VERTICAL);

        masonryRow.addView(leftCol, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 5), 0));
        ((LinearLayout.LayoutParams) leftCol.getLayoutParams()).weight = 1f;
        masonryRow.addView(rightCol, UiKit.lpMargin(0, ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(ctx, 5), 0, 0, 0));
        ((LinearLayout.LayoutParams) rightCol.getLayoutParams()).weight = 1f;

        float leftEstH = 0f;
        float rightEstH = 0f;
        int idx = 0;

        for (PhotoItem photo : repo.photos) {
            String cacheKey = photo.id + "_" + colWidthPx;
            Bitmap bmp = thumbCache.get(cacheKey);
            if (bmp == null) {
                File f = repo.getPhotoFile(photo);
                bmp = decodeForWidth(f.getAbsolutePath(), colWidthPx);
                if (bmp != null) thumbCache.put(cacheKey, bmp);
            }

            int realW = (bmp != null && bmp.getWidth() > 0) ? bmp.getWidth() : Math.max(1, photo.width);
            int realH = (bmp != null && bmp.getHeight() > 0) ? bmp.getHeight() : Math.max(1, photo.height);
            float ratio = (float) realH / realW;

            boolean isAppIcon = photo.id.equals(repo.prefs.appIconPhotoId);
            LinearLayout tile = new LinearLayout(ctx);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setBackground(UiKit.makeGlassBg(ctx, th, glass, 18f, isAppIcon));
            int pad = UiKit.dp(ctx, 4);
            tile.setPadding(pad, pad, pad, pad);

            FitAspectImageView iv = new FitAspectImageView(ctx, realW, realH);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setAdjustViewBounds(true);
            UiKit.clipRounded(iv, 14f);
            if (bmp != null) iv.setImageBitmap(bmp);
            tile.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            boolean hasCap = photo.caption != null && !photo.caption.trim().isEmpty();
            if (isAppIcon || hasCap) {
                LinearLayout footer = new LinearLayout(ctx);
                footer.setOrientation(LinearLayout.HORIZONTAL);
                footer.setGravity(Gravity.CENTER_VERTICAL);
                footer.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 4));

                if (isAppIcon) {
                    TextView badge = new TextView(ctx);
                    badge.setText("🦊 Иконка");
                    badge.setTextColor(th.onPrimary);
                    badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    badge.setTypeface(null, Typeface.BOLD);
                    badge.setSingleLine(true);
                    badge.setBackground(UiKit.makeSolidRoundBg(ctx, th.primary, 0, 99f, 0f));
                    badge.setPadding(UiKit.dp(ctx, 7), UiKit.dp(ctx, 2), UiKit.dp(ctx, 7), UiKit.dp(ctx, 2));
                    footer.addView(badge, UiKit.lpMargin(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, UiKit.dp(ctx, 6), 0));
                }

                if (hasCap) {
                    TextView cap = new TextView(ctx);
                    cap.setText(photo.caption.trim());
                    cap.setTextColor(th.text);
                    cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    cap.setMaxLines(2);
                    footer.addView(cap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                }
                tile.addView(footer);
            }

            tile.setOnClickListener(v -> host.openPhotoLightbox(photo));
            if (host.isEntranceAnimActive()) UiKit.animateEnter(tile, idx, host.animMul());
            idx++;

            float estH = (colWidthPx * ratio) + (isAppIcon || hasCap ? UiKit.dp(ctx, 28) : 0) + UiKit.dp(ctx, 10);
            LinearLayout.LayoutParams tlp = UiKit.lpMargin(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, UiKit.dp(ctx, 10));
            if (leftEstH <= rightEstH) {
                leftCol.addView(tile, tlp);
                leftEstH += estH;
            } else {
                rightCol.addView(tile, tlp);
                rightEstH += estH;
            }
        }

        contentCol.addView(masonryRow);
        rootScroll.post(() -> rootScroll.setScrollY(prevScrollY));
    }

    private static Bitmap decodeForWidth(String path, int reqW) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int sample = 1;
            while ((opts.outWidth / (sample * 2)) >= reqW) {
                sample *= 2;
            }
            BitmapFactory.Options finalOpts = new BitmapFactory.Options();
            finalOpts.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, finalOpts);
        } catch (Exception e) {
            return null;
        }
    }

    private static class FitAspectImageView extends androidx.appcompat.widget.AppCompatImageView {
        private final int imgW;
        private final int imgH;

        FitAspectImageView(Context ctx, int imgW, int imgH) {
            super(ctx);
            this.imgW = Math.max(1, imgW);
            this.imgH = Math.max(1, imgH);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            if (w <= 0) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                return;
            }
            int h = Math.max(1, Math.round((float) w * imgH / imgW));
            setMeasuredDimension(w, h);
        }
    }
}
