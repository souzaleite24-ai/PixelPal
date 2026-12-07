package com.pixelpal.focus;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

public class AppInteractionService extends AccessibilityService {
    private long lastReactionAt;
    private String lastPackage = "";
    private long lastActionAt;
    private long lastInteractionReactionAt;
    private String lastActionKey = "";
    private long lastScreenAnalysisAt;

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

        // A captura é opcional e limitada aos aplicativos escolhidos pelo usuário.
        // Campos editáveis/senhas são ignorados; trechos passam por filtros básicos e ficam locais.
        if (prefs.getBoolean("screen_reading_enabled", false)
                && isCaptureAppAllowed(prefs, packageName)
                && (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                || type == AccessibilityEvent.TYPE_VIEW_SCROLLED
                || type == AccessibilityEvent.TYPE_VIEW_CLICKED)) {
            analyzeVisibleText(prefs, now, packageName);
        }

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
        SharedPreferences.Editor editor = prefs.edit().putString("interaction_log", updated.toString());
        // Reações ocasionais e genéricas: não acessam o texto nem o conteúdo do aplicativo.
        if (now - lastInteractionReactionAt >= 12000L) {
            lastInteractionReactionAt = now;
            editor.putString("external_event_message", reactionForAction(action))
                    .putLong("external_event_at", wallTime);
        }
        editor.apply();
    }

    private void analyzeVisibleText(SharedPreferences prefs, long now, String packageName) {
        if (now - lastScreenAnalysisAt < 15000L) return;
        String pkg = packageName.toLowerCase();
        // Evita analisar telas de autenticação, bancos, carteiras e gerenciadores de senhas.
        if (pkg.contains("bank") || pkg.contains("banco") || pkg.contains("wallet")
                || pkg.contains("password") || pkg.contains("authenticator")
                || pkg.contains("gerenciador") || pkg.contains("inputmethod")
                || pkg.contains("keyboard") || pkg.contains("latinime")
                || pkg.contains("swiftkey") || pkg.contains("gboard")) return;

        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return;
            StringBuilder visible = new StringBuilder();
            collectVisibleText(root, visible, 0, new int[]{0});
            if (visible.length() < 12) return;

            // Classificação local e genérica: o texto bruto não sai deste método.
            saveVisibleTextSnippet(prefs, packageName, visible.toString(), System.currentTimeMillis());
            String content = visible.toString().toLowerCase(java.util.Locale.ROOT);
            String reaction = classifyVisibleText(content);
            if (reaction != null) {
                lastScreenAnalysisAt = now;
                prefs.edit().putString("external_event_message", reaction)
                        .putLong("external_event_at", System.currentTimeMillis()).apply();
            }
        } catch (Exception ignored) {
        } finally {
            if (root != null) root.recycle();
        }
    }

    private void collectVisibleText(AccessibilityNodeInfo node, StringBuilder out,
                                    int depth, int[] visited) {
        if (node == null || depth > 12 || visited[0]++ > 120 || out.length() >= 2500) return;
        // Nunca coleta conteúdo de campos de edição, inclusive campos de senha.
        if (node.isPassword() || node.isEditable()) return;
        if (node.isVisibleToUser()) {
            CharSequence value = node.getText();
            if (value != null && value.length() > 0) {
                if (out.length() > 0) out.append(' ');
                int remaining = 2500 - out.length();
                out.append(value.length() > remaining ? value.subSequence(0, remaining) : value);
            }
        }
        int children = Math.min(node.getChildCount(), 40);
        for (int i = 0; i < children && out.length() < 2500; i++) {
            AccessibilityNodeInfo child = null;
            try {
                child = node.getChild(i);
                if (child != null) collectVisibleText(child, out, depth + 1, visited);
            } catch (Exception ignored) {
            } finally {
                if (child != null) child.recycle();
            }
        }
    }


    private boolean isCaptureAppAllowed(SharedPreferences prefs, String packageName) {
        String allowed = prefs.getString("screen_text_apps", "");
        if (allowed.isEmpty()) return false;
        for (String item : allowed.split(",")) {
            if (packageName.equals(item.trim())) return true;
        }
        return false;
    }

    private void saveVisibleTextSnippet(SharedPreferences prefs, String packageName,
                                        String raw, long timestamp) {
        String safe = raw.replaceAll("(?i)[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", "[e-mail ocultado]")
                .replaceAll("\\b\\d{11}\\b", "[número ocultado]")
                .replaceAll("\\b\\d{4,}\\b", "[número ocultado]")
                .replaceAll("(?i)(senha|password|token|código|codigo)\\s*[:=]?\\s*\\S+", "$1 [ocultado]");
        safe = safe.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        if (safe.length() < 12) return;
        if (safe.length() > 500) safe = safe.substring(0, 500);
        String history = prefs.getString("screen_text_log", "");
        String[] old = history.isEmpty() ? new String[0] : history.split("\\n");
        StringBuilder out = new StringBuilder();
        int start = Math.max(0, old.length - 39);
        for (int i = start; i < old.length; i++) {
            if (!old[i].isEmpty()) out.append(old[i]).append('\n');
        }
        out.append(timestamp).append('|').append(packageName).append('|').append(safe);
        prefs.edit().putString("screen_text_log", out.toString()).apply();
    }

    private String classifyVisibleText(String text) {
        if (text.matches("(?s).*\\b(prova|atividade|lição|licao|estudo|matéria|materia|aula|exercício|exercicio|escola)\\b.*"))
            return "Encontrei conteúdo de estudo na tela. Quer uma ajudinha para manter o foco? 📚";
        if (text.matches("(?s).*\\b(tarefa|projeto|reunião|reuniao|prazo|documento|trabalho|planilha)\\b.*"))
            return "Parece que você está cuidando de uma tarefa. Um passo de cada vez! ✨";
        if (text.matches("(?s).*\\b(receita|ingredientes|cozinhar|preparo|forno)\\b.*"))
            return "Tem algo gostoso sendo planejado por aí? 🍓";
        if (text.matches("(?s).*\\b(notícia|noticia|artigo|reportagem|pesquisa)\\b.*"))
            return "Hora de aprender algo novo! Continue explorando. 🔎";
        return "Estou acompanhando sua atividade na tela. Se precisar, estou aqui! 🐾";
    }

    private String reactionForAction(String action) {
        if ("rolagem".equals(action)) {
            String[] lines = {
                    "Está explorando bastante coisa! 🐾",
                    "Calma, uma coisa de cada vez. Estou aqui! 💗",
                    "Passeando pela tela? Não esquece de descansar os olhos! 👀"
            };
            return lines[(int) (System.currentTimeMillis() % lines.length)];
        }
        if ("toque_longo".equals(action)) return "Hmm, encontrou alguma opção interessante? 🧐";
        if ("selecao".equals(action)) return "Boa escolha! Vou acompanhar daqui. ✨";
        return "Vi que você está interagindo com o aplicativo. Estou aqui com você! 🐾";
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
