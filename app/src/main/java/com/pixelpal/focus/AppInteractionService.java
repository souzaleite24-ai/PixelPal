package com.pixelpal.focus;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.content.SharedPreferences;
import android.os.SystemClock;

public class AppInteractionService extends AccessibilityService {
    private long lastReactionAt;
    private String lastPackage = "";
    private long lastActionAt;
    private String lastActionKey = "";

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        CharSequence packageSequence = event.getPackageName();
        if (packageSequence == null) return;
        String packageName = packageSequence.toString();
        if (packageName.equals(getPackageName())
                || packageName.equals("com.android.systemui")
                || packageName.equals("android")) return;

        int type = event.getEventType();
        long now = SystemClock.elapsedRealtime();
        long wallTime = System.currentTimeMillis();
        SharedPreferences prefs = getSharedPreferences("pixelpal_session", MODE_PRIVATE);

        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (packageName.equals(lastPackage) || now - lastReactionAt < 2500L) return;
            lastReactionAt = now;
            lastPackage = packageName;
            String message = reactionFor(packageName);
            String history = prefs.getString("activity_log", "");
            String entry = wallTime + "|" + packageName;
            String[] oldEntries = history.isEmpty() ? new String[0] : history.split("\\n");
            StringBuilder updated = new StringBuilder();
            int start = Math.max(0, oldEntries.length - 299);
            for (int i = start; i < oldEntries.length; i++) {
                if (!oldEntries[i].isEmpty()) updated.append(oldEntries[i]).append('\n');
            }
            updated.append(entry);
            prefs.edit().putString("activity_log", updated.toString())
                    .putString("external_event_message", message)
                    .putLong("external_event_at", wallTime).apply();
            return;
        }

        String action = actionName(type);
        if (action == null) return;
        String key = packageName + "|" + action;
        if (key.equals(lastActionKey) && now - lastActionAt < 1200L) return;
        lastActionKey = key;
        lastActionAt = now;

        // Guarda somente a categoria da ação. Nunca lê texto, campos digitados ou conteúdo da tela.
        String history = prefs.getString("interaction_log", "");
        String entry = wallTime + "|" + packageName + "|" + action;
        String[] oldEntries = history.isEmpty() ? new String[0] : history.split("\\n");
        StringBuilder updated = new StringBuilder();
        int start = Math.max(0, oldEntries.length - 599);
        for (int i = start; i < oldEntries.length; i++) {
            if (!oldEntries[i].isEmpty()) updated.append(oldEntries[i]).append('\n');
        }
        updated.append(entry);
        prefs.edit().putString("interaction_log", updated.toString()).apply();
    }

    private String actionName(int type) {
        if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) return "toque";
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) return "rolagem";
        if (type == AccessibilityEvent.TYPE_VIEW_SELECTED) return "selecao";
        if (type == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) return "toque_longo";
        return null;
    }

    private String reactionFor(String pkg) {
        String p = pkg.toLowerCase();
        if (p.contains("youtube") || p.contains("netflix") || p.contains("tiktok")) {
            String[] lines = {"Achou um vídeo interessante? Depois me mostra! 🍿", "Sessão de vídeos, hein? Vou ficar por aqui te esperando. 😸", "Esse vídeo parece estar prendendo sua atenção!"};
            return lines[(int) (System.currentTimeMillis() % lines.length)];
        }
        if (p.contains("whatsapp") || p.contains("telegram") || p.contains("messenger")) {
            String[] lines = {"Pode responder com calma, eu fico aqui fazendo companhia. 💬", "Visita aos amigos? Depois volta pra me contar! 🐾", "Prometo não interromper a conversa. Só não some de mim! 💗"};
            return lines[(int) (System.currentTimeMillis() % lines.length)];
        }
        if (p.contains("chrome") || p.contains("browser") || p.contains("firefox"))
            return "Explorando a internet? Boa descoberta! Só não se perca por lá. 🌐";
        if (p.contains("game") || p.contains("play") || p.contains("roblox"))
            return "Partiu diversão! Quando terminar, tem missão esperando. 🎮";
        if (p.contains("docs") || p.contains("office") || p.contains("classroom")
                || p.contains("notion") || p.contains("education"))
            return "Modo produtividade detectado! Arrasa nessa tarefa. 📚";
        return "Novo aplicativo aberto! Estou aqui com você. 🐾";
    }
    @Override public void onInterrupt() { }
}
