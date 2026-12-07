package com.pixelpal.focus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

public class FloatingPetService extends Service {
    private static final String CHANNEL = "pixelpal_companion";
    private WindowManager wm;
    private View bubble;
    private WindowManager.LayoutParams params;
    private PixelFoxView fox;
    private final Handler handler = new Handler();
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (fox != null) {
                SharedPreferences p = getSharedPreferences("pixelpal_session", MODE_PRIVATE);
                String mode = p.getString("mode", "Pronto");
                if (mode.equalsIgnoreCase("Pausa") || mode.equalsIgnoreCase("Pausado")) {
                    fox.setEmotion("pausa");
                } else if (mode.equalsIgnoreCase("Foco") || mode.equalsIgnoreCase("Em andamento")) {
                    fox.setEmotion("foco");
                } else if (mode.equalsIgnoreCase("Concluído") || mode.equalsIgnoreCase("Concluido")) {
                    fox.setEmotion("animado");
                } else {
                    fox.setEmotion("feliz");
                }
            }
            handler.postDelayed(this, 700);
        }
    };
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(Color.TRANSPARENT);
        fox = new PixelFoxView(this);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(142, 142, Gravity.CENTER);
        box.addView(fox, fp);

        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(148, 148, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END; params.x = 12; params.y = 180;
        fox.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            int ox, oy;
            boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX(); sy = e.getRawY();
                        ox = params.x; oy = params.y; moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - sx;
                        float dy = e.getRawY() - sy;
                        if (Math.abs(dx) > 7 || Math.abs(dy) > 7) moved = true;
                        if (moved) {
                            params.x = Math.max(0, ox - (int) dx);
                            params.y = Math.max(0, oy + (int) dy);
                            try { wm.updateViewLayout(bubble, params); } catch (Exception ignored) { }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            Intent open = new Intent(FloatingPetService.this, MainActivity.class);
                            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(open);
                            fox.setEmotion("animado");
                        }
                        return true;
                }
                return true;
            }
        });

