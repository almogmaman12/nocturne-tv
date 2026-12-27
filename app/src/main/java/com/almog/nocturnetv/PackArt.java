package com.almog.nocturnetv;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;

/** Render once on app discovery. The original installed icon and private banner stay intact. */
final class PackArt {
    private PackArt() {}
    static Drawable draw(Resources resources,PackDesign design,String id,String label,Drawable original,boolean banner) {
        int w=banner?288:144,h=banner?162:144;
        Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(out);
        TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        p.setShader(new LinearGradient(0,0,w,h,design.left,design.right,Shader.TileMode.CLAMP));
        float radius=banner?19:34;
        RectF bounds=new RectF(0,0,w,h);
        Path mask=new Path();mask.addRoundRect(bounds,radius,radius,Path.Direction.CW);
        canvas.clipPath(mask);
        canvas.drawRect(bounds,p);
        p.setShader(null);
        p.setColor(0x26ffffff);
        if ("halo".equals(design.motif)) {
            p.setStyle(Paint.Style.STROKE);
            for (int i=0;i<5;i++) {
                p.setStrokeWidth(2+i*2);
                canvas.drawCircle(w*.9f,h*.03f,h*(.27f+i*.155f),p);
            }
            p.setStyle(Paint.Style.FILL);
        } else if ("ribbons".equals(design.motif)) {
            canvas.save();canvas.rotate(-32f,w*.5f,h*.5f);
            for (int i=0;i<4;i++) canvas.drawRoundRect(-w,h*(.15f+.25f*i),2*w,h*(.24f+.25f*i),5,5,p);
            canvas.restore();
        } else {
            for (int i=0;i<4;i++) canvas.drawRoundRect(w*(.35f+i*.17f),h*(.95f-i*.19f),w*1.2f,h*1.2f,22,22,p);
        }
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0x40ffffff);
        canvas.drawRoundRect(bounds,radius,radius,p);
        p.setStyle(Paint.Style.FILL);
        int markSize=banner?78:90;
        int cx=w/2,cy=banner?60:h/2;
        int tone=Color.rgb((Color.red(design.left)+Color.red(design.right))/2,
                (Color.green(design.left)+Color.green(design.right))/2,(Color.blue(design.left)+Color.blue(design.right))/2);
        int ink=ThemePalette.readable(design.ink,tone,4.5);
        String mark=design.markFor(id);
        boolean printed=false;
        if ("original".equals(mark) && original!=null) {
            Rect previous=new Rect(original.getBounds());
            canvas.save();
            try {
                original.setBounds(cx-markSize/2,cy-markSize/2,cx+markSize/2,cy+markSize/2);
                original.draw(canvas);printed=true;
            } catch (RuntimeException unavailable) { /* Unsupported icon drawables fall back to a letter. */ }
            finally {original.setBounds(previous);canvas.restore();}
        }
        p.setTextAlign(Paint.Align.CENTER);p.setColor(ink);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        if (!printed) {
            p.setTextSize(62);
            String symbol;
            switch(mark) {
                case "play":symbol="▶";break;
                case "music":symbol="♫";break;
                case "star":symbol="★";break;
                case "screen":symbol="▣";break;
                default:symbol=label.isEmpty()?"·":label.substring(0,label.offsetByCodePoints(0,1));
            }
            canvas.drawText(symbol,cx,cy-(p.ascent()+p.descent())/2,p);
        }
        if (banner) {
            p.setTextSize(26);
            String title=TextUtils.ellipsize(label,p,w-24,TextUtils.TruncateAt.END).toString();
            p.setShadowLayer(5,0,2,ThemePalette.luminance(ink)>.4?0x66000000:0x55ffffff);
            canvas.drawText(title,cx,137,p);
        }
        return new BitmapDrawable(resources,out);
    }
}
