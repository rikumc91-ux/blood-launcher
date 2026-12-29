package com.bloodlauncher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/** Obsidian backdrop with a soft crimson glow and slowly rising embers. */
final class EmberView extends View {
    private static final int COUNT = 42;
    private final Paint glow = new Paint();
    private final Paint ember = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[COUNT], y = new float[COUNT];
    private final float[] size = new float[COUNT], speed = new float[COUNT];
    private long last;

    EmberView(Context context) {
        super(context);
        Random random = new Random(7);
        for (int i = 0; i < COUNT; i++) {
            x[i] = random.nextFloat();
            y[i] = random.nextFloat();
            size[i] = 0.8f + random.nextFloat() * 2.2f;
            speed[i] = 0.012f + random.nextFloat() * 0.03f;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w > 0 && h > 0) {
            glow.setShader(new RadialGradient(w * 0.2f, h * 1.05f, w * 0.65f,
                    Color.argb(95, 220, 20, 60), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        canvas.drawColor(Color.rgb(9, 9, 11));
        canvas.drawRect(0, 0, w, h, glow);

        boolean animate = ValueAnimator.areAnimatorsEnabled();
        long now = SystemClock.uptimeMillis();
        float seconds = last == 0 ? 0 : Math.min((now - last) / 1000f, 0.05f);
        last = now;

        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < COUNT; i++) {
            if (animate) {
                y[i] -= speed[i] * seconds;
                if (y[i] < 0) y[i] += 1;
            }
            ember.setColor(Color.argb((int) (30 + 120 * y[i]), 220, 20, 60));
            canvas.drawCircle(x[i] * w, y[i] * h, size[i] * density, ember);
        }
        if (animate) postInvalidateOnAnimation();
    }
}
