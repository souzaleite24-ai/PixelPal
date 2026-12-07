package com.pixelpal.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

public class PixelFoxView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String emotion = "feliz";
    private String animal = "raposa";
    private int evolutionStage = 1;
    private String accessory = "none";

    public void setEvolutionStage(int value) {
        int next = Math.max(1, Math.min(10, value));
        if (next != evolutionStage) {
            evolutionStage = next;
            invalidate();
        }
    }

    public PixelFoxView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setAccessory(String value) {
        if (value == null) return;
        accessory = value;
        invalidate();
    }

    public void setEmotion(String value) {
        if (value == null) return;
        String next = value.toLowerCase();
        if (!next.equals(emotion)) {
            emotion = next;
            invalidate();
        }
    }

    public void setAnimal(String value) {
        if (value == null) return;
        animal = value.toLowerCase();
        invalidate();
    }

    private void fill(Canvas c, int color, float shadow) {
        paint.setShader(null);
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        paint.clearShadowLayer();
        if (shadow > 0) paint.setShadowLayer(shadow, 0, shadow * .55f, 0x55351B24);
    }

    private void gradient(Canvas c, RectF r, int top, int bottom, float radius) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, top, bottom, Shader.TileMode.CLAMP));
        paint.clearShadowLayer();
        c.drawRoundRect(r, radius, radius, paint);
        paint.setShader(null);
    }

    private void oval(Canvas c, float l, float t, float r, float b, int color) {
        fill(c, color, 0);
        c.drawOval(l, t, r, b, paint);
    }

    private void path(Canvas c, Path path, int color) {
        fill(c, color, 0);
        c.drawPath(path, paint);
    }

    private void eye(Canvas c, float x, float y, boolean closed, boolean sleepy) {
        if (closed) {
            paint.setShader(null);
            paint.setColor(0xFF4B2630);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3.2f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            Path lid = new Path();
            lid.moveTo(x - 7, y);
            lid.quadTo(x, y + (sleepy ? 5 : 2), x + 7, y);
            c.drawPath(lid, paint);
            paint.setStyle(Paint.Style.FILL);
            return;
        }
        fill(c, 0xFF39232C, 1.5f);
        c.drawOval(x - 5.5f, y - 8, x + 5.5f, y + 8, paint);
        oval(c, x - 2.8f, y - 5.8f, x + .5f, y - 1.8f, Color.WHITE);
    }

    private void mouth(Canvas c, boolean smile, boolean surprised) {
        paint.setShader(null);
        paint.setColor(0xFF71313A);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        Path m = new Path();
        if (surprised) {
            paint.setStyle(Paint.Style.FILL);
            c.drawOval(60, 81, 68, 91, paint);
        } else {
            m.moveTo(64, 79);
            m.quadTo(64, smile ? 89 : 82, 57, smile ? 82 : 79);
            m.moveTo(64, 79);
            m.quadTo(64, smile ? 89 : 82, 71, smile ? 82 : 79);
            c.drawPath(m, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = Math.min(getWidth() / 128f, getHeight() / 128f);
        long now = SystemClock.uptimeMillis();
        boolean blink = (now % 4300) > 4050;
        boolean sleepy = emotion.equals("sono") || emotion.equals("pausa");
        boolean focused = emotion.equals("foco");
        boolean excited = emotion.equals("animado");
        boolean surprised = emotion.equals("surpreso");
        boolean angry = emotion.equals("bravo") || emotion.equals("irritado");

        // Saltinhos automáticos, mais frequentes no humor animado.
        float cycle = excited ? 1150f : (sleepy || focused ? 3200f : 2200f);
        float phase = (now % cycle) / cycle;
        float jump = 0f;
        if (!sleepy && phase < .38f) {
            jump = (float)Math.sin(Math.PI * phase / .38f) * (excited ? 25f : 17f);
        }
        float squash = 1f;
        if (!sleepy && phase > .34f && phase < .48f) {
            float land = (phase - .34f) / .14f;
            squash = 1f - (float)Math.sin(Math.PI * land) * .12f;
        }
        float stretch = 1f + (1f - squash) * .75f;
        float idleBob = sleepy ? (float)Math.sin(now / 650.0) * 1.2f
                : (float)Math.sin(now / 260.0) * 1.3f;

        canvas.save();
        canvas.translate((getWidth() - 128 * scale) / 2f, (getHeight() - 128 * scale) / 2f);
        canvas.scale(scale, scale);
        canvas.translate(0, idleBob - jump);
        canvas.translate(64, 64);
        canvas.scale(squash, stretch);
        canvas.translate(-64, -64);

        // Sombra acompanha o salto e diminui quando ela sobe.
        paint.setShader(new RadialGradient(64, 115 + jump * .35f, 34,
                new int[]{0x55351B24, 0x00351B24}, null, Shader.TileMode.CLAMP));
        canvas.drawOval(28 + jump * .35f, 103 + jump * .35f,
                100 - jump * .35f, 121 + jump * .35f, paint);
        paint.setShader(null);

        // Orelhas e silhueta variam conforme o bichinho escolhido.
        int furTop = animal.equals("gato") ? 0xFFBFC7D9
                : animal.equals("coelho") ? 0xFFF3DCE8
                : animal.equals("ursinho") ? 0xFFB98569 : 0xFFFFC477;
        int furBottom = animal.equals("gato") ? 0xFF727F9B
                : animal.equals("coelho") ? 0xFFE9B9CC
                : animal.equals("ursinho") ? 0xFF815541 : 0xFFD85D2D;
        if (animal.equals("coelho")) {
            oval(canvas, 29, 0, 55, 53, 0xFFF3DCE8);
            oval(canvas, 73, 0, 99, 53, 0xFFF3DCE8);
            oval(canvas, 36, 7, 48, 45, 0xFFFFAFC8);
            oval(canvas, 80, 7, 92, 45, 0xFFFFAFC8);
        } else if (animal.equals("ursinho")) {
            oval(canvas, 12, 20, 48, 57, furTop);
            oval(canvas, 80, 20, 116, 57, furTop);
            oval(canvas, 21, 29, 40, 48, 0xFFD99E83);
            oval(canvas, 88, 29, 107, 48, 0xFFD99E83);
        } else {
            Path leftEar = new Path();
            leftEar.moveTo(22, 48); leftEar.lineTo(27, 5); leftEar.quadTo(29, 0, 34, 8); leftEar.lineTo(53, 39); leftEar.close();
            path(canvas, leftEar, furBottom);
            Path rightEar = new Path();
            rightEar.moveTo(75, 39); rightEar.lineTo(96, 7); rightEar.quadTo(102, 0, 103, 9); rightEar.lineTo(107, 51); rightEar.close();
            path(canvas, rightEar, furBottom);
            Path innerL = new Path();
            innerL.moveTo(29, 36); innerL.lineTo(31, 13); innerL.lineTo(44, 38); innerL.close();
            path(canvas, innerL, animal.equals("gato") ? 0xFFFFC3D3 : 0xFFFFB0A0);
            Path innerR = new Path();
            innerR.moveTo(84, 37); innerR.lineTo(98, 14); innerR.lineTo(99, 39); innerR.close();
            path(canvas, innerR, animal.equals("gato") ? 0xFFFFC3D3 : 0xFFFFB0A0);
        }

        // Cabeça com luz e volume
        RectF head = new RectF(13, 27, 115, 111);
        fill(canvas, furTop, 5);
        paint.setShader(new LinearGradient(18, 28, 108, 108,
                new int[]{furTop, animal.equals("raposa") ? 0xFFFF963F : furTop,
                        furBottom}, new float[]{0f, .58f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawOval(head, paint);
        paint.setShader(null);
        paint.clearShadowLayer();

        // Bochechas e focinho creme
        int muzzle = animal.equals("gato") ? 0xFFF0F1F7
                : animal.equals("coelho") ? 0xFFFFF0F5
                : animal.equals("ursinho") ? 0xFFE9C9B4 : 0xFFFFE4C0;
        oval(canvas, 20, 65, 59, 98, muzzle);
        oval(canvas, 69, 65, 108, 98, muzzle);
        oval(canvas, 43, 68, 85, 101, animal.equals("gato") ? 0xFFFFFFFF : 0xFFFFF0D9);
        oval(canvas, 54, 70, 74, 85, animal.equals("gato") ? 0xFFFFA8BF : 0xFFFFD9B0);

        // Brilho lateral para dar aparência de pelúcia 3D
        paint.setShader(new RadialGradient(38, 43, 42,
                new int[]{0x66FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawOval(16, 29, 112, 108, paint);
        paint.setShader(null);

        // Sobrancelhas expressivas
        paint.setColor(0xFF8A432C);
        paint.setStrokeWidth(3);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        if (focused) {
            canvas.drawLine(34, 47, 51, 51, paint);
            canvas.drawLine(77, 51, 94, 47, paint);
        } else if (angry) {
            canvas.drawLine(34, 49, 51, 44, paint);
            canvas.drawLine(77, 44, 94, 49, paint);
        } else if (surprised) {
            canvas.drawArc(34, 38, 53, 50, 180, 180, false, paint);
            canvas.drawArc(75, 38, 94, 50, 180, 180, false, paint);
        } else {
            canvas.drawArc(34, 43, 52, 52, 190, 150, false, paint);
            canvas.drawArc(76, 43, 94, 52, 200, 150, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);

        // Olhos mudam conforme o humor
        eye(canvas, 43, 59, blink || sleepy, sleepy);
        eye(canvas, 85, 59, blink || sleepy, sleepy);
        if (focused) {
            oval(canvas, 39, 55, 47, 64, 0xFF39232C);
            oval(canvas, 81, 55, 89, 64, 0xFF39232C);
        }

        // Bochechas rosadas
        oval(canvas, 23, 75, 39, 83, 0x66F07883);
        oval(canvas, 89, 75, 105, 83, 0x66F07883);

        // Nariz e sorriso
        Path nose = new Path();
        nose.moveTo(58, 75); nose.quadTo(64, 70, 70, 75);
        nose.quadTo(69, 82, 64, 82); nose.quadTo(59, 82, 58, 75);
        path(canvas, nose, animal.equals("gato") || animal.equals("coelho") ? 0xFFFF8FAF : 0xFF59313A);
        mouth(canvas, !focused && !sleepy && !angry, surprised);
        if (angry) {
            paint.setShader(null);
            paint.setColor(0xFFE94B5B);
            paint.setTextSize(19);
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            canvas.drawText("💢", 91, 27, paint);
            paint.setTextSize(10);
            canvas.drawText("TOC!", 7, 70, paint);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
        }

        // Pequena língua quando está animada
        if (excited) oval(canvas, 60, 83, 69, 92, 0xFFFF7185);

        // Estrelinhas e pequenos rastros durante o pulo.
        if (jump > 3f) {
            float sparkle = (float)Math.sin(now / 75.0) * 3f;
            paint.setShader(null);
            paint.setColor(0xFFFFD76A);
            paint.setTextSize(13);
            canvas.drawText("✦", 13, 79 + sparkle, paint);
            canvas.drawText("✧", 101, 91 - sparkle, paint);
            canvas.drawText("•", 23, 99, paint);
            canvas.drawText("•", 98, 102, paint);
        }

        // A evolução acrescenta brilho e pequenas estrelas ao companheiro.
        if (evolutionStage >= 3) {
            paint.setShader(null);
            paint.setColor(evolutionStage >= 7 ? 0xFFFFD76A : 0xFF9EEBFF);
            paint.setTextSize(12 + evolutionStage);
            canvas.drawText(evolutionStage >= 7 ? "♛" : "✦", 91, 20, paint);
            if (evolutionStage >= 5) {
                canvas.drawText("✧", 13, 57, paint);
                canvas.drawText("✧", 105, 101, paint);
            }
        }

        // Brilhinhos flutuantes
        if (excited || emotion.equals("feliz")) {
            paint.setColor(0xFFFFD76A);
            paint.setTextSize(15);
            canvas.drawText("✦", 8, 34, paint);
            canvas.drawText("✧", 105, 66, paint);
        }
        if (sleepy) {
            paint.setColor(0xFF8C9BCB);
            paint.setTextSize(14);
            canvas.drawText("z", 100, 25, paint);
            canvas.drawText("z", 109, 15, paint);
        }

        // Acessórios cosméticos escolhidos pelo usuário.
        paint.setShader(null);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        paint.setTextSize(22);
        if ("bow".equals(accessory)) {
            paint.setColor(0xFFFF72B6);
            canvas.drawText("🎀", 88, 36, paint);
        } else if ("crown".equals(accessory)) {
            paint.setColor(0xFFFFD34E);
            canvas.drawText("♛", 91, 25, paint);
        } else if ("glasses".equals(accessory)) {
            paint.setColor(0xFF26364D);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3.5f);
            canvas.drawCircle(43, 59, 9, paint);
            canvas.drawCircle(85, 59, 9, paint);
            canvas.drawLine(52, 59, 76, 59, paint);
            paint.setStyle(Paint.Style.FILL);
        } else if ("party".equals(accessory)) {
            paint.setColor(0xFFFF8A45);
            canvas.drawText("🎉", 91, 31, paint);
        } else if ("scarf".equals(accessory)) {
            paint.setColor(0xFF55B9E8);
            paint.setStrokeWidth(7);
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(42, 101, 87, 101, paint);
            canvas.drawLine(76, 101, 70, 115, paint);
        }
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.restore();
        postInvalidateDelayed(90);
    }
}
