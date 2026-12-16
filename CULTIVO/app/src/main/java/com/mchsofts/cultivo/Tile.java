package com.mchsofts.cultivo;

import android.graphics.*;
import android.text.*;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import android.opengl.GLUtils;

// Offscreen rasterizer. StaticLayout shapes Arabic and handles mixed scripts.
final class Tile extends Actor {
    static final int BLUE=0xff003978, GOLD=0xffef9700, WHITE=-1, YELLOW=0xffffde52;
    final int w,h;
    Texture texture;
    String key;
    Tile(int x,int y,int width,int height){
        w=width; h=height;
        setBounds(x,1672-y-h,w,h);
        setOrigin(w/2f,h/2f);
    }
    interface Painter { void paint(Canvas canvas); }
    void update(String next,Painter painter){
        if(next.equals(key)) return;
        key=next;
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        painter.paint(new Canvas(image));
        if(texture==null){
            texture=new Texture(w,h,com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
            texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        }
        texture.bind();
        GLUtils.texImage2D(3553,0,image,0);
        image.recycle();
    }
    public void draw(Batch b,float alpha){
        b.setColor(1,1,1,alpha*getColor().a);
        b.draw(texture,getX(),getY(),w/2f,h/2f,w,h,getScaleX(),getScaleY(),0,0,0,w,h,false,false);
        b.setColor(1,1,1,1);
    }
    static void panel(Canvas c,int x,int y,int w,int h,int tone,boolean hex){
        Paint p=new Paint(3);
        Path path=new Path();
        if(hex){
            float d=Math.min(68,h*.41f);
            path.moveTo(x+7,y+h*.5f);path.lineTo(x+d,y+6);path.lineTo(x+w-d,y+6);
            path.lineTo(x+w-7,y+h*.5f);path.lineTo(x+w-d,y+h-6);path.lineTo(x+d,y+h-6);path.close();
        }else path.addRoundRect(x+6,y+6,x+w-6,y+h-6,40,40,Path.Direction.CW);
        p.setShader(new LinearGradient(0,y,0,y+h,new int[]{-1,tone,0xff020919,tone},new float[]{0,.12f,.62f,1},Shader.TileMode.CLAMP));
        p.setShadowLayer(10,0,2,tone);
        c.drawPath(path,p);
        p.clearShadowLayer();p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);
        p.setShader(new LinearGradient(x,y,x+w,y+h,new int[]{0xffa45500,-1,0xffffbd18,0xff934200,-1,0xffffcf48},null,Shader.TileMode.CLAMP));
        c.drawPath(path,p);
        p.setStrokeWidth(2);
        p.setShader(new LinearGradient(0,y,0,y+h,new int[]{-1,0x33ffffff,-1},null,Shader.TileMode.CLAMP));
        c.drawPath(path,p);
    }
    static void label(Canvas c,String s,int x,int y,int width,int height,int size,int color){
        TextPaint p=new TextPaint(3);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(color);p.setShadowLayer(4,0,3,0xff000011);
        StaticLayout layout;
        do{
            p.setTextSize(size--);
            layout=StaticLayout.Builder.obtain(s,0,s.length(),p,width)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build();
        }while(layout.getHeight()>height && size>5);
        c.save();c.translate(x,y+(height-layout.getHeight())*.5f);
        layout.draw(c);c.restore();
    }
}
