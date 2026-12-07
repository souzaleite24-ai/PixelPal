package com.pixelpal.focus;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "pixelpal_session";
    private static final String END_AT = "end_at";
    private static final String DURATION = "duration";
    private static final String MODE = "mode";
    private final Handler handler = new Handler();
    private TextView timer, status;
    private SharedPreferences prefs;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            long end = prefs.getLong(END_AT, 0L);
            long remaining = end > 0 ? Math.max(0, (end - System.currentTimeMillis() + 999) / 1000) : prefs.getInt(DURATION, 25 * 60);
            timer.setText(format(remaining));
            if (end > 0 && remaining == 0) {
                prefs.edit().putLong(END_AT, 0L).putString(MODE, "Concluído").apply();
                status.setText("Sessão concluída! Parabéns. Hora de descansar.");
                stopOverlayService();
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(26, 28, 26, 24);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Color.rgb(23, 21, 40));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("PIXELPAL"); title.setTextColor(Color.rgb(255, 190, 85));
        title.setTextSize(29); title.setGravity(Gravity.CENTER); title.setLetterSpacing(.16f);
        root.addView(title, match(58));
        PixelFoxView fox = new PixelFoxView(this);
        root.addView(fox, new LinearLayout.LayoutParams(220, 220));
        TextView intro = new TextView(this);
        intro.setText("Seu pequeno parceiro de concentração"); intro.setTextColor(Color.WHITE);
        intro.setTextSize(16); intro.setGravity(Gravity.CENTER); root.addView(intro, match(48));
        timer = new TextView(this); timer.setTextColor(Color.WHITE); timer.setTextSize(50);
        timer.setGravity(Gravity.CENTER); root.addView(timer, match(82));
        status = new TextView(this); status.setTextColor(Color.LTGRAY); status.setTextSize(14);
        status.setGravity(Gravity.CENTER); root.addView(status, match(48));

        addButton(root, "Iniciar foco · 25 minutos", () -> startSession(25, "Foco"));
        addButton(root, "Pausa · 5 minutos", () -> startSession(5, "Pausa"));
        addButton(root, "Pausar / continuar", this::toggleSession);
        addButton(root, "Encerrar sessão", this::resetSession);
        addButton(root, "Ativar mascote flutuante", this::activateOverlay);
        addButton(root, "Ocultar mascote", this::stopOverlayService);

        TextView hint = new TextView(this);
        hint.setText("Dica: permita a sobreposição para ver a raposinha em qualquer aplicativo. Arraste o mascote para mudar de posição.");
        hint.setTextColor(Color.rgb(177, 174, 196)); hint.setTextSize(13);
        hint.setGravity(Gravity.CENTER); hint.setPadding(10, 18, 10, 0); root.addView(hint, match(76));
        setContentView(scroll);
        updateStatus();
    }

    private void startSession(int minutes, String mode) {
        long end = System.currentTimeMillis() + minutes * 60_000L;
        prefs.edit().putLong(END_AT, end).putInt(DURATION, minutes * 60).putString(MODE, mode).apply();
        status.setText(mode.equals("Foco") ? "Você consegue! Um passo de cada vez." : "Respire, alongue-se e recarregue.");
        ensureOverlayIfAllowed();
    }

    private void toggleSession() {
        long end = prefs.getLong(END_AT, 0L);
        if (end > 0) {
            long seconds = Math.max(0, (end - System.currentTimeMillis() + 999) / 1000);
            prefs.edit().putLong(END_AT, 0L).putInt(DURATION, (int) seconds).putString(MODE, "Pausado").apply();
            status.setText("Sessão pausada.");
        } else {
            int seconds = prefs.getInt(DURATION, 25 * 60);
            if (seconds <= 0) seconds = 25 * 60;
            prefs.edit().putLong(END_AT, System.currentTimeMillis() + seconds * 1000L).putString(MODE, "Em andamento").apply();
            status.setText("De volta à concentração!");
        }
    }

    private void resetSession() {
        prefs.edit().putLong(END_AT, 0L).putInt(DURATION, 25 * 60).putString(MODE, "Pronto").apply();
        status.setText("Pronto para uma nova sessão?");
    }

    private void activateOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(i);
            status.setText("Ative 'Permitir sobreposição' e volte ao PixelPal.");
        } else {
            ensureOverlayIfAllowed();
            status.setText("PixelPal está na sua tela!");
        }
    }

    private void ensureOverlayIfAllowed() {
        if (Settings.canDrawOverlays(this)) {
            Intent service = new Intent(this, FloatingPetService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service); else startService(service);
        }
    }

    private void stopOverlayService() { stopService(new Intent(this, FloatingPetService.class)); }
    private void updateStatus() { status.setText(prefs.getString(MODE, "Pronto para começar?")); }
    private String format(long seconds) { return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60); }
    private LinearLayout.LayoutParams match(int h) { return new LinearLayout.LayoutParams(-1, h); }
    private void addButton(LinearLayout root, String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(93, 67, 145)));
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = match(56); lp.topMargin = 5; lp.bottomMargin = 5; root.addView(b, lp);
    }
    @Override protected void onResume() { super.onResume(); if (prefs != null) { handler.removeCallbacks(ticker); handler.post(ticker); } }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(ticker); }
}
