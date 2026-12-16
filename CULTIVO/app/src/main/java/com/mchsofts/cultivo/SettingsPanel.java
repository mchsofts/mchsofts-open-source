package com.mchsofts.cultivo;

import android.graphics.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.*;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.*;
import static com.mchsofts.cultivo.Tile.*;

final class SettingsPanel extends Group {
    private static final String[] KEYS={"music","sound","voice","applause"};
    private static final String[] TITLES={"موسيقى المسرح","المؤثرات الصوتية","التعليق الصوتي","تصفيق الجمهور"};
    private static final int[] DEFAULTS={30,70,80,25};
    private static final int CARD_W=836, CARD_H=1220;
    private final MainGame app;
    private final Group card=new Group();
    private final Tile[] rows=new Tile[4], tracks=new Tile[4];
    private final Tile frame,aboutRow,done,reset;
    private long sample=-1;

    SettingsPanel(MainGame app){
        this.app=app;
        setVisible(false);
        addActor(card);
        card.setSize(CARD_W,CARD_H);card.setOrigin(CARD_W/2f,CARD_H/2f);
        frame=tile(0,0,CARD_W,CARD_H);
        for(int i=0;i<4;i++){
            int n=i;
            Tile row=rows[i]=tile(48,170+i*190,740,174);
            Tile track=tracks[i]=tile(70,254+i*190,696,80);
            app.press.bindStyled(row,0,79,740,95,4,4,PressEffect.Shape.ROUNDED,false,.58f,.88f,1f,this::isVisible,false,()->{
                boolean on=!enabled(n);
                app.player.putBoolean(KEYS[n],on);
                if(on&&level(n)==0)app.player.putInteger(KEYS[n]+"Level",DEFAULTS[n]);
                apply(n);
            });
            track.addListener(new InputListener(){
                public boolean touchDown(InputEvent e,float x,float y,int p,int b){
                    if(p!=0)return false;
                    set(x);return true;
                }
                public void touchDragged(InputEvent e,float x,float y,int p){set(x);}
                public void touchUp(InputEvent e,float x,float y,int p,int b){
                    if(e.isTouchFocusCancel())app.player.flush();
                    else apply(n);
                }
                void set(float x){
                    int value=5*MathUtils.clamp(Math.round((x-120)*20/548),0,20);
                    if(value==level(n)&&enabled(n)==(value>0))return;
                    app.player.putInteger(KEYS[n]+"Level",value).putBoolean(KEYS[n],value>0);
                    drawRow(n);
                    if(n==0)app.mix();
                    if(n==3&&app.applauseLeft>0)app.updateApplause(0);
                }
            });
        }
        aboutRow=tile(48,936,740,108);
        app.press.bindStyled(aboutRow,0,0,aboutRow.w,aboutRow.h,4,4,PressEffect.Shape.ROUNDED,true,1f,.88f,.48f,this::isVisible,false,()->{
            close();
            app.panels.openAbout();
        });
        done=tile(386,1072,395,108);
        reset=tile(55,1072,303,108);
        button(done,true,this::close);
        button(reset,false,()->{
            stopSamples();
            for(int i=0;i<4;i++)
                app.player.putBoolean(KEYS[i],true).putInteger(KEYS[i]+"Level",DEFAULTS[i]);
            app.player.flush();app.mix();redraw();
        });
        addListener(new InputListener(){
            public boolean touchDown(InputEvent e,float x,float y,int p,int b){
                if(p!=0||!isVisible())return false;
                boolean inside=x>=card.getX()&&x<=card.getX()+card.getWidth()
                    &&y>=card.getY()&&y<=card.getY()+card.getHeight();
                if(!inside)close();
                return true;
            }
        });
    }
    private Tile tile(int x,int top,int w,int h){
        Tile t=new Tile(0,0,w,h);t.setPosition(x,CARD_H-top-h);
        card.addActor(t);app.tiles.add(t);return t;
    }
    private void button(Tile t,boolean gold,Runnable action){
        app.press.bindStyled(t,0,0,t.w,t.h,6,6,PressEffect.Shape.PILL,true,
            gold?1f:.58f,gold?.90f:.88f,gold?.52f:1f,this::isVisible,false,action);
    }
    private int level(int n){return app.player.getInteger(KEYS[n]+"Level",DEFAULTS[n]);}
    private boolean enabled(int n){
        return app.player.getBoolean(KEYS[n],true);
    }
    float volume(int n){return enabled(n)?level(n)*.01f:0;}
    private void stopSamples(){
        if(sample!=-1)app.assets.get("good.wav",com.badlogic.gdx.audio.Sound.class).stop(sample);
        sample=-1;
        if(app.applauseLeft>0){app.applause.stop();app.applauseLeft=0;}
    }
    private void apply(int n){
        app.player.flush();drawRow(n);stopSamples();app.mix();
        if(volume(n)==0)return;
        if(n==1)app.play("click");
        if(n==2)sample=app.assets.get("good.wav",com.badlogic.gdx.audio.Sound.class).play(volume(n));
        if(n==3)app.clap(1.6f);
    }
    void position(float w,float h){
        setSize(w,h);
        float scale=Math.min(1f,Math.min((w-32f)/CARD_W,(h-64f)/CARD_H));
        card.setScale(scale);
        card.setPosition((w-CARD_W)/2f,(h-CARD_H)/2f);
    }
    public void draw(Batch b,float alpha){
        b.setColor(.005f,.012f,.065f,.83f);
        b.draw(app.lights.pixel,0,0,getWidth(),getHeight());
        b.setColor(1,1,1,1);super.draw(b,alpha);
    }
    void open(){
        app.press.reset();
        app.modal="settings";redraw();setVisible(true);toFront();app.press.toFront();
        Gdx.input.setCatchKey(Input.Keys.BACK,true);
        app.updateBackIntercept();
        app.stage.setKeyboardFocus(this);
        float targetScale=Math.min(1f,Math.min((getWidth()-32f)/CARD_W,(getHeight()-64f)/CARD_H));
        card.clearActions();card.setScale(targetScale*.94f);card.getColor().a=0;
        card.addAction(parallel(fadeIn(.15f),scaleTo(targetScale,targetScale,.2f,com.badlogic.gdx.math.Interpolation.pow3Out)));
    }
    void close(){
        stopSamples();app.stage.cancelTouchFocus();app.press.reset();
        Gdx.input.setCatchKey(Input.Keys.BACK,false);app.stage.setKeyboardFocus(null);
        setVisible(false);app.modal="";app.last=0;
        app.updateBackIntercept();
    }
    private static Paint fill(int color){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);return p;
    }
    private static Paint gradient(float h,int a,int b){
        Paint p=fill(a);p.setShader(new LinearGradient(0,0,0,h,a,b,Shader.TileMode.CLAMP));return p;
    }
    void redraw(){
        frame.update("frame",c->{
            c.drawRoundRect(5,5,CARD_W-5,CARD_H-5,64,64,gradient(CARD_H,0xffffedaa,0xffd78921));
            c.drawRoundRect(10,10,CARD_W-10,CARD_H-10,60,60,gradient(420,0xff173a85,0xff060f30));
            Paint line=fill(0xff5084d5);line.setStrokeWidth(2);
            c.drawLine(65,92,245,92,line);c.drawLine(591,92,771,92,line);
            label(c,"✦",234,55,72,74,40,YELLOW);label(c,"✦",530,55,72,74,40,YELLOW);
            label(c,"الإعدادات",295,33,246,112,54,WHITE);
        });
        aboutRow.update("about_"+app.appVersion()+"_"+AppCredits.SITE,c->{
            c.drawRoundRect(0,0,740,108,28,28,fill(0xffb88930));
            c.drawRoundRect(2,2,738,106,26,26,gradient(108,0xff1c3673,0xff0c1c45));
            Paint text=fill(WHITE);text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextAlign(Paint.Align.RIGHT);text.setTextSize(32);
            c.drawText("حول اللعبة",704,48,text);
            Paint sub=fill(0xffffde70);sub.setTextAlign(Paint.Align.RIGHT);sub.setTextSize(22);
            c.drawText("\u200fالإصدار \u200e"+app.appVersion()+"  •  "+AppCredits.SITE,704,84,sub);
            c.drawRoundRect(26,26,184,82,24,24,fill(0x333cb5ff));
            Paint rim=fill(0xff5ecbff);rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(2f);
            c.drawRoundRect(26,26,184,82,24,24,rim);
            label(c,"عرض  ⓘ",30,28,150,52,25,0xff92e6ff);
        });
        done.update("done",c->{
            c.drawRoundRect(4,4,391,104,46,46,fill(0xffffefb9));
            c.drawRoundRect(8,8,387,100,42,42,gradient(104,0xffffed87,0xffef9207));
            label(c,"تم",0,0,395,106,43,0xff101530);
        });
        reset.update("reset",c->{
            c.drawRoundRect(4,4,299,104,45,45,fill(0xff547cc0));
            c.drawRoundRect(7,7,296,101,42,42,fill(0xff122452));
            label(c,"استعادة الافتراضي",8,0,287,108,29,WHITE);
        });
        for(int i=0;i<4;i++)drawRow(i);
    }
    private void drawRow(int i){
        boolean on=enabled(i);
        int value=on?level(i):0;
        rows[i].update(""+on,c->{
            c.drawRoundRect(0,0,740,174,32,32,fill(0xff304c85));
            c.drawRoundRect(2,2,738,172,30,30,gradient(174,0xff172f65,0xff0c1c43));
            Paint text=fill(WHITE);text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextAlign(Paint.Align.RIGHT);text.setTextSize(37);
            c.drawText(TITLES[i],702,65,text);
            c.drawRoundRect(34,24,142,80,28,28,fill(on?0xff1688ff:0xff435474));
            c.drawCircle(on?113:63,52,22,fill(WHITE));
            label(c,on?"مفعّل":"متوقف",150,18,120,67,26,on?0xff92e6ff:0xffc7d3ec);
        });
        tracks[i].update(""+value,c->{
            float k=120+548*value/100f;
            label(c,"\u200e"+value+"%",0,0,101,80,30,on?YELLOW:0xffa0b1ce);
            c.drawRoundRect(120,34,668,46,6,6,fill(0xff40547c));
            c.drawRoundRect(120,34,k,46,6,6,fill(YELLOW));
            c.drawCircle(k,40,25,fill(0x443cbaff));
            c.drawCircle(k,40,18,fill(on?YELLOW:0xff8194b8));
            c.drawCircle(k,40,10,fill(WHITE));
        });
    }
}

