package com.tihiy.spisok.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import com.tihiy.spisok.R;
import com.tihiy.spisok.model.AppModels.ThemePalette;

public final class UiKit {
    private UiKit() {}

    public static int dp(Context ctx, float dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable makeGlassBg(Context ctx, ThemePalette th, boolean liquidGlass, float radiusDp, boolean accentStroke) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (liquidGlass) {
            int top = ColorUtils.blendARGB(th.card, Color.WHITE, th.dark ? 0.08f : 0.24f);
            int bot = ColorUtils.setAlphaComponent(th.cardSolid, th.dark ? 198 : 210);
            gd.setColors(new int[]{top, bot});
            gd.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        } else {
            gd.setColor(th.cardSolid);
        }
        int strokeColor = accentStroke ? th.accentBorder : th.border;
        gd.setStroke(dp(ctx, accentStroke ? 1.4f : 1f), strokeColor);
        return gd;
    }

    public static GradientDrawable makeSolidRoundBg(Context ctx, int fillColor, int strokeColor, float radiusDp, float strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(fillColor);
        if (strokeDp > 0f && strokeColor != 0) {
            gd.setStroke(dp(ctx, strokeDp), strokeColor);
        }
        return gd;
    }

    public static GradientDrawable makeSheetTopBg(Context ctx, ThemePalette th, boolean liquidGlass) {
        GradientDrawable gd = new GradientDrawable();
        float r = dp(ctx, 26);
        gd.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        gd.setColor(liquidGlass ? ColorUtils.setAlphaComponent(th.cardSolid, 242) : th.cardSolid);
        gd.setStroke(dp(ctx, 1f), th.border);
        return gd;
    }

    public static ScrollView makeCleanScroll(Context ctx) {
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setHorizontalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setFillViewport(true);
        return sv;
    }

    public static HorizontalScrollView makeCleanHScroll(Context ctx) {
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setVerticalScrollBarEnabled(false);
        hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        return hsv;
    }

    public static LinearLayout makeCard(Context ctx, ThemePalette th, boolean glass, float padDp) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(makeGlassBg(ctx, th, glass, 20f, false));
        int p = dp(ctx, padDp);
        card.setPadding(p, p, p, p);
        return card;
    }

    public static TextView makeButton(Context ctx, String label, int bgColor, int textColor, int borderColor, float radiusDp) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setSingleLine(true);
        btn.setEllipsize(TextUtils.TruncateAt.END);
        btn.setMinHeight(dp(ctx, 36));
        btn.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
        btn.setBackground(makeSolidRoundBg(ctx, bgColor, borderColor, radiusDp, borderColor != 0 ? 1f : 0f));
        btn.setClickable(true);
        btn.setFocusable(true);
        return btn;
    }

    public static TextView makeChip(Context ctx, String label, ThemePalette th, boolean active) {
        int bg = active ? th.primary : th.cardSolid;
        int fg = active ? th.onPrimary : th.mutedText;
        int stroke = active ? th.primary : th.border;
        TextView chip = makeButton(ctx, label, bg, fg, stroke, 99f);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        chip.setMinHeight(dp(ctx, 34));
        chip.setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7));
        return chip;
    }

    public static EditText makeInput(Context ctx, ThemePalette th, String hint, String value, int maxLines) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(value);
        et.setTextColor(th.text);
        et.setHintTextColor(th.mutedText);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        et.setBackground(makeSolidRoundBg(ctx, th.bg, th.border, 14f, 1f));
        et.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        if (maxLines == 1) {
            et.setSingleLine(true);
        } else {
            et.setSingleLine(false);
            et.setMinLines(Math.min(2, maxLines));
            et.setMaxLines(maxLines);
            et.setGravity(Gravity.TOP | Gravity.START);
        }
        return et;
    }

    public static View makeSectionIconView(Context ctx, String icon, ThemePalette th, int sizeDp) {
        int sz = dp(ctx, sizeDp);
        if ("vl-logo".equals(icon)) {
            ImageView iv = new ImageView(ctx);
            iv.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
            iv.setImageResource(R.drawable.vl_logo);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = dp(ctx, Math.max(2, sizeDp * 0.1f));
            iv.setPadding(pad, pad, pad, pad);
            if (!th.dark) {
                ColorFilter cf = new PorterDuffColorFilter(Color.parseColor("#18221D"), PorterDuff.Mode.SRC_IN);
                iv.setColorFilter(cf);
            } else {
                iv.clearColorFilter();
            }
            return iv;
        }
        TextView tv = new TextView(ctx);
        tv.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        tv.setText(icon != null && !icon.isEmpty() ? icon : "📁");
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeDp * 0.45f);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(makeSolidRoundBg(ctx, th.secondary, 0, 12f, 0f));
        return tv;
    }

    public static void clipRounded(View view, float radiusDp) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(v.getContext(), radiusDp));
            }
        });
        view.setClipToOutline(true);
    }

    public static void animateEnter(View v, int index, float speedMul) {
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 14));
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(Math.min(index * 28L, 210L))
                .setDuration((long) (340 * speedMul))
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    public static void bounce(View v) {
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        v.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(260)
                .setInterpolator(new OvershootInterpolator(2.0f))
                .start();
    }

    public static void haptic(View v, boolean enabled) {
        if (enabled && v != null) {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpMargin(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    public static Dialog showGlassBottomSheet(Context ctx, ThemePalette th, boolean liquidGlass, float speedMul, View innerContent) {
        Dialog dialog = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            if (Build.VERSION.SDK_INT >= 31 && liquidGlass) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    w.getAttributes().setBlurBehindRadius(22);
                } catch (Exception ignored) {}
            }
        }

        FrameLayout backdrop = new FrameLayout(ctx);
        backdrop.setBackgroundColor(Color.argb(120, 0, 0, 0));

        LinearLayout sheetContainer = new LinearLayout(ctx);
        sheetContainer.setOrientation(LinearLayout.VERTICAL);
        sheetContainer.setBackground(makeSheetTopBg(ctx, th, liquidGlass));
        sheetContainer.setClickable(true);

        // Drag handle pill
        View handle = new View(ctx);
        handle.setBackground(makeSolidRoundBg(ctx, th.border, 0, 99f, 0f));
        LinearLayout.LayoutParams hlp = lpMargin(dp(ctx, 40), dp(ctx, 4), 0, dp(ctx, 10), 0, dp(ctx, 6));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        sheetContainer.addView(handle, hlp);

        ScrollView sv = makeCleanScroll(ctx);
        sv.addView(innerContent);
        sheetContainer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.BOTTOM;
        backdrop.addView(sheetContainer, slp);

        backdrop.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(backdrop);
        dialog.show();

        sheetContainer.setTranslationY(dp(ctx, 180));
        sheetContainer.setAlpha(0f);
        sheetContainer.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration((long) (290 * speedMul))
                .setInterpolator(new DecelerateInterpolator(1.7f))
                .start();

        return dialog;
    }

    public static FrameLayout makeAppIconView(Context ctx, Bitmap customIcon, ThemePalette th, int sizeDp) {
        int sz = dp(ctx, sizeDp);
        FrameLayout box = new FrameLayout(ctx);
        box.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        box.setBackground(makeSolidRoundBg(ctx, th.secondary, th.border, 12f, 1f));
        if (customIcon != null) {
            ImageView iv = new ImageView(ctx);
            iv.setImageBitmap(customIcon);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            clipRounded(iv, 11f);
            box.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView tv = new TextView(ctx);
            tv.setText("🦊");
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeDp * 0.48f);
            tv.setGravity(Gravity.CENTER);
            box.addView(tv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return box;
    }
}
