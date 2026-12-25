package com.tihiy.spisok.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.core.graphics.ColorUtils;

public class BreathingOrbView extends View {
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int primaryColor = Color.parseColor("#3B785F");
    private int secondaryColor = Color.parseColor("#303B785F");
    private float currentScale = 0.62f;
    private String centerText = "Готово";
    private ValueAnimator breathAnim;

    public BreathingOrbView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(2f * d);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(14f * d);
        textPaint.setFakeBoldText(true);
    }

    public void setThemeColors(int primary, int secondary, int border) {
        this.primaryColor = primary;
        this.secondaryColor = secondary;
        ringPaint.setColor(border);
        textPaint.setColor(primary);
        invalidate();
    }

    public void animatePhase(float targetScale, long durationMs, String label) {
        this.centerText = label;
        if (breathAnim != null) breathAnim.cancel();
        breathAnim = ValueAnimator.ofFloat(currentScale, targetScale);
        breathAnim.setDuration(Math.max(120L, durationMs));
        breathAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        breathAnim.addUpdateListener(a -> {
            currentScale = (float) a.getAnimatedValue();
            invalidate();
        });
        breathAnim.start();
    }

    public void resetIdle() {
        animatePhase(0.62f, 450, "Готово");
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float maxR = Math.min(cx, cy) * 0.92f;
        if (maxR <= 2f) return;

        // Dashed/soft outer guide circle
        canvas.drawCircle(cx, cy, maxR, ringPaint);

        float r = maxR * currentScale;
        float haloR = r * 1.38f;
        haloPaint.setShader(new RadialGradient(
                cx, cy, haloR,
                ColorUtils.setAlphaComponent(primaryColor, 78),
                ColorUtils.setAlphaComponent(primaryColor, 0),
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(cx, cy, haloR, haloPaint);

        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setColor(secondaryColor);
        canvas.drawCircle(cx, cy, r, corePaint);

        corePaint.setStyle(Paint.Style.STROKE);
        corePaint.setStrokeWidth(2.4f * getResources().getDisplayMetrics().density);
        corePaint.setColor(primaryColor);
        canvas.drawCircle(cx, cy, r, corePaint);

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(centerText, cx, cy - (fm.ascent + fm.descent) * 0.5f, textPaint);
    }
}
