package com.pixelpal.focus;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.content.SharedPreferences;
import android.os.SystemClock;

public class AppInteractionService extends AccessibilityService {
    private long lastReactionAt;
    private String lastPackage = "";

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;
        CharSequence packageSequence = event.getPackageName();
        if (packageSequence == null) return;
        String packageName = packageSequence.toString();
        if (packageName.equals(getPackageName())
                || packageName.equals("com.android.systemui")
                || packageName.equals("android")
                || packageName.equals(lastPackage)) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastReactionAt < 10000L) return;
        lastReactionAt = now;
        lastPackage = packageName;
        String message = reactionFor(packageName);
        SharedPreferences prefs = getSharedPreferences("pixelpal_session", MODE_PRIVATE);
        long wallTime = System.currentTimeMillis();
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
    }

    private String reactionFor(String pkg) {
        String p = pkg.toLowerCase();
        if (p.contains("youtube") || p.contains("netflix") || p.contains("tiktok"))
            return "Opa, vídeo na área! Depois me conta o que vamos fazer. 🍿";
        if (p.contains("whatsapp") || p.contains("telegram") || p.contains("messenger"))
            return "Chegou a hora das conversas! Depois voltamos ao nosso foco. 💬";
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
