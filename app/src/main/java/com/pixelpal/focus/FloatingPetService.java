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

import java.util.Locale;

public class FloatingPetService extends Service {
    private static final String CHANNEL = "pixelpal_companion";
    private WindowManager wm;
    private View bubble;
    private WindowManager.LayoutParams params;
    private TextView countdown, mood;
    private PixelFoxView fox;
    private final Handler handler = new Handler();
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (countdown != null) {
                SharedPreferences p = getSharedPreferences("pixelpal_session", MODE_PRIVATE);
                long end = p.getLong("end_at", 0L);
                long sec = end > 0 ? Math.max(0, (end - System.currentTimeMillis() + 999) / 1000) : p.getInt("duration", 25 * 60);
                countdown.setText(String.format(Locale.getDefault(), "%02d:%02d", sec / 60, sec % 60));
                String mode = p.getString("mode", "Pronto");
                if (mode.equalsIgnoreCase("Pausa")) {
                    fox.setEmotion("pausa");
                    mood.setText("☁");
                } else if (mode.equalsIgnoreCase("Foco") || mode.equalsIgnoreCase("Em andamento")) {
                    fox.setEmotion("foco");
                    mood.setText("✦");
                } else if (mode.equalsIgnoreCase("Concluído") || mode.equalsIgnoreCase("Concluido")) {
                    fox.setEmotion("animado");
                    mood.setText("★");
                } else {
                    fox.setEmotion("feliz");
                    mood.setText("♥");
                }
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        Notification notification = builder.setContentTitle("PixelPal está com você")
                .setContentText("Seu companheiro de foco está ativo.")
                .setSmallIcon(android.R.drawable.ic_dialog_info).setOngoing(true).build();
        startForeground(7, notification);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(Color.TRANSPARENT);
        fox = new PixelFoxView(this);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(142, 142, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        box.addView(fox, fp);
        countdown = new TextView(this); countdown.setTextColor(Color.WHITE); countdown.setTextSize(12);
        countdown.setGravity(Gravity.CENTER); countdown.setBackgroundColor(0xCC33264D);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(86, 28, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        box.addView(countdown, tp);
        mood = new TextView(this); mood.setText("♥"); mood.setTextColor(0xFFFFD166); mood.setTextSize(18);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(34, 34, Gravity.TOP | Gravity.START);
        box.addView(mood, mp);
        TextView close = new TextView(this); close.setText("×"); close.setTextSize(18);
        close.setTextColor(Color.WHITE); close.setBackgroundColor(0xAA33264D); close.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(34, 34, Gravity.TOP | Gravity.END);
        box.addView(close, cp); close.setOnClickListener(v -> stopSelf());

        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(154, 176, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END; params.x = 12; params.y = 180;
        box.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { sx = e.getRawX(); sy = e.getRawY(); ox = params.x; oy = params.y; return true; }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    params.x = Math.max(0, ox + (int)(sx - e.getRawX()));
                    params.y = Math.max(0, oy + (int)(e.getRawY() - sy));
                    try { wm.updateViewLayout(bubble, params); } catch (Exception ignored) { }
                    return true;
                }
                return true;
            }
        });
        bubble = box;
        try { wm.addView(bubble, params); } catch (Exception e) { stopSelf(); return; }
        handler.post(refresh);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "PixelPal", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Notificação do mascote flutuante");
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }
    @Override public void onDestroy() {
        handler.removeCallbacks(refresh);
        if (wm != null && bubble != null) try { wm.removeView(bubble); } catch (Exception ignored) { }
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
