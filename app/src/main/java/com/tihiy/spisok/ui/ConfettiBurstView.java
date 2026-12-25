package com.tihiy.spisok.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class ConfettiBurstView extends View {
    private static class Spark {
        float x, y, vx, vy, size;
        int color;
        long startMs, durationMs;
    }

    private final List<Spark> sparks = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();

    public ConfettiBurstView(Context context) {
        super(context);
    }

    public void burst(float cx, float cy, int color1, int color2) {
        long now = SystemClock.uptimeMillis();
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 16; i++) {
            Spark s = new Spark();
            double angle = (Math.PI * 2.0 * i / 16.0) + (rnd.nextFloat() - 0.5f) * 0.3f;
            float speed = (1.6f + rnd.nextFloat() * 2.2f) * d;
            s.x = cx;
            s.y = cy;
            s.vx = (float) (Math.cos(angle) * speed);
            s.vy = (float) (Math.sin(angle) * speed) - 1.2f * d;
            s.size = (2.5f + rnd.nextFloat() * 2.8f) * d;
            s.color = (i % 2 == 0) ? color1 : ColorUtils.blendARGB(color1, color2, 0.65f);
            s.startMs = now;
            s.durationMs = 680 + rnd.nextInt(260);
            sparks.add(s);
        }
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (sparks.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        float d = getResources().getDisplayMetrics().density;
        Iterator<Spark> it = sparks.iterator();
        while (it.hasNext()) {
            Spark s = it.next();
            float t = (float) (now - s.startMs) / s.durationMs;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float x = s.x + s.vx * (t * 28f);
            float y = s.y + s.vy * (t * 28f) + (28f * d * t * t);
            paint.setColor(ColorUtils.setAlphaComponent(s.color, (int) (220 * (1f - t))));
            canvas.drawCircle(x, y, s.size * (1f - 0.4f * t), paint);
        }
        if (!sparks.isEmpty()) postInvalidateOnAnimation();
    }
}
