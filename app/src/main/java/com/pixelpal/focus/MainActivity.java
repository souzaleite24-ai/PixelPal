package com.pixelpal.focus;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;
import java.util.Calendar;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String PREFS = "pixelpal_session";
    private static final String END_AT = "end_at";
    private static final String DURATION = "duration";
    private static final String MODE = "mode";

    private final Handler handler = new Handler();
    private SharedPreferences prefs;
    private TextView timer, status, modeLabel, pauseAction, sizeLabel;
    private ProgressBar progress;
    private PixelFoxView petPreview;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (prefs == null || timer == null) return;
            long end = prefs.getLong(END_AT, 0L);
            int total = Math.max(1, prefs.getInt(DURATION, 25 * 60));
            long remaining = end > 0
                    ? Math.max(0, (end - System.currentTimeMillis() + 999) / 1000)
                    : prefs.getInt(DURATION, 25 * 60);
            timer.setText(format(remaining));
            int percent = (int) Math.max(0, Math.min(100, remaining * 100 / total));
            progress.setProgress(percent);
            if (end > 0 && remaining == 0) {
                prefs.edit().putLong(END_AT, 0L).putInt(DURATION, 0).putString(MODE, "Concluído").apply();
                status.setText("Muito bem! Sua sessão foi concluída. Hora de descansar.");
                modeLabel.setText("SESSÃO CONCLUÍDA");
                // O fim da sessão de foco não oculta os mascotes: eles continuam flutuando.
            } else {
                updateModeLabel();
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildScreen();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(15, 14, 29));

        LinearLayout root = column();
        root.setPadding(dp(22), dp(22), dp(22), dp(28));
        scroll.addView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView brand = text("PIXELPAL", 23, Color.rgb(255, 190, 100), true);
        brand.setLetterSpacing(.12f);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(42), 1));
        TextView tag = text("SEU COMPANHEIRO", 10, Color.rgb(174, 167, 204), true);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(dp(11), dp(8), dp(11), dp(8));
        tag.setBackground(shape(0xFF24213B, 18, 0xFF393452));
        header.addView(tag);
        root.addView(header);

        LinearLayout hero = column();
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(dp(14), dp(12), dp(14), dp(12));
        hero.setBackground(shape(0xFF211D38, 26, 0xFF393252));
        LinearLayout.LayoutParams heroLp = lp(-1, -2);
        heroLp.topMargin = dp(14);
        root.addView(hero, heroLp);

        petPreview = new PixelFoxView(this);
        petPreview.setAnimal(prefs.getString("pet_type", "raposa"));
        hero.addView(petPreview, lp(164, 164));

        TextView greeting = text("Oi! Vamos focar juntos?", 21, Color.WHITE, true);
        greeting.setGravity(Gravity.CENTER);
        hero.addView(greeting, lp(-1, 34));
        TextView sub = text("Pequenos passos também levam longe.", 13, 0xFFB9B4CC, false);
        sub.setGravity(Gravity.CENTER);
        hero.addView(sub, lp(-1, 28));

        LinearLayout timerCard = column();
        timerCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        timerCard.setBackground(shape(0xFF19172C, 22, 0xFF393252));
        LinearLayout.LayoutParams timerLp = lp(-1, -2);
        timerLp.topMargin = dp(14);
        root.addView(timerCard, timerLp);

        LinearLayout timerHeader = new LinearLayout(this);
        timerHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView timerTitle = text("TEMPO DA SESSÃO", 11, 0xFFAAA4C5, true);
        timerTitle.setLetterSpacing(.10f);
        timerHeader.addView(timerTitle, new LinearLayout.LayoutParams(0, dp(24), 1));
        modeLabel = text("PRONTO PARA COMEÇAR", 10, 0xFFFFC36D, true);
        modeLabel.setGravity(Gravity.CENTER);
        timerHeader.addView(modeLabel);
        timerCard.addView(timerHeader);

        timer = text("25:00", 48, Color.WHITE, true);
        timer.setGravity(Gravity.CENTER);
        timer.setLetterSpacing(.04f);
        timerCard.addView(timer, lp(-1, 76));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(0xFFFFAD55));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF39344F));
        timerCard.addView(progress, lp(-1, 7));

        status = text("Escolha uma sessão e a raposinha vai acompanhar você.", 13, 0xFFC4BED6, false);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(12), 0, 0);
        timerCard.addView(status, lp(-1, -2));

        sectionTitle(root, "SUA ROTINA");
        LinearLayout startRow = new LinearLayout(this);
        startRow.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(startRow, lp(-1, 58));
        addAction(startRow, "▶  Foco · 25 min", true, () -> startSession(25, "Foco"), 1);
        addAction(startRow, "☕  Pausa · 5 min", false, () -> startSession(5, "Pausa"), 1);

        LinearLayout controlRow = new LinearLayout(this);
        controlRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams controlLp = lp(-1, 54);
        controlLp.topMargin = dp(9);
        root.addView(controlRow, controlLp);
        pauseAction = addAction(controlRow, "Ⅱ  Pausar", false, this::toggleSession, 1);
        addAction(controlRow, "↻  Reiniciar", false, this::resetSession, 1);

        sectionTitle(root, "MASCOTE FLUTUANTE");
        LinearLayout petCard = column();
        petCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        petCard.setBackground(shape(0xFF211D38, 20, 0xFF393252));
        root.addView(petCard, lp(-1, -2));

        TextView petText = text("Deixe a raposinha pertinho enquanto usa outros aplicativos.", 13, 0xFFC4BED6, false);
        petText.setGravity(Gravity.CENTER_VERTICAL);
        petCard.addView(petText, lp(-1, -2));

        TextView chooseLabel = text("Escolha seu companheirinho", 13, 0xFFFFC36D, true);
        LinearLayout.LayoutParams chooseLp = lp(-1, 30);
        chooseLp.topMargin = dp(12);
        petCard.addView(chooseLabel, chooseLp);

        LinearLayout animalRowOne = new LinearLayout(this);
        animalRowOne.setOrientation(LinearLayout.HORIZONTAL);
        petCard.addView(animalRowOne, lp(-1, 48));
        addAction(animalRowOne, "🦊  Raposa", false, () -> selectPet("raposa"), 1);
        addAction(animalRowOne, "🐱  Gatinho", false, () -> selectPet("gato"), 1);

        LinearLayout animalRowTwo = new LinearLayout(this);
        animalRowTwo.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams animalLp = lp(-1, 48);
        animalLp.topMargin = dp(7);
        petCard.addView(animalRowTwo, animalLp);
        addAction(animalRowTwo, "🐰  Coelhinho", false, () -> selectPet("coelho"), 1);
        addAction(animalRowTwo, "🐻  Ursinho", false, () -> selectPet("ursinho"), 1);

        sizeLabel = text("Tamanho do bichinho · " + prefs.getInt("fox_size", 120) + " dp", 13, 0xFFFFC36D, true);
        LinearLayout.LayoutParams sizeLabelLp = lp(-1, 28);
        sizeLabelLp.topMargin = dp(12);
        petCard.addView(sizeLabel, sizeLabelLp);
        SeekBar sizeSeek = new SeekBar(this);
        sizeSeek.setMax(110);
        sizeSeek.setProgress(Math.max(0, Math.min(110, prefs.getInt("fox_size", 120) - 80)));
        sizeSeek.setProgressTintList(ColorStateList.valueOf(0xFFFFAD55));
        sizeSeek.setThumbTintList(ColorStateList.valueOf(0xFFFFC36D));
        petCard.addView(sizeSeek, lp(-1, 38));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                int size = value + 80;
                sizeLabel.setText("Tamanho do bichinho · " + size + " dp");
                if (fromUser) prefs.edit().putInt("fox_size", size).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });

        LinearLayout petRow = new LinearLayout(this);
        petRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams petRowLp = lp(-1, 52);
        petRowLp.topMargin = dp(12);
        petCard.addView(petRow, petRowLp);
        addAction(petRow, "Ativar mascote", true, this::activateOverlay, 1);
        addAction(petRow, "Ocultar", false, this::stopOverlayService, 1);

        LinearLayout phraseRow = new LinearLayout(this);
        phraseRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams phraseLp = lp(-1, 48);
        phraseLp.topMargin = dp(8);
        petCard.addView(phraseRow, phraseLp);
        addAction(phraseRow, "💬  Fazer a raposa falar", false, this::triggerPhrase, 1);

        LinearLayout soundRow = new LinearLayout(this);
        soundRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams soundLp = lp(-1, 48);
        soundLp.topMargin = dp(7);
        petCard.addView(soundRow, soundLp);
        addAction(soundRow, prefs.getBoolean("sound_enabled", true) ? "🔊  Sons e voz ligados" : "🔇  Sons e voz desligados",
                false, this::toggleSounds, 1);

        LinearLayout roastRow = new LinearLayout(this);
        roastRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams roastLp = lp(-1, 48);
        roastLp.topMargin = dp(7);
        petCard.addView(roastRow, roastLp);
        addAction(roastRow, prefs.getBoolean("roast_mode", false)
                ? "😈  Modo debochado ligado" : "😊  Modo debochado desligado",
                false, this::toggleRoastMode, 1);

        LinearLayout funRow = new LinearLayout(this);
        funRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams funLp = lp(-1, 48);
        funLp.topMargin = dp(8);
        petCard.addView(funRow, funLp);
        addAction(funRow, "🎭  Personalidade", false, this::choosePersonality, 1);
        addAction(funRow, "🎙️  Voz", false, this::chooseVoice, 1);

        LinearLayout memoryRow = new LinearLayout(this);
        memoryRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams memoryLp = lp(-1, 48);
        memoryLp.topMargin = dp(7);
        petCard.addView(memoryRow, memoryLp);
        addAction(memoryRow, "📖  Memórias e evolução", false, this::showPetMemory, 1);

        LinearLayout worldRow = new LinearLayout(this);
        worldRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams worldLp = lp(-1, 48);
        worldLp.topMargin = dp(8);
        petCard.addView(worldRow, worldLp);
        addAction(worldRow, prefs.getBoolean("world_events_enabled", true)
                ? "🌦️  Mundo vivo ligado" : "🌦️  Mundo vivo desligado",
                false, this::toggleWorldEvents, 1);
        addAction(worldRow, "🎀  Acessórios", false, this::chooseAccessory, 1);

        LinearLayout secretRow = new LinearLayout(this);
        secretRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams secretLp = lp(-1, 48);
        secretLp.topMargin = dp(7);
        petCard.addView(secretRow, secretLp);
        addAction(secretRow, "✨  Evento surpresa", true, this::triggerSecretEvent, 1);

        sectionTitle(root, "INTERAÇÃO COM OUTROS APLICATIVOS");
        LinearLayout interactionCard = column();
        interactionCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        interactionCard.setBackground(shape(0xFF211D38, 20, 0xFF393252));
        LinearLayout.LayoutParams interactionLp = lp(-1, -2);
        interactionLp.topMargin = dp(2);
        root.addView(interactionCard, interactionLp);
        TextView interactionInfo = text("A Leitura de Tela pode guardar pequenos trechos visíveis apenas dos aplicativos que você selecionar. Campos editáveis, senhas e teclados são ignorados; e-mails, números longos e termos de autenticação são ocultados. Confira a prévia antes de enviar qualquer relatório.", 13, 0xFFC4BED6, false);
        interactionInfo.setGravity(Gravity.CENTER_VERTICAL);
        interactionCard.addView(interactionInfo, lp(-1, -2));
        LinearLayout interactionRow = new LinearLayout(this);
        interactionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams interactionRowLp = lp(-1, 50);
        interactionRowLp.topMargin = dp(12);
        interactionCard.addView(interactionRow, interactionRowLp);
        addAction(interactionRow, prefs.getBoolean("screen_reading_enabled", false)
                ? "📖  Leitura de Tela: ligada" : "📖  Leitura de Tela: desligada",
                false, this::toggleScreenReading, 1);
        LinearLayout selectAppsRow = new LinearLayout(this);
        selectAppsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams selectAppsLp = lp(-1, 50);
        selectAppsLp.topMargin = dp(7);
        interactionCard.addView(selectAppsRow, selectAppsLp);
        addAction(selectAppsRow, "Escolher aplicativos", false, this::chooseTextCaptureApps, 1);

        LinearLayout accessibilityRow = new LinearLayout(this);
        accessibilityRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams accessibilityRowLp = lp(-1, 50);
        accessibilityRowLp.topMargin = dp(7);
        interactionCard.addView(accessibilityRow, accessibilityRowLp);
        addAction(accessibilityRow, "Configurar Acessibilidade", true, this::openAccessibilitySettings, 1);

        sectionTitle(root, "RELATÓRIO DE ATIVIDADE");
        LinearLayout reportCard = column();
        reportCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        reportCard.setBackground(shape(0xFF211D38, 20, 0xFF393252));
        root.addView(reportCard, lp(-1, -2));
        TextView reportInfo = text("O relatório pode incluir trechos de texto dos aplicativos escolhidos por você. Revise a prévia antes de compartilhar. O envio abre seu aplicativo de e-mail e exige confirmação manual.", 13, 0xFFC4BED6, false);
        reportCard.addView(reportInfo, lp(-1, -2));
        LinearLayout reportRow = new LinearLayout(this);
        reportRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams reportRowLp = lp(-1, 50);
        reportRowLp.topMargin = dp(12);
        reportCard.addView(reportRow, reportRowLp);
        addAction(reportRow, "Prévia do relatório", false, this::previewReport, 1);
        addAction(reportRow, "Enviar por e-mail", true, this::emailReport, 1);

        sectionTitle(root, "PIXELPAL ARCADE");
        LinearLayout arcadeCard = column();
        arcadeCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        arcadeCard.setBackground(shape(0xFF211D38, 20, 0xFF393252));
        root.addView(arcadeCard, lp(-1, -2));
        TextView arcadeInfo = text("10 minijogos com seus mascotes! Ganhe moedas, experiência e conquistas. Seu progresso fica salvo neste aparelho.", 13, 0xFFC4BED6, false);
        arcadeCard.addView(arcadeInfo, lp(-1, -2));
        LinearLayout arcadeRow = new LinearLayout(this);
        arcadeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arcadeLp = lp(-1, 52);
        arcadeLp.topMargin = dp(12);
        arcadeCard.addView(arcadeRow, arcadeLp);
        addAction(arcadeRow, "🎮  Jogar PixelPal Arcade", true, () -> {
            startActivity(new Intent(this, ArcadeActivity.class));
        }, 1);

        TextView tip = text("DICA  ·  Seu bichinho fala frases motivacionais e brincalhonas automaticamente. Use o controle para ajustar o tamanho e toque em “Fazer a raposa falar” para mostrar uma nova frase.", 11, 0xFF928BAE, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(dp(8), dp(17), dp(8), 0);
        root.addView(tip, lp(-1, -2));

        setContentView(scroll);
        updateStatus();
        updateModeLabel();
    }

    private void sectionTitle(LinearLayout root, String label) {
        TextView t = text(label, 12, 0xFFFFC36D, true);
        t.setLetterSpacing(.10f);
        LinearLayout.LayoutParams p = lp(-1, 28);
        p.topMargin = dp(18);
        root.addView(t, p);
    }

    private TextView addAction(LinearLayout parent, String label, boolean primary, Runnable action, float weight) {
        TextView b = text(label, 13, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(7), 0, dp(7), 0);
        b.setBackground(shape(primary ? 0xFFB96537 : 0xFF302B49, 16, primary ? 0xFFFFB36C : 0xFF494263));
        b.setElevation(dp(2));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, weight);
        p.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(b, p);
        return b;
    }

    private void choosePersonality() {
        String[] options = {"Brincalhona", "Carinhosa", "Provocadora", "Dramática",
                "Tímida", "Competitiva", "Curiosa"};
        String[] values = {"brincalhona", "carinhosa", "provocadora", "dramática",
                "timida", "competitiva", "curiosa"};
        int current = java.util.Arrays.asList(values).indexOf(
                prefs.getString("pet_personality", "brincalhona"));
        new android.app.AlertDialog.Builder(this).setTitle("Personalidade do mascote")
                .setSingleChoiceItems(options, Math.max(0, current), (dialog, which) -> {
                    prefs.edit().putString("pet_personality", values[which]).apply();
                    status.setText("Personalidade alterada para " + options[which] + "! 🎭");
                    dialog.dismiss();
                }).setNegativeButton("Cancelar", null).show();
    }

    private void toggleWorldEvents() {
        boolean enabled = !prefs.getBoolean("world_events_enabled", true);
        prefs.edit().putBoolean("world_events_enabled", enabled).apply();
        status.setText(enabled ? "O mundinho dos mascotes está vivo! 🌦️" : "Eventos aleatórios pausados.");
        buildScreen();
    }

    private void chooseAccessory() {
        String[] labels = {"Sem acessório", "Laço rosa 🎀", "Coroa dourada 👑",
                "Óculos estilosos 😎", "Chapéu de festa 🎉", "Cachecol azul 🧣"};
        String[] values = {"none", "bow", "crown", "glasses", "party", "scarf"};
        int selected = java.util.Arrays.asList(values).indexOf(prefs.getString("pet_accessory", "none"));
        new android.app.AlertDialog.Builder(this).setTitle("Personalizar mascote")
                .setSingleChoiceItems(labels, Math.max(0, selected), (dialog, which) -> {
                    prefs.edit().putString("pet_accessory", values[which]).apply();
                    status.setText("Visual atualizado! Seu mascote está estiloso. ✨");
                    dialog.dismiss();
                    buildScreen();
                }).setNegativeButton("Fechar", null).show();
    }

    private void triggerSecretEvent() {
        String[] events = {
                "ALERTA DE FESTA! Os mascotes desbloquearam uma dancinha secreta! 🎉",
                "Chuva de carinho! Todo mundo merece um abraço hoje. 💗",
                "Missão relâmpago: toque no mascote e ganhe carinho extra! ⭐",
                "Os mascotes encontraram um tesouro imaginário! 💎",
                "Pose lendária ativada! Sorria para a foto! 📸",
                "Pacto de amizade: hoje ninguém fica para trás! 🐾",
                "Modo travessura: alguém escondeu o lanche! 🍪"
        };
        String event = events[(int) (System.currentTimeMillis() % events.length)];
        prefs.edit().putString("pet_special_message", event)
                .putLong("pet_special_at", System.currentTimeMillis()).apply();
        status.setText("Evento surpresa enviado aos mascotes! ✨");
    }

    private void chooseVoice() {
        String[] options = {"Cartoon", "Suave", "Agitada", "Grave"};
        String[] values = {"cartoon", "suave", "agitada", "grave"};
        int current = java.util.Arrays.asList(values).indexOf(prefs.getString("voice_style", "cartoon"));
        new android.app.AlertDialog.Builder(this).setTitle("Voz do mascote")
                .setSingleChoiceItems(options, Math.max(0, current), (dialog, which) -> {
                    prefs.edit().putString("voice_style", values[which]).apply();
                    status.setText("Voz atualizada! A próxima fala já usará o novo estilo. 🎙️");
                    dialog.dismiss();
                }).setNegativeButton("Cancelar", null).show();
    }

    private void showPetMemory() {
        String memory = prefs.getString("pet_memory", "");
        int xp = prefs.getInt("pet_xp", 0);
        int level = prefs.getInt("pet_level", 1);
        StringBuilder message = new StringBuilder();
        message.append("Nível de amizade: ").append(level).append("/10\n")
                .append("Pontos de carinho: ").append(xp).append("\n\n");
        if (memory.isEmpty()) message.append("Ainda estamos começando nossa história. Faça carinho no mascote para criar lembranças!");
        else {
            String[] lines = memory.split("\\n");
            int start = Math.max(0, lines.length - 10);
            for (int i = lines.length - 1; i >= start; i--) {
                String[] parts = lines[i].split("\\|", 2);
                if (parts.length == 2) message.append("• ").append(parts[1]).append("\n");
            }
        }
        new android.app.AlertDialog.Builder(this).setTitle("Memórias do PixelPal")
                .setMessage(message.toString())
                .setPositiveButton("Apagar memórias", (dialog, which) -> {
                    prefs.edit().remove("pet_memory").putInt("pet_xp", 0).putInt("pet_level", 1).apply();
                    status.setText("Memórias apagadas e amizade reiniciada.");
                })
                .setNegativeButton("Fechar", null).show();
    }

    private void toggleSounds() {
        boolean enabled = !prefs.getBoolean("sound_enabled", true);
        prefs.edit().putBoolean("sound_enabled", enabled).apply();
        status.setText(enabled ? "Sons dos animais e voz ativados! 🔊" : "Sons e voz desativados. 🔇");
        buildScreen();
    }

    private void toggleRoastMode() {
        boolean enabled = !prefs.getBoolean("roast_mode", false);
        prefs.edit().putBoolean("roast_mode", enabled).apply();
        status.setText(enabled ? "Modo debochado ativado! Aguenta a zoeira. 😈" : "Modo debochado desativado. De volta ao carinho. 💗");
        buildScreen();
    }

    private void startSession(int minutes, String mode) {
        long end = System.currentTimeMillis() + minutes * 60_000L;
        prefs.edit().putLong(END_AT, end).putInt(DURATION, minutes * 60).putString(MODE, mode).apply();
        status.setText(mode.equals("Foco") ? "Você consegue! Um passo de cada vez." : "Respire, alongue-se e recarregue.");
        ensureOverlayIfAllowed();
        updateModeLabel();
    }

    private void toggleSession() {
        long end = prefs.getLong(END_AT, 0L);
        if (end > 0) {
            long seconds = Math.max(0, (end - System.currentTimeMillis() + 999) / 1000);
            prefs.edit().putLong(END_AT, 0L).putInt(DURATION, (int) seconds).putString(MODE, "Pausado").apply();
            status.setText("Sessão pausada. Quando quiser, continue de onde parou.");
        } else {
            int seconds = prefs.getInt(DURATION, 25 * 60);
            if (seconds <= 0) seconds = 25 * 60;
            prefs.edit().putLong(END_AT, System.currentTimeMillis() + seconds * 1000L).putString(MODE, "Em andamento").apply();
            status.setText("De volta à concentração!");
        }
        updateModeLabel();
    }

    private void resetSession() {
        prefs.edit().putLong(END_AT, 0L).putInt(DURATION, 25 * 60).putString(MODE, "Pronto").apply();
        status.setText("Tudo pronto para uma nova sessão.");
        updateModeLabel();
    }

    private String buildDailyReport() {
        String history = prefs.getString("activity_log", "");
        long now = System.currentTimeMillis();
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(now);
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        long dayStart = day.getTimeInMillis();
        Map<String, Long> counts = new HashMap<>();
        Map<String, Long> durations = new HashMap<>();
        java.util.ArrayList<Long> times = new java.util.ArrayList<>();
        java.util.ArrayList<String> packages = new java.util.ArrayList<>();
        for (String line : history.split("\\n")) {
            String[] parts = line.split("\\|", 2);
            if (parts.length != 2) continue;
            try {
                long at = Long.parseLong(parts[0]);
                if (at >= dayStart && at <= now) {
                    times.add(at);
                    packages.add(parts[1]);
                }
            } catch (NumberFormatException ignored) { }
        }
        for (int i = 0; i < times.size(); i++) {
            String pkg = packages.get(i);
            counts.put(pkg, counts.containsKey(pkg) ? counts.get(pkg) + 1 : 1L);
            long end = i + 1 < times.size() ? times.get(i + 1) : now;
            long minutes = Math.max(0, Math.min(180, (end - times.get(i)) / 60000L));
            durations.put(pkg, durations.containsKey(pkg) ? durations.get(pkg) + minutes : minutes);
        }
        SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        StringBuilder out = new StringBuilder();
        out.append("RELATÓRIO DIÁRIO PIXELPAL\nData: ").append(dateFormat.format(new Date(now))).append("\n\n");
        if (times.isEmpty()) {
            out.append("Nenhuma troca de aplicativo foi registrada hoje.\n");
        } else {
            out.append("Trocas de aplicativo registradas: ").append(times.size()).append("\n\n");
            for (String pkg : counts.keySet()) {
                String appName = pkg;
                try {
                    appName = getPackageManager().getApplicationLabel(
                            getPackageManager().getApplicationInfo(pkg, 0)).toString();
                } catch (Exception ignored) { }
                out.append("• ").append(appName)
                        .append(" — ").append(counts.get(pkg)).append(" abertura(s), cerca de ")
                        .append(durations.get(pkg)).append(" min\n");
            }
        }
        Map<String, Map<String, Integer>> actionsByApp = new HashMap<>();
        String interactionHistory = prefs.getString("interaction_log", "");
        for (String line : interactionHistory.split("\\n")) {
            String[] parts = line.split("\\|", 3);
            if (parts.length != 3) continue;
            try {
                long at = Long.parseLong(parts[0]);
                if (at < dayStart || at > now) continue;
                Map<String, Integer> actions = actionsByApp.get(parts[1]);
                if (actions == null) {
                    actions = new HashMap<>();
                    actionsByApp.put(parts[1], actions);
                }
                actions.put(parts[2], actions.containsKey(parts[2]) ? actions.get(parts[2]) + 1 : 1);
            } catch (NumberFormatException ignored) { }
        }
        if (!actionsByApp.isEmpty()) {
            out.append("\nAÇÕES GERAIS DENTRO DOS APLICATIVOS (estimativa):\n");
            for (String pkg : actionsByApp.keySet()) {
                String appName = pkg;
                try {
                    appName = getPackageManager().getApplicationLabel(
                            getPackageManager().getApplicationInfo(pkg, 0)).toString();
                } catch (Exception ignored) { }
                Map<String, Integer> actions = actionsByApp.get(pkg);
                out.append("• ").append(appName).append(": ")
                        .append(actions.containsKey("toque") ? actions.get("toque") : 0).append(" toques, ")
                        .append(actions.containsKey("rolagem") ? actions.get("rolagem") : 0).append(" rolagens, ")
                        .append(actions.containsKey("selecao") ? actions.get("selecao") : 0).append(" seleções, ")
                        .append(actions.containsKey("toque_longo") ? actions.get("toque_longo") : 0).append(" toques longos\n");
            }
        }
        String textHistory = prefs.getString("screen_text_log", "");
        if (!textHistory.isEmpty()) {
            out.append("\n\nTRECHOS DE TEXTO DOS APLICATIVOS SELECIONADOS (revise antes de compartilhar):\n");
            for (String line : textHistory.split("\n")) {
                String[] parts = line.split("\\|", 3);
                if (parts.length != 3) continue;
                try {
                    long at = Long.parseLong(parts[0]);
                    if (at < dayStart || at > now) continue;
                    String appName = parts[1];
                    try {
                        appName = getPackageManager().getApplicationLabel(
                                getPackageManager().getApplicationInfo(parts[1], 0)).toString();
                    } catch (Exception ignored) { }
                    out.append("• ").append(appName).append(": ").append(parts[2]).append("\n");
                } catch (NumberFormatException ignored) { }
            }
        }
        out.append("\nObservação: tempos aproximados, calculados entre mudanças de aplicativo. ");
        out.append("A captura só ocorre nos aplicativos escolhidos e com a opção ativada. Trechos são mantidos localmente; revise a prévia antes do compartilhamento.");
        return out.toString();
    }

    private void previewReport() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Prévia do relatório de hoje")
                .setMessage(buildDailyReport())
                .setPositiveButton("Fechar", null)
                .setNeutralButton("Enviar por e-mail", (dialog, which) -> emailReport())
                .show();
    }

    private void emailReport() {
        Intent email = new Intent(Intent.ACTION_SENDTO);
        email.setData(Uri.parse("mailto:souzaleite24@gmail.com"));
        email.putExtra(Intent.EXTRA_SUBJECT, "Relatório diário do PixelPal");
        email.putExtra(Intent.EXTRA_TEXT, buildDailyReport());
        try {
            startActivity(Intent.createChooser(email, "Enviar relatório com"));
        } catch (Exception e) {
            status.setText("Nenhum aplicativo de e-mail encontrado. Instale ou configure um e-mail.");
        }
    }

    private void toggleScreenReading() {
        boolean enabled = !prefs.getBoolean("screen_reading_enabled", false);
        prefs.edit().putBoolean("screen_reading_enabled", enabled).apply();
        status.setText(enabled
                ? "Leitura de Tela ativada. Somente os apps escolhidos podem ter trechos guardados."
                : "Leitura de Tela desativada.");
        buildScreen();
    }

    private void chooseTextCaptureApps() {
        java.util.ArrayList<android.content.pm.ApplicationInfo> apps =
                new java.util.ArrayList<>(getPackageManager().getInstalledApplications(0));
        java.util.Collections.sort(apps, (a, b) -> getPackageManager()
                .getApplicationLabel(a).toString().compareToIgnoreCase(
                        getPackageManager().getApplicationLabel(b).toString()));
        java.util.ArrayList<android.content.pm.ApplicationInfo> safeApps = new java.util.ArrayList<>();
        java.util.ArrayList<String> labels = new java.util.ArrayList<>();
        String saved = prefs.getString("screen_text_apps", "");
        java.util.HashSet<String> selected = new java.util.HashSet<>(java.util.Arrays.asList(saved.split(",")));
        for (android.content.pm.ApplicationInfo app : apps) {
            String pkg = app.packageName == null ? "" : app.packageName.toLowerCase(Locale.ROOT);
            if (pkg.equals(getPackageName()) || pkg.contains("bank") || pkg.contains("banco")
                    || pkg.contains("wallet") || pkg.contains("mail") || pkg.contains("email")
                    || pkg.contains("gmail") || pkg.contains("whatsapp") || pkg.contains("telegram")
                    || pkg.contains("messenger") || pkg.contains("sms") || pkg.contains("message")
                    || pkg.contains("browser") || pkg.contains("chrome") || pkg.contains("firefox")
                    || pkg.contains("instagram") || pkg.contains("facebook") || pkg.contains("tiktok")
                    || pkg.contains("password") || pkg.contains("authenticator")
                    || pkg.contains("keyboard") || pkg.contains("inputmethod")) continue;
            safeApps.add(app);
            labels.add(getPackageManager().getApplicationLabel(app).toString());
        }
        String[] names = labels.toArray(new String[0]);
        boolean[] selections = new boolean[safeApps.size()];
        for (int i = 0; i < selections.length; i++) selections[i] = selected.contains(safeApps.get(i).packageName);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Aplicativos autorizados")
                .setMultiChoiceItems(names, selections, (dialog, which, isChecked) -> selections[which] = isChecked)
                .setPositiveButton("Salvar seleção", (dialog, which) -> {
                    StringBuilder allowed = new StringBuilder();
                    for (int i = 0; i < selections.length; i++) if (selections[i]) {
                        if (allowed.length() > 0) allowed.append(",");
                        allowed.append(safeApps.get(i).packageName);
                    }
                    prefs.edit().putString("screen_text_apps", allowed.toString()).apply();
                    status.setText("Aplicativos autorizados atualizados.");
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void openAccessibilitySettings() {
        status.setText("Nas configurações, abra PixelPal em Serviços instalados e ative a permissão. Você pode desligá-la quando quiser.");
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception e) {
            status.setText("Não foi possível abrir as configurações de Acessibilidade.");
        }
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

    private void selectPet(String animal) {
        prefs.edit().putString("pet_type", animal).apply();
        if (petPreview != null) petPreview.setAnimal(animal);
        String name = animal.equals("gato") ? "gatinho" : animal.equals("coelho") ? "coelhinho"
                : animal.equals("ursinho") ? "ursinho" : "raposinha";
        status.setText("Seu novo companheirinho é o " + name + "! 💕");
        if (Settings.canDrawOverlays(this)) ensureOverlayIfAllowed();
    }

    private void triggerPhrase() {
        prefs.edit().putLong("phrase_request", System.currentTimeMillis()).apply();
        if (Settings.canDrawOverlays(this)) {
            ensureOverlayIfAllowed();
            status.setText("A raposinha tem uma mensagem para você! 💬");
        } else {
            status.setText("Ative a mascote para mostrar as frases na tela.");
            activateOverlay();
        }
    }

    private void stopOverlayService() {
        stopService(new Intent(this, FloatingPetService.class));
        if (status != null) status.setText("Mascote ocultada. Você pode ativá-la quando quiser.");
    }

    private void updateStatus() {
        String mode = prefs.getString(MODE, "Pronto");
        status.setText("Pronto".equals(mode) ? "Escolha uma sessão e a raposinha vai acompanhar você." : mode);
    }

    private void updateModeLabel() {
        if (modeLabel == null) return;
        String mode = prefs.getString(MODE, "Pronto");
        String label;
        if ("Foco".equals(mode) || "Em andamento".equals(mode)) label = "EM ANDAMENTO";
        else if ("Pausa".equals(mode)) label = "MOMENTO DE PAUSA";
        else if ("Pausado".equals(mode)) label = "SESSÃO PAUSADA";
        else if ("Concluído".equals(mode)) label = "SESSÃO CONCLUÍDA";
        else label = "PRONTO PARA COMEÇAR";
        modeLabel.setText(label);
        if (pauseAction != null) {
            pauseAction.setText(prefs.getLong(END_AT, 0L) > 0 ? "Ⅱ  Pausar" : "▶  Continuar");
        }
    }

    private String format(long seconds) {
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override protected void onResume() {
        super.onResume();
        if (prefs != null) {
            handler.removeCallbacks(ticker);
            handler.post(ticker);
            if (status != null && !Settings.canDrawOverlays(this)) {
                // A permissão pode ter sido concedida nas configurações do Android.
            }
        }
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }
}
