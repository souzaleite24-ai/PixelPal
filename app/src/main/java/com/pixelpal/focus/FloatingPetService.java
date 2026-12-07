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
    private long lastWorldEventAt;
    private long lastSpecialEventAt;
    private int petLevel = 1;
    // Física do minijogo: o mascote quica pelas quatro bordas da tela.
    private float ballVelocityX;
    private float ballVelocityY;
    private boolean ballInMotion;
    private final Runnable ballMotion = new Runnable() {
        @Override public void run() {
            if (!ballInMotion || bubble == null || params == null || wm == null) return;
            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getMetrics(metrics);
            int maxX = Math.max(0, metrics.widthPixels - params.width);
            int maxY = Math.max(0, metrics.heightPixels - params.height);
            params.x += Math.round(ballVelocityX);
            params.y += Math.round(ballVelocityY);
            ballVelocityY += dp(0.48f); // gravidade suave
            ballVelocityX *= 0.997f;
            if (params.x <= 0) {
                params.x = 0;
                ballVelocityX = Math.abs(ballVelocityX) * 0.86f;
                bounceReaction();
            } else if (params.x >= maxX) {
                params.x = maxX;
                ballVelocityX = -Math.abs(ballVelocityX) * 0.86f;
                bounceReaction();
            }
            if (params.y <= 0) {
                params.y = 0;
                ballVelocityY = Math.abs(ballVelocityY) * 0.84f;
                bounceReaction();
            } else if (params.y >= maxY) {
                params.y = maxY;
                ballVelocityY = -Math.max(dp(8), Math.abs(ballVelocityY) * 0.78f);
                bounceReaction();
            }
            try { wm.updateViewLayout(bubble, params); }
            catch (Exception ignored) { ballInMotion = false; return; }
            if (Math.abs(ballVelocityX) < 0.35f && params.y >= maxY - 1) {
                ballVelocityX = 0f;
                ballVelocityY = -dp(7);
            }
            handler.postDelayed(this, 16L);
        }
    };

    private void stopBallMotion() {
        ballInMotion = false;
        handler.removeCallbacks(ballMotion);
    }

    private void throwPet(float velocityX, float velocityY) {
        stopBallMotion();
        ballVelocityX = Math.max(-dp(28), Math.min(dp(28), velocityX));
        ballVelocityY = Math.max(-dp(28), Math.min(dp(28), velocityY));
        if (Math.abs(ballVelocityX) < dp(2) && Math.abs(ballVelocityY) < dp(2)) {
            ballVelocityX = dp(5);
            ballVelocityY = -dp(9);
        }
        ballInMotion = true;
        if (fox != null) {
            fox.setEmotion("animado");
            fox.animate().cancel();
            fox.animate().rotationBy(360f).setDuration(650L).start();
        }
        if (speech != null) {
            speech.setText("Uhuuu! Me joga de novo! ⚽🦊");
            speech.setVisibility(View.VISIBLE);
            lastPhraseAt = System.currentTimeMillis();
        }
        handler.post(ballMotion);
    }

    private void bounceReaction() {
        if (fox == null) return;
        fox.setEmotion("surpreso");
        fox.animate().cancel();
        fox.setScaleX(1.12f);
        fox.setScaleY(0.88f);
        fox.animate().scaleX(1f).scaleY(1f).setDuration(150L).start();
    }

    private void remember(String event) {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String old = p.getString("pet_memory", "");
        String line = System.currentTimeMillis() + "|" + event.replace("\\n", " ");
        String[] entries = old.isEmpty() ? new String[0] : old.split("\\n");
        StringBuilder next = new StringBuilder();
        int start = Math.max(0, entries.length - 19);
        for (int i = start; i < entries.length; i++) next.append(entries[i]).append("\n");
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
        if ("timida".equals(personality)) return base + " E-eu só queria ficar pertinho... 👉👈";
        if ("competitiva".equals(personality)) return base + " Aposto que não consegue me vencer! 🏆";
        if ("curiosa".equals(personality)) return base + " Mas e se a gente descobrir algo novo? 🔎";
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

    // Momentos sociais espontâneos entre os dois mascotes.
    // Momentos sociais espontâneos entre os mascotes: 16 cenas em rotação.
    private void showBuddyMoment() {
        if (speech == null || buddy == null || fox == null) return;
        String[] moments = {
                "Ei! Vamos brincar juntos? 🐾",
                "Pssiu... eu guardei um carinho pra você! 💕",
                "Quem consegue dar o maior pulinho? 3, 2, 1! ✨",
                "Você pegou meu lugar! ...Tá, cabe nós dois. 😂",
                "Dupla de abraço! Um, dois... aperta! 🤗",
                "Olha o que eu sei fazer! *dancinha* 💃",
                "Não fica emburrado, vem brincar comigo! 🥺",
                "Missão secreta: proteger nosso humano! 🛡️",
                "Pega-pega! Você não me alcança! 🏃",
                "Shhh... vamos tirar uma sonequinha juntos. 😴",
                "Pedra, papel ou patinha? Valendo! ✊",
                "Olha só! Aprendi um truque novo! ⭐",
                "Hoje eu mando... brincadeira, somos uma equipe! 😼",
                "Vamos fazer uma pose para a foto! 📸",
                "Correio elegante: você é meu melhor amigo! 💌",
                "Alerta de festa! Dancinha da vitória! 🎉",
                "Vamos dividir nosso lanchinho imaginário? 🍪",
                "Batalha de caretas! Quem rir primeiro perde! 😜",
                "Abrigo da chuva! Junta aqui comigo! ☔",
                "Está frio? Chega mais para um abraço quentinho! 🧣",
                "Acorda, dorminhoco! O dia está cheio de aventuras! ☀️",
                "Shhh... ouvi um barulhinho misterioso! 👀",
                "Eu te desafio para uma corrida até ali! 🏁",
                "Vamos construir uma cabaninha de cobertores! 🏕️",
                "Hoje é dia de inventar um apelido carinhoso! 💌"
        };
        int index = (int) ((System.currentTimeMillis() / 24000L) % moments.length);
        speech.setText(moments[index]);
        speech.setVisibility(View.VISIBLE);
        lastPhraseAt = System.currentTimeMillis();
        buddy.animate().cancel();
        fox.animate().cancel();
        buddy.setAlpha(1f);
        fox.setEmotion("animado");
        buddy.setEmotion((index == 6 || index == 9) ? "feliz" : "animado");
        switch (index) {
            case 0:
                buddy.animate().translationX(dp(18)).translationY(dp(-14)).rotationBy(12)
                        .setDuration(350).withEndAction(() -> buddy.animate()
                        .translationX(0).translationY(0).rotationBy(-12).setDuration(350).start()).start();
                fox.animate().rotationBy(-10).setDuration(220)
                        .withEndAction(() -> fox.animate().rotationBy(10).setDuration(220).start()).start();
                break;
            case 1:
            case 4:
            case 14:
                buddy.animate().translationX(dp(24)).scaleX(1.16f).scaleY(1.16f)
                        .setDuration(500).withEndAction(() -> buddy.animate()
                        .translationX(0).scaleX(1f).scaleY(1f).setDuration(420).start()).start();
                fox.animate().scaleX(1.12f).scaleY(0.9f).setDuration(220)
                        .withEndAction(() -> fox.animate().scaleX(1f).scaleY(1f).setDuration(220).start()).start();
                break;
            case 2:
            case 5:
            case 15:
                buddy.animate().translationY(-dp(24)).rotationBy(18).setDuration(260)
                        .withEndAction(() -> buddy.animate().translationY(0).rotationBy(-18)
                        .setDuration(260).start()).start();
                fox.animate().translationY(-dp(17)).rotationBy(-12).setDuration(260)
                        .withEndAction(() -> fox.animate().translationY(0).rotationBy(12)
                        .setDuration(260).start()).start();
                break;
            case 3:
                buddy.animate().translationX(dp(-20)).setDuration(240)
                        .withEndAction(() -> buddy.animate().translationX(dp(10))
                        .setDuration(220).withEndAction(() -> buddy.animate()
                        .translationX(0).setDuration(220).start()).start()).start();
                fox.animate().translationX(dp(8)).setDuration(240)
                        .withEndAction(() -> fox.animate().translationX(0).setDuration(240).start()).start();
                break;
            case 6:
                fox.setEmotion("surpreso");
                buddy.animate().translationX(dp(20)).alpha(1f).setDuration(450)
                        .withEndAction(() -> { buddy.animate().translationX(0).setDuration(350).start(); fox.setEmotion("feliz"); }).start();
                break;
            case 7:
            case 12:
                buddy.animate().translationX(dp(12)).translationY(-dp(12)).rotationBy(360)
                        .setDuration(700).withEndAction(() -> buddy.animate()
                        .translationX(0).translationY(0).setDuration(250).start()).start();
                fox.animate().rotationBy(-360).setDuration(700).start();
                break;
            case 8: // Pega-pega: aproximação e fuga.
                buddy.animate().translationX(dp(30)).setDuration(260)
                        .withEndAction(() -> buddy.animate().translationX(dp(-12))
                        .setDuration(260).withEndAction(() -> buddy.animate().translationX(0)
                        .setDuration(220).start()).start()).start();
                fox.animate().translationX(dp(-12)).setDuration(260)
                        .withEndAction(() -> fox.animate().translationX(0).setDuration(260).start()).start();
                break;
            case 9: // Soneca sincronizada.
                fox.setEmotion("pausa");
                buddy.setEmotion("pausa");
                fox.animate().scaleY(0.82f).setDuration(420)
                        .withEndAction(() -> fox.animate().scaleY(1f).setDuration(420).start()).start();
                buddy.animate().scaleY(0.82f).setDuration(420)
                        .withEndAction(() -> buddy.animate().scaleY(1f).setDuration(420).start()).start();
                break;
            case 10: // Pedra, papel ou patinha.
                buddy.animate().rotationBy(45).setDuration(180)
                        .withEndAction(() -> buddy.animate().rotationBy(-90).setDuration(180)
                        .withEndAction(() -> buddy.animate().rotationBy(45).setDuration(180).start()).start()).start();
                fox.animate().rotationBy(-45).setDuration(180)
                        .withEndAction(() -> fox.animate().rotationBy(90).setDuration(180)
                        .withEndAction(() -> fox.animate().rotationBy(-45).setDuration(180).start()).start()).start();
                break;
            case 11: // Truque novo.
                buddy.animate().translationY(-dp(32)).rotationBy(360).setDuration(620)
                        .withEndAction(() -> buddy.animate().translationY(0).setDuration(220).start()).start();
                fox.animate().scaleX(1.18f).scaleY(1.18f).setDuration(250)
                        .withEndAction(() -> fox.animate().scaleX(1f).scaleY(1f).setDuration(250).start()).start();
                break;
            case 13: // Pose para foto.
                fox.setEmotion("feliz");
                buddy.setEmotion("feliz");
                fox.animate().rotationBy(-8).setDuration(220)
                        .withEndAction(() -> fox.animate().rotationBy(8).setDuration(220).start()).start();
                buddy.animate().rotationBy(8).setDuration(220)
                        .withEndAction(() -> buddy.animate().rotationBy(-8).setDuration(220).start()).start();
                break;
            default:
                buddy.animate().rotationBy(360).setDuration(650).start();
                fox.animate().rotationBy(-360).setDuration(650).start();
                break;
        }
        addBondPoints(1);
        remember("Os mascotes tiveram um momento social: " + moments[index]);
    }

    private void showWorldEvent(String message) {
        if (speech != null) {
            speech.setText(message);
            speech.setVisibility(View.VISIBLE);
            lastPhraseAt = System.currentTimeMillis();
        }
        if (fox != null) {
            fox.setEmotion("animado");
            fox.animate().cancel();
            fox.animate().rotationBy(18f).scaleX(1.12f).scaleY(1.12f)
                    .setDuration(260L).withEndAction(() -> {
                        if (fox != null) fox.animate().rotationBy(-18f)
                                .scaleX(1f).scaleY(1f).setDuration(260L).start();
                    }).start();
        }
        if (buddy != null) {
            buddy.setEmotion("feliz");
            buddy.animate().cancel();
            buddy.animate().translationY(-dp(20)).setDuration(280L)
                    .withEndAction(() -> buddy.animate().translationY(0).setDuration(280L).start()).start();
        }
        addBondPoints(2);
        remember("Evento do mundo vivo: " + message);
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
                fox.setAccessory(p.getString("pet_accessory", "none"));
                resizePet(p.getInt("fox_size", 120));
                if (buddy != null) {
                    String[] friends = {"gato", "coelho", "ursinho", "raposa"};
                    String selected = p.getString("pet_type", "raposa");
                    String friend = "gato";
                    for (String candidate : friends) if (!candidate.equals(selected)) { friend = candidate; break; }
                    buddy.setAnimal(friend);
                    buddy.setAccessory(p.getString("pet_accessory", "none"));
                }
                if (nowBuddyDue()) {
                    lastBuddyAt = System.currentTimeMillis();
                    showBuddyMoment();
                }
            }
            long specialAt = p.getLong("pet_special_at", 0L);
            if (specialAt > lastSpecialEventAt) {
                lastSpecialEventAt = specialAt;
                showWorldEvent(p.getString("pet_special_message", "Evento surpresa! 🐾"));
            }
            long nowForWorld = System.currentTimeMillis();
            if (p.getBoolean("world_events_enabled", true)
                    && nowForWorld - lastWorldEventAt > 210000L) {
                lastWorldEventAt = nowForWorld;
                String[] events = {
                        "O sol apareceu! Os mascotes estão cheios de energia! ☀️",
                        "Parece que vai chover... hora de brincar dentro de casa! ☔",
                        "Pausa para um lanchinho imaginário! 🍓",
                        "Os mascotes inventaram uma competição de pulinhos! 🐾",
                        "Um momento tranquilo para descansar juntinhos. 🌙",
                        "Uma estrelinha cadente! Faça um pedido! ✨",
                        "Dia de festa no mundinho PixelPal! 🎊"
                };
                int eventIndex = (int) ((nowForWorld / 210000L) % events.length);
                showWorldEvent(events[eventIndex]);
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
            float startX, startY, lastX, lastY, flingX, flingY;
            int originalX, originalY;
            long lastMoveAt;
            boolean dragged;

            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        stopBallMotion();
                        lastPetInteractionAt = System.currentTimeMillis();
                        startX = lastX = event.getRawX();
                        startY = lastY = event.getRawY();
                        lastMoveAt = event.getEventTime();
                        flingX = flingY = 0f;
                        originalX = params.x;
                        originalY = params.y;
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startX;
                        float dy = event.getRawY() - startY;
                        long moveAt = event.getEventTime();
                        long elapsed = Math.max(1L, moveAt - lastMoveAt);
                        flingX = (event.getRawX() - lastX) * 16.7f / elapsed;
                        flingY = (event.getRawY() - lastY) * 16.7f / elapsed;
                        lastX = event.getRawX();
                        lastY = event.getRawY();
                        lastMoveAt = moveAt;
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
                            // O gesto vira um lançamento: o mascote quica nas laterais,
                            // no topo e na base, como uma bolinha.
                            throwPet(-flingX, flingY);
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
        stopBallMotion();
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
