package com.pixelpal.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

public class PixelFoxView extends View {
    private final Paint p = new Paint();
    public PixelFoxView(Context c) { super(c); p.setAntiAlias(false); }
    private void block(Canvas c, int color, int x, int y, int w, int h, float s) { p.setColor(color); c.drawRect(x*s,y*s,(x+w)*s,(y+h)*s,p); }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas); float s = Math.min(getWidth()/32f,getHeight()/32f); canvas.save(); canvas.translate((getWidth()-32*s)/2,(getHeight()-32*s)/2);
        int orange=0xFFFF9F43, dark=0xFF713B35, cream=0xFFFFE5B8, black=0xFF292333, pink=0xFFFF8F9C, green=0xFF75C58A;
        block(canvas,dark,22,19,7,7,s); block(canvas,orange,23,17,6,6,s); block(canvas,cream,26,20,4,4,s);
        block(canvas,dark,7,4,6,7,s); block(canvas,orange,8,3,4,8,s); block(canvas,cream,9,5,2,4,s);
        block(canvas,dark,19,4,6,7,s); block(canvas,orange,20,3,4,8,s); block(canvas,cream,21,5,2,4,s);
        block(canvas,orange,6,8,20,14,s); block(canvas,orange,8,6,16,16,s);
        block(canvas,cream,8,15,7,6,s); block(canvas,cream,17,15,7,6,s); block(canvas,cream,12,17,8,5,s);
        block(canvas,black,11,12,2,2,s); block(canvas,black,20,12,2,2,s); block(canvas,pink,7,16,2,2,s); block(canvas,pink,23,16,2,2,s); block(canvas,black,15,17,2,2,s);
        block(canvas,orange,10,22,13,6,s); block(canvas,cream,12,25,8,3,s); block(canvas,green,10,22,13,3,s); block(canvas,green,20,23,4,5,s);
        block(canvas,dark,11,28,4,2,s); block(canvas,dark,19,28,4,2,s);
        canvas.restore();
    }
}
