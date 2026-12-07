package com.pixelpal.focus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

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

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        Notification notification = builder.setContentTitle("PixelPal está com você")
                .setContentText("Toque na raposinha para abrir os controles.")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setOngoing(true).build();
        startForeground(7, notification);

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        fox = new PixelFoxView(this);
        FrameLayout.LayoutParams foxParams =
                new FrameLayout.LayoutParams(142, 142, Gravity.CENTER);
        box.addView(fox, foxParams);

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(148, 148, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = 12;
        params.y = 180;

        fox.setOnTouchListener(new View.OnTouchListener() {
            float startX, startY;
            int originalX, originalY;
            boolean dragged;

            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        originalX = params.x;
                        originalY = params.y;
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startX;
                        float dy = event.getRawY() - startY;
                        if (Math.abs(dx) > 7 || Math.abs(dy) > 7) dragged = true;
                        if (dragged) {
                            params.x = Math.max(0, originalX - (int) dx);
                            params.y = Math.max(0, originalY + (int) dy);
                            try { wm.updateViewLayout(bubble, params); }
                            catch (Exception ignored) { }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!dragged) {
                            fox.setEmotion("animado");
                            Intent open = new Intent(FloatingPetService.this, MainActivity.class);
                            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(open);
                        }
                        return true;
                }
                return true;
            }
        });

        bubble = box;
        try {
            wm.addView(bubble, params);
        } catch (Exception e) {
            stopSelf();
            return;
        }
        handler.post(refresh);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "PixelPal", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Notificação do mascote flutuante");
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                    .createNotificationChannel(channel);
        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(refresh);
        if (wm != null && bubble != null) {
            try { wm.removeView(bubble); } catch (Exception ignored) { }
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
