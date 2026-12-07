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
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.speech.tts.TextToSpeech;
import java.util.Locale;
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
    private static final String[] ROAST_PHRASES = {
            "Porra, bora focar! Sua tarefa não vai se fazer sozinha. 😈",
            "Caralho, levanta daí e começa! Você consegue, criatura.",
            "Ô peste, menos enrolação e mais ação. Anda logo! 😂",
            "Tá de sacanagem com esse botão de procrastinar? Vai estudar!",
            "Acorda, desgrama! Seu futuro não vai esperar você terminar o scroll.",
            "Que porra de pausa eterna é essa? Bora voltar com carinho. 💗",
            "Para de dar mole, criatura! Faz só mais cinco minutinhos.",
            "Você é teimoso pra caramba, mas eu ainda acredito em você.",
            "Vai, cacete! Um passinho de cada vez e sem drama.",
            "Se a preguiça pagasse boleto, você tava milionário. Agora vai!",
            "Chega de fugir, peste adorável. Enfrenta essa tarefa!",
            "Respira, toma água e volta pro foco, sua lenda do caos. 😤"
    };
    private WindowManager wm;
    private View bubble;
    private WindowManager.LayoutParams params;
    private PixelFoxView fox;
    private TextView speech;
    private final Handler handler = new Handler();
    private int currentSize = -1;
    private TextToSpeech voice;
    private boolean voiceReady;
    private long lastSpokenAt;
    private long lastPhraseAt;
    private long lastPhraseRequest = -1;
    private int phraseIndex;
    private int tapCount;
    private long lastTapAt;
    private long lastExternalEventAt;
    private long lastPetInteractionAt;
    private long lastIdleReactionAt;
    private long angryUntil;
    private PixelFoxView buddy;
    private long lastBuddyAt;
    private int petLevel = 1;

    private void remember(String event) {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String old = p.getString("pet_memory", "");
        String line = System.currentTimeMillis() + "|" + event.replace("\\n", " ");
        String[] entries = old.isEmpty() ? new String[0] : old.split("\\n");
        StringBuilder next = new StringBuilder();
        int start = Math.max(0, entries.length - 19);
        for (int i = start; i < entries.length; i++) next.append(entries[i]).append("\\n");
        next.append(line);
        p.edit().putString("pet_memory", next.toString()).apply();
    }

    private void addBondPoints(int points) {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        int xp = p.getInt("pet_xp", 0) + points;
        int level = Math.min(10, 1 + xp / 12);
        petLevel = level;
        p.edit().putInt("pet_xp", xp).putInt("pet_level", level).apply();
        if (fox != null) fox.setEvolutionStage(level);
        if (buddy != null) buddy.setEvolutionStage(level);
    }

    private String personalityPhrase(String base) {
        String personality = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString("pet_personality", "brincalhona");
        if ("provocadora".equals(personality)) return base + " Duvido você conseguir me impressionar! 😼";
        if ("dramática".equals(personality)) return "MEU DEUS! " + base + " Vou desmaiar de emoção! 🎭";
        if ("carinhosa".equals(personality)) return base + " Estou muito orgulhoso de você. 💗";
        return base + " Hahaha! Você não escapa da diversão! 😂";
    }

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

    private void showDislikeReaction(String phrase) {
        if (speech != null) {
            speech.setText(phrase);
            speech.setVisibility(View.VISIBLE);
            lastPhraseAt = System.currentTimeMillis();
        }
        angryUntil = System.currentTimeMillis() + 1900L;
        if (fox != null) {
            fox.setEmotion("bravo");
            fox.animate().cancel();
            fox.setTranslationX(0f);
            fox.setTranslationY(0f);
            // Pequena cabeçada/batida de patinha: o mascote dá três toquinhos visíveis.
            fox.animate().translationX(dp(10)).translationY(dp(8)).setDuration(85L)
                    .withEndAction(() -> fox.animate().translationX(dp(-9)).translationY(dp(-2))
                            .setDuration(80L).withEndAction(() ->
                                    fox.animate().translationX(0f).translationY(0f)
                                            .setDuration(110L).start()).start()).start();
        }
        speakAndSound(phrase);
    }

    private void showExternalReaction(String phrase) {
        if (speech == null) return;
        speech.setText(phrase);
        speech.setVisibility(View.VISIBLE);
        lastPhraseAt = System.currentTimeMillis();
        angryUntil = 0L;
        if (fox != null) {
            fox.setEmotion("feliz");
            fox.animate().cancel();
            fox.setScaleX(1f);
            fox.setScaleY(1f);
            fox.animate().scaleX(1.08f).scaleY(1.08f).setDuration(180L)
                    .withEndAction(() -> fox.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()).start();
        }
        speakAndSound(phrase);
    }

    private String ignoredPhrase() {
        String animal = getSharedPreferences(PREFS, MODE_PRIVATE).getString("pet_type", "raposa");
        if ("gato".equals(animal)) return "MIAU! Você me esqueceu?! Quero atenção e carinho! 🐾";
        if ("coelho".equals(animal)) return "O-oi... você ainda lembra de mim? Fiquei aqui esperando... 🥺";
        if ("ursinho".equals(animal)) return "Ei, meu bem! Até ursinho precisa de atenção. Me dá um carinho! 🧸";
        return "Alôôô! Sua raposinha está sendo ignorada! Uma patadinha pra você! 🦊";
    }

    private void showPhrase() {
        if (speech == null) return;
        SharedPreferences preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        boolean roastMode = preferences.getBoolean("roast_mode", false);
        String[] selectedPhrases = roastMode ? ROAST_PHRASES : PHRASES;
        String phrase = personalityPhrase(selectedPhrases[phraseIndex % selectedPhrases.length]);
        phraseIndex++;
        remember("Mascote falou: " + phrase);
        speech.setText(phrase);
        speech.setVisibility(View.VISIBLE);
        lastPhraseAt = System.currentTimeMillis();
        speakAndSound(phrase);
    }

    private void speakAndSound(String phrase) {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!p.getBoolean("sound_enabled", true)) return;
        String animal = p.getString("pet_type", "raposa");
        playAnimalSound(animal);
        if (voiceReady && voice != null && System.currentTimeMillis() - lastSpokenAt > 3500L) {
            lastSpokenAt = System.currentTimeMillis();
            // A voz pode ser personalizada pelo usuário, mantendo um perfil natural por espécie.
            String voiceStyle = p.getString("voice_style", "cartoon");
            if ("grave".equals(voiceStyle)) {
                voice.setPitch(0.82f);
                voice.setSpeechRate(0.88f);
            } else if ("agitada".equals(voiceStyle)) {
                voice.setPitch(1.72f);
                voice.setSpeechRate(1.12f);
            } else if ("suave".equals(voiceStyle)) {
                voice.setPitch(1.18f);
                voice.setSpeechRate(0.78f);
            } else if ("gato".equals(animal)) {
                voice.setPitch(1.58f);
                voice.setSpeechRate(0.84f);
            } else if ("coelho".equals(animal)) {
                voice.setPitch(1.72f);
                voice.setSpeechRate(0.92f);
            } else if ("ursinho".equals(animal)) {
                voice.setPitch(1.18f);
                voice.setSpeechRate(0.82f);
            } else {
                voice.setPitch(1.42f);
                voice.setSpeechRate(0.90f);
            }
            voice.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "pixelpal_phrase");
        }
    }

    private void playAnimalSound(String animal) {
        new Thread(() -> {
            final int rate = 22050;
            final int duration = "ursinho".equals(animal) ? 620 : 430;
            final int count = rate * duration / 1000;
            short[] data = new short[count];
            for (int i = 0; i < count; i++) {
                double t = (double) i / rate;
                double p = (double) i / count;
                double f;
                double wave;
                if ("gato".equals(animal)) {
                    f = 720 - 260 * p;
                    wave = Math.sin(2 * Math.PI * f * t) + 0.35 * Math.sin(4 * Math.PI * f * t);
                } else if ("coelho".equals(animal)) {
                    f = 920 + 480 * Math.sin(p * Math.PI * 3);
                    wave = Math.sin(2 * Math.PI * f * t);
                } else if ("ursinho".equals(animal)) {
                    f = 105 - 38 * p;
                    wave = Math.sin(2 * Math.PI * f * t) + 0.55 * Math.sin(2 * Math.PI * f * 1.7 * t);
                } else {
                    f = 620 + 560 * Math.sin(p * Math.PI * 2);
                    wave = Math.sin(2 * Math.PI * f * t) + 0.25 * Math.sin(2 * Math.PI * f * 2.4 * t);
                }
                double envelope = Math.min(1.0, p * 12) * Math.min(1.0, (1.0 - p) * 10);
                if ("coelho".equals(animal)) envelope *= Math.sin(p * Math.PI * 6) > 0 ? 1.0 : 0.22;
                data[i] = (short) (Math.max(-1, Math.min(1, wave * envelope * 0.22)) * 32767);
            }
            AudioTrack track = null;
            try {
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(rate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(data.length * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC).build();
                track.write(data, 0, data.length);
                track.play();
                Thread.sleep(duration + 80L);
            } catch (Exception ignored) {
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) { }
                    track.release();
                }
            }
        }, "PixelPalAnimalSound").start();
    }

    private boolean nowBuddyDue() {
        return System.currentTimeMillis() - lastBuddyAt > 24000L;
    }

    private void showBuddyMoment() {
        if (speech == null || buddy == null) return;
        String[] moments = {
                "Ei, dupla! Quem quer brincar? 🐾",
                "Vocês dois formam uma equipe incrível! 💕",
                "Pssiu... seu amigo mandou um abraço! 🦊",
                "Competição de pulinhos: 3, 2, 1! ✨"
        };
        int index = (int) ((System.currentTimeMillis() / 24000L) % moments.length);
        speech.setText(moments[index]);
        speech.setVisibility(View.VISIBLE);
        lastPhraseAt = System.currentTimeMillis();
        buddy.animate().cancel();
        buddy.setAlpha(1f);
        buddy.animate().translationX(dp(13)).translationY(dp(-9)).setDuration(420)
                .withEndAction(() -> buddy.animate().translationX(0).translationY(0)
                        .setDuration(420).start()).start();
        if (fox != null) {
            fox.setEmotion("animado");
            fox.animate().rotationBy(9f).setDuration(180)
                    .withEndAction(() -> fox.animate().rotationBy(-9f).setDuration(180).start()).start();
        }
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (fox != null) {
                petLevel = p.getInt("pet_level", 1);
                fox.setEvolutionStage(petLevel);
                if (buddy != null) buddy.setEvolutionStage(petLevel);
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
                if (buddy != null) {
                    String[] friends = {"gato", "coelho", "ursinho", "raposa"};
                    String selected = p.getString("pet_type", "raposa");
                    String friend = "gato";
                    for (String candidate : friends) if (!candidate.equals(selected)) { friend = candidate; break; }
                    buddy.setAnimal(friend);
                }
                if (nowBuddyDue()) {
                    lastBuddyAt = System.currentTimeMillis();
                    showBuddyMoment();
                }
            }
            long externalAt = p.getLong("external_event_at", 0L);
            if (externalAt > lastExternalEventAt) {
                lastExternalEventAt = externalAt;
                String reaction = p.getString("external_event_message", "Você abriu outro aplicativo. Vamos nessa!");
                showExternalReaction(reaction);
            }
            long request = p.getLong("phrase_request", 0L);
            long now = System.currentTimeMillis();
            if (now - lastPetInteractionAt >= 480000L
                    && now - lastIdleReactionAt >= 1200000L) {
                lastIdleReactionAt = now;
                showDislikeReaction(ignoredPhrase());
            }
            if (fox != null && now < angryUntil) fox.setEmotion("bravo");
            if (request != lastPhraseRequest) {
                lastPhraseRequest = request;
                showPhrase();
            } else if (now - lastPhraseAt > 150000L) {
                showPhrase();
            } else if (speech != null && now - lastPhraseAt > 6000L) {
                speech.setVisibility(View.GONE);
            }
            handler.postDelayed(this, 700);
        }
    };

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // Mantém o mascote ativo mesmo se o Android encerrar o processo por falta de memória.
        // Ele só deve desaparecer quando o usuário escolher ocultá-lo ou desligar o serviço.
        return START_STICKY;
    }

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        voice = new TextToSpeech(getApplicationContext(), result -> {
            if (result == TextToSpeech.SUCCESS && voice != null) {
                int languageResult = voice.setLanguage(new Locale("pt", "BR"));
                // Timbre mais agudo e ritmo macio para uma voz de mascote/cartoon.
                voice.setPitch(1.38f);
                voice.setSpeechRate(0.88f);
                voiceReady = languageResult != TextToSpeech.LANG_MISSING_DATA
                        && languageResult != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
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
        buddy = new PixelFoxView(this);
        buddy.setAlpha(0.92f);
        buddy.setEvolutionStage(getSharedPreferences(PREFS, MODE_PRIVATE).getInt("pet_level", 1));
        FrameLayout.LayoutParams buddyLp = new FrameLayout.LayoutParams(dp(58), dp(58),
                Gravity.BOTTOM | Gravity.START);
        buddyLp.leftMargin = dp(2);
        buddyLp.bottomMargin = dp(2);
        box.addView(buddy, buddyLp);
        buddy.setClickable(false);
        buddy.setFocusable(false);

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
                        lastPetInteractionAt = System.currentTimeMillis();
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
                            addBondPoints(1);
                            remember("Você fez carinho no mascote");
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
        lastPetInteractionAt = System.currentTimeMillis();
        lastIdleReactionAt = 0L;
        lastPhraseRequest = getSharedPreferences(PREFS, MODE_PRIVATE).getLong("phrase_request", 0L);
        petLevel = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("pet_level", 1);
        fox.setEvolutionStage(petLevel);
        remember("Mascote iniciou uma nova companhia");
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
        if (voice != null) {
            voice.stop();
            voice.shutdown();
            voice = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
