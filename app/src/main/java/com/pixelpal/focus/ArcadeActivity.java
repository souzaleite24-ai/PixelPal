package com.pixelpal.focus;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Random;

public class ArcadeActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout root;
    private final Random random = new Random();
    private int round = 0, score = 0;
    private String currentGame = "";

    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable bg(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(16)); d.setStroke(dp(1), 0xFF494263); return d;
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(10), dp(10), dp(10), dp(10)); return t;
    }
    private void button(LinearLayout parent, String value, Runnable action) {
        TextView b = label(value, 15, Color.WHITE, true); b.setBackground(bg(0xFF302B49));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54)); p.topMargin = dp(8);
        parent.addView(b, p); b.setOnClickListener(v -> action.run());
    }
    private void heading(String value) {
        TextView t = label(value, 22, 0xFFFFC36D, true);
        root.addView(t, new LinearLayout.LayoutParams(-1, dp(64)));
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); prefs = getSharedPreferences("pixelpal_session", MODE_PRIVATE); showMenu();
    }
    private void base(String title) {
        ScrollView scroll = new ScrollView(this); scroll.setBackgroundColor(0xFF0F0E1D);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(24)); scroll.addView(root); setContentView(scroll);
        heading(title);
    }
    private void showMenu() {
        base("🎮 PIXELPAL ARCADE");
        int coins = prefs.getInt("arcade_coins", 0), xp = prefs.getInt("arcade_xp", 0);
        root.addView(label("🪙 " + coins + " moedas     ⭐ " + xp + " XP", 16, Color.WHITE, true));
        root.addView(label("Escolha uma brincadeira. Cada rodada concluída rende moedas e experiência!", 14, 0xFFC4BED6, false));
        String[] games = {
            "🟠 Arremesso de mascote", "🏁 Corrida dos mascotes", "🧸 Cuide do bichinho",
            "⚔️ Batalha de mascotes", "🗺️ Caça ao tesouro", "🎵 Desafio musical",
            "🧠 Memória dos animais", "🏀 Basquete dos mascotes", "🙈 Esconde-esconde",
            "✨ Evolução secreta"
        };
        for (String game : games) button(root, game, () -> startGame(game));
        button(root, "🏆 Minhas conquistas", this::showAchievements);
        button(root, "Voltar ao PixelPal", this::finish);
    }
    private void startGame(String game) {
        currentGame = game; round = 0; score = 0;
        base(game);
        String description;
        if (game.contains("Arremesso")) description = "Arraste e solte seu mascote na tela flutuante para fazê-lo quicar. Aqui, toque para lançar a bolinha!";
        else if (game.contains("Corrida")) description = "Toque rápido para seu mascote avançar. Complete 10 passos antes de cansar!";
        else if (game.contains("Cuide")) description = "Escolha cuidados para deixar seu bichinho feliz e saudável.";
        else if (game.contains("Batalha")) description = "Escolha uma ação estratégica para vencer três disputas amistosas.";
        else if (game.contains("tesouro")) description = "Escolha uma das três caixas. Uma esconde o tesouro!";
        else if (game.contains("musical")) description = "Repita a sequência de símbolos na ordem apresentada.";
        else if (game.contains("Memória")) description = "Memorize o animal secreto e escolha a resposta correta.";
        else if (game.contains("Basquete")) description = "Acerte cestas: cada arremesso é uma chance de marcar ponto.";
        else if (game.contains("Esconde")) description = "Encontre o mascote escondido entre três lugares.";
        else description = "Ganhe experiência para evoluir seu companheiro. Complete três desafios!";
        root.addView(label(description, 15, 0xFFC4BED6, false));
        nextRound();
    }
    private void nextRound() {
        // Recria somente o conteúdo da rodada, mantendo o cabeçalho.
        while (root.getChildCount() > 2) root.removeViewAt(2);
        if (round >= targetRounds()) { finishGame(); return; }
        root.addView(label("Rodada " + (round + 1) + "/" + targetRounds() + "   •   Pontos: " + score, 17, 0xFFFFC36D, true));
        if (currentGame.contains("Arremesso")) {
            button(root, "🚀 LANÇAR!", () -> result(true, "O mascote quicou!"));
        } else if (currentGame.contains("Corrida")) {
            button(root, "👟 Dar um passo", () -> { score++; result(true, "Boa! Seu mascote avançou."); });
        } else if (currentGame.contains("Cuide")) {
            String[] care = {"🍎 Dar comidinha", "🛁 Dar banho", "🎾 Brincar", "💤 Colocar para descansar"};
            for (String c : care) button(root, c, () -> result(true, "Seu bichinho adorou! 💕"));
        } else if (currentGame.contains("Batalha")) {
            String[] moves = {"🛡️ Defender", "✨ Usar magia", "💨 Desviar"};
            for (String m : moves) button(root, m, () -> result(random.nextBoolean(), "Disputa amistosa!"));
        } else if (currentGame.contains("tesouro")) {
            int treasure = random.nextInt(3);
            for (int i=0;i<3;i++) { final int choice=i; button(root, "📦 Baú " + (i+1), () -> result(choice==treasure, choice==treasure ? "Tesouro encontrado!" : "Baú vazio!")); }
        } else if (currentGame.contains("musical")) {
            String[] seq = {"🟣","🟡","🔵"};
            String secret = seq[random.nextInt(3)] + seq[random.nextInt(3)];
            root.addView(label("Memorize: " + secret, 24, Color.WHITE, true));
            button(root, "🟣 🟡", () -> result(secret.equals("🟣🟡"), "Sequência conferida!"));
            button(root, "🟡 🔵", () -> result(secret.equals("🟡🔵"), "Sequência conferida!"));
            button(root, "🔵 🟣", () -> result(secret.equals("🔵🟣"), "Sequência conferida!"));
        } else if (currentGame.contains("Memória")) {
            String[] animals={"🦊 Raposa","🐱 Gato","🐰 Coelho"};
            String secret=animals[random.nextInt(3)];
            root.addView(label("Animal secreto: " + secret, 22, Color.WHITE, true));
            for(String a:animals) button(root,a,()->result(secret.equals(a),"Memória testada!"));
        } else if (currentGame.contains("Basquete")) {
            button(root, "🏀 Arremessar", () -> result(random.nextInt(4)!=0, "Bola lançada!"));
        } else if (currentGame.contains("Esconde")) {
            int hidden=random.nextInt(3);
            for(int i=0;i<3;i++){ final int c=i; button(root, new String[]{"🌳 Árvore","🪨 Pedra","🏠 Casinha"}[i],()->result(c==hidden,"Procurando o mascote...")); }
        } else {
            button(root, "🌟 Completar desafio de amizade", () -> result(true, "Seu mascote ganhou experiência!"));
        }
        button(root, "Sair do jogo", this::showMenu);
    }
    private int targetRounds() { return currentGame.contains("Corrida") ? 10 : currentGame.contains("Cuide") ? 4 : 3; }
    private void result(boolean win, String message) {
        if (win) score++;
        round++;
        // A rodada mostra o resultado antes de avançar.
        while (root.getChildCount() > 2) root.removeViewAt(2);
        root.addView(label(message + (win ? "  +1 ponto" : " Tente a próxima!"), 18, Color.WHITE, true));
        button(root, round >= targetRounds() ? "Ver resultado" : "Próxima rodada", this::nextRound);
    }
    private void finishGame() {
        int earned = Math.max(5, score * 5);
        int xp = prefs.getInt("arcade_xp", 0) + score * 8 + 5;
        int coins = prefs.getInt("arcade_coins", 0) + earned;
        int wins = prefs.getInt("arcade_games_completed", 0) + 1;
        prefs.edit().putInt("arcade_xp", xp).putInt("arcade_coins", coins)
                .putInt("arcade_games_completed", wins).putInt("pet_xp", prefs.getInt("pet_xp",0)+score*2+5)
                .putInt("pet_level", Math.min(10, 1 + xp/100)).apply();
        base("🎉 Muito bem!");
        root.addView(label("Você terminou " + currentGame + "\nPontuação: " + score + "\n🪙 +" + earned + " moedas\n⭐ +" + (score*8+5) + " XP", 20, Color.WHITE, true));
        button(root, "Jogar novamente", () -> startGame(currentGame));
        button(root, "Voltar ao Arcade", this::showMenu);
    }
    private void showAchievements() {
        base("🏆 Conquistas");
        int completed=prefs.getInt("arcade_games_completed",0);
        root.addView(label("🎮 Primeira partida: " + (completed>=1 ? "desbloqueada" : "bloqueada"),16,Color.WHITE,false));
        root.addView(label("⭐ 5 partidas: " + (completed>=5 ? "desbloqueada" : "bloqueada"),16,Color.WHITE,false));
        root.addView(label("👑 10 partidas: " + (completed>=10 ? "desbloqueada" : "bloqueada"),16,Color.WHITE,false));
        button(root,"Voltar",this::showMenu);
    }
}
