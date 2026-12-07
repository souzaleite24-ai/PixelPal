package com.pixelpal.focus;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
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
    private final Handler handler = new Handler();
    private int round = 0, score = 0, streak = 0, raceProgress = 0, care = 50;
    private String currentGame = "";
    private boolean answered = false;
    private String[] memorySequence;
    private int memoryIndex = 0;
    private int coinsEarned = 0;

    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    // Visual retrô: blocos retos, contornos grossos e paleta de arcade 8-bit.
    private GradientDrawable shape(int color, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(0);
        d.setStroke(dp(3), stroke);
        return d;
    }
    private int adjust(int color, int delta) {
        return Color.rgb(Math.max(0,Math.min(255,Color.red(color)+delta)),
                Math.max(0,Math.min(255,Color.green(color)+delta)),
                Math.max(0,Math.min(255,Color.blue(color)+delta)));
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setLetterSpacing(0.035f);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(12), dp(10), dp(12), dp(10)); return t;
    }
    private void button(LinearLayout parent, String value, Runnable action) {
        TextView b = label(value, 16, Color.WHITE, true);
        b.setBackground(shape(0xFF183B3A,0xFF63E6BE)); b.setClickable(true);
        b.setElevation(0);
        b.setAllCaps(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(58));
        p.topMargin = dp(9); p.leftMargin=dp(2); p.rightMargin=dp(2); parent.addView(b,p);
        b.setOnClickListener(v -> { if (action != null) action.run(); });
    }
    private void heading(String value) {
        TextView t = label("▰ "+value+" ▰", 20, 0xFFFFD166, true);
        t.setBackground(shape(0xFF202A44,0xFFFFD166));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(76));
        p.bottomMargin=dp(10); root.addView(t,p);
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); getWindow().setStatusBarColor(0xFF101827);
        getWindow().setNavigationBarColor(0xFF101827);
        prefs=getSharedPreferences("pixelpal_session",MODE_PRIVATE); showMenu();
    }
    private void base(String title) {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(0xFF101827);
        scroll.setVerticalScrollBarEnabled(false);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14),dp(14),dp(14),dp(24));
        root.setBackgroundColor(0xFF101827); scroll.addView(root); setContentView(scroll);
        heading(title);
    }
    private void panel(String text) {
        TextView t=label(text,14,0xFFE5F7F2,false);
        t.setBackground(shape(0xFF202A44,0xFF4D648D));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(7); p.bottomMargin=dp(7); p.leftMargin=dp(2); p.rightMargin=dp(2);
        root.addView(t,p);
    }
    private void showMenu() {
        base("PIXELPAL ARCADE");
        panel("INSERT COIN  •  PLAYER 1  •  8-BIT MODE");
        int coins=prefs.getInt("arcade_coins",0), xp=prefs.getInt("arcade_xp",0);
        panel("🪙 "+coins+" moedas     ⭐ "+xp+" XP     🎯 "+prefs.getInt("arcade_games_completed",0)+" partidas");
        panel("Escolha um desafio! Faça sequências, bata recordes e ajude seu mascote a evoluir.");
        String[] games={"🟠 Arremesso de mascote","🏁 Corrida dos mascotes","🧸 Cuide do bichinho",
            "⚔️ Batalha de mascotes","🗺️ Caça ao tesouro","🎵 Desafio musical",
            "🧠 Memória dos animais","🏀 Basquete dos mascotes","🙈 Esconde-esconde","✨ Evolução secreta"};
        for(String game:games) button(root,game,()->startGame(game));
        button(root,"🏆 Minhas conquistas",this::showAchievements);
        button(root,"Voltar ao PixelPal",this::finish);
    }
    private String description() {
        if(currentGame.contains("Arremesso")) return "Aperte no momento certo para lançar. Acertos seguidos aumentam sua pontuação!";
        if(currentGame.contains("Corrida")) return "Toque para correr, mas controle o ritmo: avance até a linha de chegada!";
        if(currentGame.contains("Cuide")) return "Seu bichinho precisa de carinho. Escolha ações para equilibrar diversão, comida e descanso.";
        if(currentGame.contains("Batalha")) return "Duelo amigável de estratégia: cada escolha tem vantagem sobre outra.";
        if(currentGame.contains("tesouro")) return "Um dos três baús guarda moedas extras. Será que você encontra?";
        if(currentGame.contains("musical")) return "Observe a sequência e repita os símbolos na mesma ordem.";
        if(currentGame.contains("Memória")) return "Memorize os animais que aparecem e repita a sequência.";
        if(currentGame.contains("Basquete")) return "Faça cestas! Acerte para aumentar seu multiplicador de sequência.";
        if(currentGame.contains("Esconde")) return "O mascote mudou de esconderijo. Encontre-o!";
        return "Complete desafios para ganhar XP bônus e subir de nível.";
    }
    private void startGame(String game) {
        currentGame=game; round=0; score=0; streak=0; raceProgress=0; care=50; coinsEarned=0;
        answered=false; base(game); panel(description()); nextRound();
    }
    private void clearRound() { while(root.getChildCount()>2) root.removeViewAt(2); }
    private void status() {
        panel("Rodada "+(round+1)+"/"+targetRounds()+"     ⭐ Pontos: "+score+"     🔥 Sequência: "+streak);
    }
    private int targetRounds() {
        if(currentGame.contains("Corrida")) return 1;
        if(currentGame.contains("Cuide")) return 5;
        if(currentGame.contains("musical") || currentGame.contains("Memória")) return 3;
        return 4;
    }
    private void nextRound() {
        clearRound();
        if(round>=targetRounds()){finishGame();return;}
        answered=false; status();
        if(currentGame.contains("Arremesso")) {
            int target=2+random.nextInt(7);
            panel("A barra de força está subindo. Escolha a força ideal: "+target+"/10");
            for(int n=1;n<=10;n++){ final int power=n; button(root,"💥 Força "+n,()->{
                int diff=Math.abs(power-target); boolean win=diff<=1;
                result(win,win?"Arremesso perfeito! 🎯":"Força fora do ponto. Alvo: "+target+".");
            });}
        } else if(currentGame.contains("Corrida")) {
            panel("🏁 "+raceProgress+"/10 passos até a chegada");
            button(root,"👟 Correr!",()->{
                int advance=1+random.nextInt(3); raceProgress=Math.min(10,raceProgress+advance);
                score+=advance; if(raceProgress>=10) result(true,"Você cruzou a linha de chegada! 🏆");
                else { clearRound(); status(); panel("Você avançou "+advance+" passos! Faltam "+(10-raceProgress)+"."); button(root,"Continuar corrida",()->nextRaceStep()); }
            });
        } else if(currentGame.contains("Cuide")) {
            panel("💗 Bem-estar do bichinho: "+care+"/100");
            String[] acts={"🍎 Comidinha (+15)","🎾 Brincar (+20)","🛁 Banho (+10)","💤 Descansar (+15)"};
            int[] values={15,20,10,15};
            for(int i=0;i<acts.length;i++){final int j=i;button(root,acts[i],()->{
                care=Math.min(100,care+values[j]); score+=care>=70?2:1;
                result(true,care>=85?"Seu mascote está radiante! 🥰":"Ele está se sentindo melhor!");
            });}
        } else if(currentGame.contains("Batalha")) {
            int rival=random.nextInt(3);
            String[] moves={"🛡️ Defesa","✨ Magia","💨 Esquiva"};
            panel("O rival está preparando um ataque surpresa. Escolha sua jogada!");
            for(int i=0;i<3;i++){final int choice=i;button(root,moves[i],()->{
                boolean win=choice==rival || (choice+1)%3==rival;
                result(win,win?"Estratégia certeira! Você venceu o turno.":"O rival levou essa. Na próxima dá para virar!");
            });}
        } else if(currentGame.contains("tesouro")) {
            int treasure=random.nextInt(3);
            for(int i=0;i<3;i++){final int c=i;button(root,new String[]{"📦 Baú de madeira","🧰 Baú prateado","💎 Baú dourado"}[i],()->{
                boolean win=c==treasure; if(win) coinsEarned+=10;
                result(win,win?"TESOURO! +10 moedas bônus!":"Baú vazio! O tesouro estava em outro lugar.");
            });}
        } else if(currentGame.contains("musical") || currentGame.contains("Memória")) {
            if(memorySequence==null || round==0) {
                String[] symbols=currentGame.contains("musical")?new String[]{"🟣","🟡","🔵","🟢"}:new String[]{"🦊","🐱","🐰","🐻"};
                memorySequence=new String[round+2];
                for(int i=0;i<memorySequence.length;i++) memorySequence[i]=symbols[random.nextInt(symbols.length)];
            } else {
                String[] symbols=currentGame.contains("musical")?new String[]{"🟣","🟡","🔵","🟢"}:new String[]{"🦊","🐱","🐰","🐻"};
                memorySequence=new String[round+2];
                for(int i=0;i<memorySequence.length;i++) memorySequence[i]=symbols[random.nextInt(symbols.length)];
            }
            memoryIndex=0;
            panel("Memorize: "+join(memorySequence)+"\nDepois toque em começar.");
            button(root,"👀 Já memorizei!",()->memoryInput());
        } else if(currentGame.contains("Basquete")) {
            int target=1+random.nextInt(3);
            panel("A cesta vale "+target+" ponto(s). Mire e arremesse!");
            button(root,"🏀 ARREMESSAR!",()->{
                boolean win=random.nextInt(100)<65;
                if(win) score+=target;
                result(win,win?"CESTA! +"+target+" ponto(s)! 🏀":"A bola bateu no aro. Tente outra!");
            });
        } else if(currentGame.contains("Esconde")) {
            int hidden=random.nextInt(3);
            panel("Onde a raposinha está escondida?");
            for(int i=0;i<3;i++){final int c=i;button(root,new String[]{"🌳 Atrás da árvore","🪨 Atrás da pedra","🏠 Dentro da casinha"}[i],()->result(c==hidden,c==hidden?"Achou! A raposinha estava aqui! 🦊":"Ops! Não tem ninguém aqui."));}
        } else {
            String[] tasks={"Faça carinho no mascote","Encontre uma estrela da sorte","Dê um nome divertido ao seu pet","Compartilhe uma brincadeira"};
            panel(tasks[round%tasks.length]);
            button(root,"✨ Desafio concluído",()->result(true,"Amizade fortalecida! +1 coração 💜"));
        }
        button(root,"Sair do jogo",this::showMenu);
    }
    private String join(String[] a){StringBuilder s=new StringBuilder();for(String x:a)s.append(x).append("  ");return s.toString();}
    private void memoryInput() {
        clearRound(); status(); panel("Repita a sequência na ordem correta. ("+(memoryIndex+1)+"/"+memorySequence.length+")");
        String[] symbols=currentGame.contains("musical")?new String[]{"🟣","🟡","🔵","🟢"}:new String[]{"🦊","🐱","🐰","🐻"};
        for(String symbol:symbols) button(root,symbol,()->{
            if(answered)return;
            if(symbol.equals(memorySequence[memoryIndex])) {
                memoryIndex++;
                if(memoryIndex==memorySequence.length) result(true,"Sequência perfeita! Memória afiada! 🧠");
                else memoryInput();
            } else result(false,"Quase! A sequência era "+join(memorySequence));
        });
    }
    private void nextRaceStep() {
        if(raceProgress>=10){result(true,"Vitória na corrida!");return;}
        panel("🏁 "+raceProgress+"/10 passos");
        button(root,"👟 Avançar mais",()->{
            int a=1+random.nextInt(3);raceProgress=Math.min(10,raceProgress+a);score+=a;
            clearRound();status();panel("Você avançou "+a+" passos. Total: "+raceProgress+"/10.");
            if(raceProgress>=10) result(true,"Chegada! Você venceu! 🏆");
            else button(root,"Continuar",()->nextRaceStep());
        });
    }
    private void result(boolean win,String message) {
        if(answered)return; answered=true;
        if(win){score++;streak++;}else streak=0;
        round++;
        clearRound(); panel((win?"✅ ":"💫 ")+message);
        panel("Pontuação: "+score+"    "+(win?"🔥 Sequência: "+streak:"Tente recuperar sua sequência!"));
        button(root,round>=targetRounds()?"Ver resultado":"Próxima rodada",this::nextRound);
    }
    private void finishGame() {
        int earned=Math.max(5,score*5)+coinsEarned;
        int gainedXp=score*10+8;
        int xp=prefs.getInt("arcade_xp",0)+gainedXp;
        int completed=prefs.getInt("arcade_games_completed",0)+1;
        prefs.edit().putInt("arcade_xp",xp).putInt("arcade_coins",prefs.getInt("arcade_coins",0)+earned)
            .putInt("arcade_games_completed",completed).putInt("pet_xp",prefs.getInt("pet_xp",0)+score*3+5)
            .putInt("pet_level",Math.min(10,1+xp/100)).apply();
        base("FIM DE JOGO!");
        panel("Você terminou "+currentGame+"!\n⭐ Pontuação: "+score+"\n🪙 +"+earned+" moedas\n✨ +"+gainedXp+" XP\n"+(score>=targetRounds()?"Mandou muito bem! 🌟":"Boa partida! Tente bater seu recorde."));
        button(root,"🔁 Jogar novamente",()->startGame(currentGame));
        button(root,"🎮 Voltar ao Arcade",this::showMenu);
    }
    private void showAchievements() {
        base("CONQUISTAS");
        int n=prefs.getInt("arcade_games_completed",0);
        panel((n>=1?"🏅":"🔒")+" Primeira partida — "+n+"/1");
        panel((n>=5?"🥉":"🔒")+" Jogador dedicado — "+n+"/5 partidas");
        panel((n>=10?"🥇":"🔒")+" Lenda do Arcade — "+n+"/10 partidas");
        panel("⭐ XP total: "+prefs.getInt("arcade_xp",0)+"\n🪙 Moedas: "+prefs.getInt("arcade_coins",0));
        button(root,"Voltar",this::showMenu);
    }
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
