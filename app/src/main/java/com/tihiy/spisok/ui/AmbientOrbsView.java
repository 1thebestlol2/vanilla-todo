package com.tihiy.spisok.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.core.graphics.ColorUtils;

public class AmbientOrbsView extends View {
    private final Paint paint1 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint2 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint3 = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int color1 = Color.parseColor("#3B785F");
    private int color2 = Color.parseColor("#82B496");
    private float phase = 0f;
    private float scrollParallax = 0f;
    private ValueAnimator driftAnim;

    public AmbientOrbsView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        startDrift(1.0f);
    }

    public void setColors(int c1, int c2) {
        this.color1 = c1;
        this.color2 = c2;
        invalidate();
    }

    public void setScrollParallax(float offsetPages) {
        this.scrollParallax = offsetPages;
        invalidate();
    }

    public void startDrift(float speedMul) {
        if (driftAnim != null) driftAnim.cancel();
        driftAnim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
        driftAnim.setDuration((long) (18000 * Math.max(0.5f, speedMul)));
        driftAnim.setRepeatCount(ValueAnimator.INFINITE);
        driftAnim.setInterpolator(new LinearInterpolator());
        driftAnim.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
        driftAnim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (driftAnim != null) driftAnim.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float shiftX = (scrollParallax - 1.5f) * w * 0.06f;

        float x1 = w * 0.16f + (float) Math.sin(phase) * (w * 0.09f) - shiftX;
        float y1 = h * 0.14f + (float) Math.cos(phase * 0.8f) * (h * 0.05f);
        float r1 = Math.max(w, h) * 0.44f;
        paint1.setShader(new RadialGradient(x1, y1, r1,
                ColorUtils.setAlphaComponent(color1, 92),
                ColorUtils.setAlphaComponent(color1, 0),
                Shader.TileMode.CLAMP));
        canvas.drawCircle(x1, y1, r1, paint1);

        float x2 = w * 0.86f + (float) Math.cos(phase * 1.1f) * (w * 0.09f) - shiftX * 1.3f;
        float y2 = h * 0.78f + (float) Math.sin(phase * 0.9f) * (h * 0.06f);
        float r2 = Math.max(w, h) * 0.46f;
        paint2.setShader(new RadialGradient(x2, y2, r2,
                ColorUtils.setAlphaComponent(color2, 86),
                ColorUtils.setAlphaComponent(color2, 0),
                Shader.TileMode.CLAMP));
        canvas.drawCircle(x2, y2, r2, paint2);

        float x3 = w * 0.52f + (float) Math.sin(phase * 1.4f + 1.2f) * (w * 0.11f);
        float y3 = h * 0.46f + (float) Math.cos(phase * 0.7f + 0.5f) * (h * 0.08f);
        float r3 = Math.max(w, h) * 0.34f;
        int mix = ColorUtils.blendARGB(color1, color2, 0.5f);
        paint3.setShader(new RadialGradient(x3, y3, r3,
                ColorUtils.setAlphaComponent(mix, 46),
                ColorUtils.setAlphaComponent(mix, 0),
                Shader.TileMode.CLAMP));
        canvas.drawCircle(x3, y3, r3, paint3);
    }
}
