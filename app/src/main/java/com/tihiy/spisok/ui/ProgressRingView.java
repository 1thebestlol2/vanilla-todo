package com.tihiy.spisok.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class ProgressRingView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private float progress = 0f;
    private String label = "0/0";
    private ValueAnimator anim;

    public ProgressRingView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(6f * d);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeWidth(6f * d);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(12.5f * d);
        textPaint.setFakeBoldText(true);
    }

    public void setColors(int trackColor, int fillColor, int textColor) {
        trackPaint.setColor(trackColor);
        fillPaint.setColor(fillColor);
        textPaint.setColor(textColor);
        invalidate();
    }

    public void setProgressAnimated(float target, String newLabel, float speedMul) {
        this.label = newLabel;
        float clamped = Math.max(0f, Math.min(1f, target));
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(progress, clamped);
        anim.setDuration((long) (550 * speedMul));
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = trackPaint.getStrokeWidth() * 0.7f;
        oval.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawOval(oval, trackPaint);
        canvas.drawArc(oval, -90f, 360f * progress, false, fillPaint);

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float cy = getHeight() * 0.5f - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(label, getWidth() * 0.5f, cy, textPaint);
    }
}
