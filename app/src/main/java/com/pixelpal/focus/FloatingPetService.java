package com.pixelpal.focus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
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
    private static final String PREFS = "pixelpal_session";
    private static final String[] PHRASES = {
            "Bora, criatura! Seu sonho não vai se realizar sozinho. 💗",
            "Levanta esse bumbum fofo e vai! Eu acredito em você. 🦊",
            "Menos enrolação, mais ação. Mas com carinho, tá? 😤💕",
            "Você é incrível. Agora prova isso pra você mesma!",
            "Chega de fugir da tarefa, meu docinho. Vamos vencer!",
            "Foco, peste adorável! Seu futuro está te esperando. ✨",
            "Não aceito desistência hoje. Só aceito carinho e progresso!",
            "Vai lá e arrasa. Se cansar, eu mando você descansar. 😼",
            "Ei, campeão! Para de duvidar de quem você está virando.",
            "Abre esse caderno/app e mostra quem manda, fofura!",
            "Pode reclamar baixinho, mas continua. Eu tô de olho! 👀",
            "Seu único concorrente é a versão de ontem. Bora superar?",
            "Você não precisa de motivação: precisa começar. Vem!",
            "Um passo agora vale mais que mil planos depois. Vai!",
            "Respira, toma água e volta pro jogo, meu bem. 💖",
            "Desistir? Hoje não, meu anjo teimoso. 🐾"
    };
    private WindowManager wm;
    private View bubble;
    private WindowManager.LayoutParams params;
    private PixelFoxView fox;
    private TextView speech;
    private final Handler handler = new Handler();
    private int currentSize = -1;
    private long lastPhraseAt;
    private long lastPhraseRequest = -1;
    private int phraseIndex;
    private int tapCount;
    private long lastTapAt;
    private long lastExternalEventAt;

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void resizePet(int requestedSize) {
        int size = Math.max(80, Math.min(190, requestedSize));
        if (size == currentSize || bubble == null) return;
        currentSize = size;
        fox.setLayoutParams(new FrameLayout.LayoutParams(dp(size), dp(size),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        if (params != null) {
            params.width = dp(size + 18);
            params.height = dp(size + 58);
            try { wm.updateViewLayout(bubble, params); } catch (Exception ignored) { }
        }
    }

    private void showPhrase() {
        if (speech == null) return;
        speech.setText(PHRASES[phraseIndex % PHRASES.length]);
        phraseIndex++;
        speech.setVisibility(View.VISIBLE);
        lastPhraseAt = System.currentTimeMillis();
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (fox != null) {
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
                fox.setAnimal(p.getString("pet_type", "raposa"));
                resizePet(p.getInt("fox_size", 120));
            }
            long externalAt = p.getLong("external_event_at", 0L);
            if (externalAt > lastExternalEventAt) {
                lastExternalEventAt = externalAt;
                String reaction = p.getString("external_event_message", "Você abriu outro aplicativo. Vamos nessa!");
                if (speech != null) {
                    speech.setText(reaction);
                    speech.setVisibility(View.VISIBLE);
                    lastPhraseAt = System.currentTimeMillis();
                }
                if (fox != null) fox.setEmotion("animado");
            }
            long request = p.getLong("phrase_request", 0L);
            long now = System.currentTimeMillis();
            if (request != lastPhraseRequest) {
                lastPhraseRequest = request;
                showPhrase();
            } else if (now - lastPhraseAt > 22000L) {
                showPhrase();
            } else if (speech != null && now - lastPhraseAt > 6000L) {
                speech.setVisibility(View.GONE);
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
        box.setBackgroundColor(Color.TRANSPARENT);

        speech = new TextView(this);
        speech.setTextColor(Color.WHITE);
        speech.setTextSize(12);
        speech.setGravity(Gravity.CENTER);
        speech.setPadding(dp(12), dp(7), dp(12), dp(7));
        speech.setMaxWidth(dp(230));
        speech.setBackground(roundBubble());
        speech.setVisibility(View.GONE);
        speech.setElevation(dp(5));
        FrameLayout.LayoutParams speechLp = new FrameLayout.LayoutParams(
                -2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        speechLp.leftMargin = dp(3);
        speechLp.rightMargin = dp(3);
        box.addView(speech, speechLp);

        fox = new PixelFoxView(this);
        box.addView(fox, new FrameLayout.LayoutParams(dp(120), dp(120),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(dp(138), dp(178), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = dp(12);
        params.y = dp(180);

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
                            long now = System.currentTimeMillis();
                            // Os cinco toques precisam acontecer em sequência, sem pausas longas.
                            if (now - lastTapAt > 1800L) tapCount = 0;
                            lastTapAt = now;
                            tapCount++;
                            fox.setEmotion("animado");
                            if (tapCount >= 5) {
                                tapCount = 0;
                                speech.setText("Oba! Abrindo meus controles. 🦊");
                                speech.setVisibility(View.VISIBLE);
                                lastPhraseAt = now;
                                Intent open = new Intent(FloatingPetService.this, MainActivity.class);
                                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                startActivity(open);
                            } else {
                                speech.setText("Toque mais " + (5 - tapCount)
                                        + " vez(es) para abrir os controles. 💕");
                                speech.setVisibility(View.VISIBLE);
                                lastPhraseAt = now;
                            }
                        } else {
                            tapCount = 0;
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
        resizePet(getSharedPreferences(PREFS, MODE_PRIVATE).getInt("fox_size", 120));
        lastPhraseAt = 0;
        lastPhraseRequest = getSharedPreferences(PREFS, MODE_PRIVATE).getLong("phrase_request", 0L);
        showPhrase();
        handler.post(refresh);
    }

    private GradientDrawable roundBubble() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xEE29233F);
        d.setCornerRadius(dp(16));
        d.setStroke(dp(1), 0xFFFFB76B);
        return d;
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
