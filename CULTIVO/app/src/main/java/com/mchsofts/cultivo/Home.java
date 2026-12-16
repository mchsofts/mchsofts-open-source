package com.mchsofts.cultivo;


import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.*;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import static com.mchsofts.cultivo.Tile.*;

final class Home extends Group {
    final MainGame app;
    final Texture art;
    final Tile profile=new Tile(0,0,130,46), wallet=new Tile(0,0,171,56);
    final Image top,bottom;
    Home(MainGame app){
        this.app=app;
        art=app.assets.get("home.png",Texture.class);
        art.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        top=piece(0,0,1024,1);
        bottom=piece(0,1535,1024,1);
        piece(0,0,1024,120);
        piece(0,120,1024,752);
        piece(0,872,1024,215);
        piece(0,1087,1024,207);
        piece(0,1294,1024,242);
        profile.setPosition(136,1536-101);
        wallet.setPosition(757,1536-92);
        for(Tile t:new Tile[]{profile,wallet}){
            app.tiles.add(t);addActor(t);
        }
        button(25,15,335,100,6,10,PressEffect.Shape.PILL,.58f,.88f,1f,this::edit);
        button(670,15,335,100,6,10,PressEffect.Shape.PILL,1f,.88f,.48f,()->app.message("رصيدك  "+app.player.getInteger("balance",0)+" نقطة\nتربح النقاط بالإجابات الصحيحة"));
        button(138,872,750,202,12,16,PressEffect.Shape.PILL,1f,.90f,.52f,app::startChallenge);
        for(int i=0;i<5;i++){
            int index=i;
            button(35+194*i,1090,180,190,6,8,PressEffect.Shape.ROUNDED,.62f,.88f,1f,()->menu(index));
        }
        button(82,1318,860,154,10,12,PressEffect.Shape.PILL,.78f,.66f,1f,()->app.panels.openAbout());
        update();
    }
    Image piece(int x,int y,int w,int h){
        Image image=new Image(new TextureRegion(art,x,y,w,h));
        image.setBounds(x,1536-y-h,w,h);addActor(image);return image;
    }
    void layoutFor(float w,float h){
        float s=Math.min(w/1024,h/1536);
        setScale(s);setPosition((w-1024*s)/2,(h-1536*s)/2);
        float pad=(h/s-1536)/2+1;
        top.setBounds(0,1535,1024,pad);bottom.setBounds(0,1-pad,1024,pad);
    }
    void button(int x,int y,int w,int h,int padX,int padY,PressEffect.Shape shape,
                float r,float g,float b,Runnable fn){
        Actor target=new Actor();target.setBounds(x,1536-y-h,w,h);addActor(target);
        app.press.bindStyled(target,0,0,w,h,padX,padY,shape,false,r,g,b,
            ()->isVisible()&&app.modal.isEmpty(),false,fn);
    }
    void update(){
        String name=app.name(),points=GameManager.points(app.player.getInteger("balance",0));
        profile.update(name,c->{c.drawColor(0xff070b25);label(c,name,0,0,130,46,28,WHITE);});
        wallet.update(points,c->{c.drawColor(0xff090b24);label(c,points,0,0,171,56,38,WHITE);});
    }
    void edit(){
        Gdx.input.getTextInput(new Input.TextInputListener(){
            public void input(String value){
                String name=MainGame.sanitizeName(value);
                if(name.isEmpty())return;
                Gdx.app.postRunnable(()->{
                    if(app.disposed)return;
                    app.player.putString("name",name).putBoolean("customName",true).flush();
                    update();
                });
            }
            public void canceled(){}
        },"اسم اللاعب",app.name(),"اكتب اسمك");
    }
    void menu(int index){
        switch(index){
            case 0: app.panels.openAchievements();break;
            case 1: app.panels.openStats();break;
            case 2: app.panels.openPrizes();break;
            case 3: app.panels.openRules();break;
            case 4: app.settings();break;
        }
    }
}


