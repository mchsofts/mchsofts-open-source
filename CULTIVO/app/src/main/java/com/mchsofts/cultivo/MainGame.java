package com.mchsofts.cultivo;

import static com.badlogic.gdx.scenes.scene2d.actions.Actions.*;
import static com.mchsofts.cultivo.Tile.*;
import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.*;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import android.graphics.*;
import java.util.*;

public class MainGame extends ApplicationAdapter {
    final AndroidLauncher bridge;
    MainGame(AndroidLauncher bridge){this.bridge=bridge;}
    com.badlogic.gdx.audio.Music music,applause;
    final AnswerVoice voices=new AnswerVoice();
    float applauseLeft, voiceDuckLeft;
    float musicDuck=1f, musicFade=0f;
    int[] prizeTable;

    int[] prizes(){
        if(prizeTable==null)
            prizeTable=new com.badlogic.gdx.utils.Json().fromJson(int[].class,Gdx.files.internal("prizes.json"));
        return prizeTable;
    }

    void announce(){
        if(game.r.pick==-2){play("wrong");voiceDuckLeft=1.1f;return;}
        int number=game.r.index+1;
        float voice=options.volume(2);
        if(voice>0){
            assets.get(voices.select(number,game.correct())+".wav",com.badlogic.gdx.audio.Sound.class).play(voice);
            voiceDuckLeft=1.55f;
        }
        if(game.correct()&&AnswerVoice.milestone(number)){
            clap(2.2f);
        }
    }

    void clap(float seconds){
        float volume=options.volume(3);
        if(volume==0)return;
        applauseLeft=seconds;
        applause.setVolume(volume);
        applause.play();
    }
    void updateApplause(float dt){
        if(applauseLeft<=0)return;
        applauseLeft=Math.max(0,applauseLeft-dt);
        if(applauseLeft==0||options.volume(3)==0){
            applauseLeft=0;
            applause.stop();
        }else applause.setVolume(options.volume(3)*Math.min(1,applauseLeft/.75f));
    }
    void updateAudioMix(float dt){
        updateApplause(dt);
        if(voiceDuckLeft>0)voiceDuckLeft=Math.max(0,voiceDuckLeft-dt);
        float base=options.volume(0);
        if(base<=0){musicFade=0f;return;}
        musicFade=Math.min(1f,musicFade+dt*0.9f);
        float targetDuck=(voiceDuckLeft>0||applauseLeft>0)?0.32f:1f;
        float speed=targetDuck<musicDuck?7.5f:2.2f;
        musicDuck+=(targetDuck-musicDuck)*Math.min(1f,dt*speed);
        if(music.isPlaying())music.setVolume(.7f*base*musicFade*musicDuck);
    }
    void play(String name){
        play(name,1f,1f,0f);
    }
    void play(String name,float gain,float pitch,float pan){
        float vol=options.volume(1)*gain;
        if(vol>0)assets.get(name+".wav",com.badlogic.gdx.audio.Sound.class).play(vol,pitch,pan);
    }
    void haptic(){
        if(bridge!=null)bridge.haptic();
    }
    String appVersion(){
        return bridge!=null?bridge.versionName():"1.0";
    }
    void initAudioPrefs(){
        if(!player.contains("voice"))player.putBoolean("voice",player.getBoolean("sound",true));
        if(!player.contains("applause"))player.putBoolean("applause",player.getBoolean("sound",true));
        player.flush();
    }
    void mix(){
        float base=options.volume(0);
        if(base>0){
            if(!music.isPlaying()){
                musicFade=0.15f;
                music.setVolume(.7f*base*musicFade*musicDuck);
                music.play();
            }else{
                music.setVolume(.7f*base*musicFade*musicDuck);
            }
        }else{
            music.stop();
        }
    }
    Stage stage;
    CloudSave cloud;
    Home home;
    Preferences player;
    boolean requested;
    static final String DEFAULT_NAME="لاعب";
    static String sanitizeName(String raw){
        if(raw==null)return "";
        String clean=raw.trim().replaceAll("\\s+"," ");
        if(clean.isEmpty())return "";
        return clean.substring(0,clean.offsetByCodePoints(0,
            Math.min(14,clean.codePointCount(0,clean.length()))));
    }
    String name(){
        if(player!=null&&player.getBoolean("customName",false)){
            String custom=sanitizeName(player.getString("name",""));
            if(!custom.isEmpty())return custom;
        }
        if(cloud!=null&&!cloud.playName.isEmpty())return cloud.playName;
        if(player!=null){
            String saved=sanitizeName(player.getString("name",""));
            if(!saved.isEmpty()&&!saved.equals("ADAMA"))return saved;
        }
        return DEFAULT_NAME;
    }
    private long lastBackNs;
    void updateBackIntercept(){
        boolean intercept=!modal.isEmpty()||(board!=null&&board.isVisible());
        Gdx.input.setCatchKey(Input.Keys.BACK,intercept);
        if(bridge!=null)bridge.setInterceptBack(intercept);
    }
    void handleBack(){
        long now=System.nanoTime();
        if(now-lastBackNs<250_000_000L)return;
        lastBackNs=now;
        if(options!=null&&options.isVisible()){options.close();return;}
        if(panels!=null&&panels.onBack())return;
        if(popup!=null&&popup.isVisible()){dismissPopup();return;}
        if(board!=null&&board.isVisible()){goHome();}
    }
    void startChallenge(){
        requested=true;
        home.setVisible(false);
        if(game==null){
            loading.setVisible(true);
            if(!fetching)loadRemoteConfig();
            return;
        }
        if(!game.active()&&!game.correct())game.restart();
        loading.setVisible(false);board.setVisible(true);
        updateBackIntercept();
        refresh();play("start");intro(true);last=0;
    }
    void settleIntro(){
        if(question!=null){question.clearActions();question.setScale(1f);question.getColor().a=1f;}
        for(Tile t:answers){
            if(t!=null){t.clearActions();t.setX(57);t.getColor().a=1f;}
        }
    }
    void goHome(){
        settleIntro();
        if(game!=null)game.save();
        requested=false;board.setVisible(false);
        home.update();home.setVisible(true);last=0;
        updateBackIntercept();
    }
    Lights lights;
    AssetManager assets;
    Group board;
    Image studio;
    Bitmap sprites;
    List<Tile> tiles=new ArrayList<>();
    Tile header,logo,clock,question,help,nav;
    Tile[] answers=new Tile[4];
    Tile floatBonus, toast;
    String toastTitle="", bonusText="";
    Tile tile(int x,int y,int w,int h){
        Tile t=new Tile(x,y,w,h);
        tiles.add(t);board.addActor(t);return t;
    }
    void icon(Canvas c,int x,int y,int w,int h,int dx,int dy){
        c.drawBitmap(sprites,new Rect(x,y,x+w,y+h),new Rect(dx,dy,dx+w,dy+h),null);
    }
    public void create(){
        assets=new AssetManager();
        assets.load("home.png",Texture.class);
        assets.load("studio.png",Texture.class);
        assets.load("studio.wav",com.badlogic.gdx.audio.Music.class);
        assets.load("applause.mp3",com.badlogic.gdx.audio.Music.class);
        for(String name:AnswerVoice.RIGHT)assets.load(name+".wav",com.badlogic.gdx.audio.Sound.class);
        for(String name:AnswerVoice.WRONG)assets.load(name+".wav",com.badlogic.gdx.audio.Sound.class);
        for(String name:"start click good wrong tick help win unlock q_new q_epic opt loss".split(" "))
            assets.load(name+".wav",com.badlogic.gdx.audio.Sound.class);
        assets.finishLoading();
        prizes();
        applause=assets.get("applause.mp3",com.badlogic.gdx.audio.Music.class);
        music=assets.get("studio.wav",com.badlogic.gdx.audio.Music.class);
        music.setLooping(true);music.setVolume(0f);
        try(java.io.InputStream input=Gdx.files.internal("sprites.png").read()){
            sprites=BitmapFactory.decodeStream(input);
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
        stage=new Stage(new ExtendViewport(941,1672));
        studio=new Image(assets.get("studio.png",Texture.class));
        stage.addActor(studio);
        board=new Group();stage.addActor(board);
        lights=new Lights();board.addActor(lights);
        header=tile(0,30,941,260);
        logo=tile(300,0,341,300);
        board.addActor(new Actor(){
            public void draw(com.badlogic.gdx.graphics.g2d.Batch b,float alpha){
                float phase=lights.time%5f;
                if(phase>1.3f)return;
                b.setShader(lights.glow);
                b.setBlendFunction(770,1);
                b.setColor(1,.83f,.34f,.85f*(float)Math.sin(phase*2.4166f));
                b.draw(lights.pixel,292+phase*225,1405,68,64);
                b.setBlendFunction(770,771);b.setShader(null);b.setColor(1,1,1,1);
            }
        });
        question=tile(25,496,891,222);
        clock=tile(345,295,250,250);
        board.addActor(new Actor(){
            public void draw(com.badlogic.gdx.graphics.g2d.Batch b,float alpha){
                float left=game.r.left;
                b.setColor(1,1,1,1);
                for(int i=0;i<60;i++){
                    float a=Math.max(0,Math.min(1,left*2-i));
                    b.setColor(left<=10?1:0,left<=5?.2f:.78f,left<=10?.08f:1,.12f+.88f*a);
                    float s=clock.getScaleX();
                    b.draw(lights.pixel,clock.getX()+120.7f,clock.getY()+215,4.3f,-90,8.6f,18,s,s,-i*6,0,0,1,1,false,false);
                }
                b.setColor(1,1,1,1);
            }
        });
        for(int i=0;i<4;i++) answers[i]=tile(57,732+i*99,827,96);
        help=tile(5,1150,931,310);
        nav=tile(0,1480,941,192);

        floatBonus=new Tile(0,0,360,92);
        floatBonus.setTouchable(Touchable.disabled);
        floatBonus.setVisible(false);
        tiles.add(floatBonus);board.addActor(floatBonus);

        Gdx.input.setInputProcessor(stage);
        stage.addListener(new InputListener(){
            public boolean keyDown(InputEvent e,int key){
                if(key!=Input.Keys.BACK)return false;
                Gdx.app.postRunnable(MainGame.this::handleBack);
                return true;
            }
        });
        logo.getColor().a=0;
        logo.addAction(com.badlogic.gdx.scenes.scene2d.actions.Actions.fadeIn(.65f));
        init();
    }
    Tile popup;
    String modal="";
    float reveal;
    boolean waiting;
    PressEffect press;
    void region(Tile t,int x,int y,int w,int h,int padX,int padY,PressEffect.Shape shape,
                boolean scaleTarget,float r,float g,float b,boolean immediate,java.util.function.Consumer<Float> action){
        press.bindStyled(t,x,y,w,h,padX,padY,shape,scaleTarget,r,g,b,
            ()->!waiting&&t.isVisible()&&(t==popup||modal.isEmpty()&&board.isVisible()&&game.active()),
            immediate,()->action.accept(x+w*.5f));
    }
    void bind(Tile t,java.util.function.Consumer<Float> action){
        if(t==help){
            // Keep the entire card tappable, but light only the icon, like the navigation bar.
            int[] centers={190,466,741};
            for(int i=0;i<3;i++){
                int center=centers[i];
                press.bindVisual(t,55+i*274,31,274,204,center-48,146,96,96,
                    PressEffect.Shape.CIRCLE,false,1f,.88f,.48f,
                    ()->!waiting&&t.isVisible()&&modal.isEmpty()&&board.isVisible()&&game.active(),
                    false,()->action.accept((float)center));
            }
        }else if(t==nav){
            // Full-width forgiving hit target, visual circular highlight hugging ONLY the exact gold medallion icon
            int[] cx={105,285,466,648,830};
            for(int i=0;i<5;i++){
                int idx=i;
                press.bindVisual(t,i*188,20,188,160,cx[i]-48,74,96,96,PressEffect.Shape.CIRCLE,false,1f,.88f,.48f,
                    ()->!waiting&&t.isVisible()&&modal.isEmpty()&&board.isVisible()&&game.active(),false,()->action.accept(idx*188+94f));
            }
        }else if(t==header){
            region(t,847,177,76,76,5,5,PressEffect.Shape.CIRCLE,false,1f,.88f,.48f,false,action);
        }else if(t==popup){
            press.bindStyled(t,28,36,755,117,7,6,PressEffect.Shape.HEX,false,1f,.88f,.48f,
                t::isVisible,false,()->action.accept(405f));
        }else{
            region(t,0,0,t.w,t.h,7,6,PressEffect.Shape.HEX,true,1f,.88f,.48f,true,action);
        }
    }
    void controls(){
        for(int i=0;i<4;i++){
            int k=i;
            bind(answers[i],x->{
                settleIntro();
                game.choose(k);reveal=0;
                answer(k,game.current().options[k],GOLD);
            });
        }
        bind(help,x->{
            if(x<330){
                if(game.canAdHalf())reward();
                else message("يمكن استخدام وسيلة مساعدة واحدة فقط لكل سؤال");
            }else if(x<600){
                if(game.half(true)){play("help");refresh();}
                else if(game.questionHelpUsed())message("يمكن استخدام وسيلة مساعدة واحدة فقط لكل سؤال");
                else if(game.stagePaidUsed())message(stageHelpExhaustedMessage());
                else message("الرصيد غير كافٍ (تحتاج إلى 500 نقطة)");
            }else{
                if(game.r.audience){
                    play("help");
                    panels.openPoll(game.audienceVotes(),game.current().options);
                }else if(game.poll()){
                    play("help");
                    refresh();
                    panels.openPoll(game.audienceVotes(),game.current().options);
                }else if(game.questionHelpUsed())message("يمكن استخدام وسيلة مساعدة واحدة فقط لكل سؤال");
                else if(game.stagePaidUsed())message(stageHelpExhaustedMessage());
                else message("الرصيد غير كافٍ (تحتاج إلى 1,000 نقطة)");
            }
        });
        bind(header,x->{if(x>844)message("رصيدك الحالي  "+game.balance+" نقطة\nتربح النقاط مع كل إجابة صحيحة وتستخدمها لوسائل المساعدة");});
        bind(nav,x->{
            if(x<190){goHome();}
            else if(x<375)settings();
            else if(x<560)panels.openStats();
            else if(x<750)panels.openAchievements();
            else panels.openRules();
        });
    }
    void dismissPopup(){
        popup.setVisible(false);modal="";
        updateBackIntercept();
        if(home.isVisible())return;
        if(game!=null&&!game.active()){
            game.restart();play("start");reveal=0;refresh();intro(true);
        }
    }
    void bindPopup(){
        bind(popup,x->dismissPopup());
    }
    String stageHelpExhaustedMessage(){
        int st=game.stage();
        if(st==0)return "استخدمت مساعدة المرحلة الأولى (الأسئلة 1–5)\nتتجدد في المرحلة الثانية عند السؤال 6";
        if(st==1)return "استخدمت مساعدة المرحلة الثانية (الأسئلة 6–10)\nتتجدد في المرحلة الثالثة عند السؤال 11";
        return "استخدمت مساعدة المرحلة الثالثة والأخيرة (الأسئلة 11–15)";
    }
    void reward(){
        if(config!=null&&!config.rewardedEnabled){
            message("مشاهدة الإعلانات متوقفة حاليًا");
            return;
        }
        waiting=true;
        bridge.reward(ok->{
            if(!waiting)return;
            waiting=false;
            if(ok&&game.half(false)){play("help");refresh();}
            else message("لم تكتمل مشاهدة الإعلان أو أنه غير متاح حاليًا");
        });
    }
    SettingsPanel options;
    StudioPanels panels;
    void settings(){options.open();}
    void message(String text){dialog("info",text,"متابعة");}
    String dialogText,dialogButton;
    void dialog(String kind,String text,String button){
        dialogText=text;dialogButton=button;modal=kind;popup.setVisible(true);
        popup.toFront();press.toFront();
        updateBackIntercept();
        popup.update(text+button,c->{
            panel(c,0,0,811,530,kind.equals("win")?GOLD:BLUE,false);
            label(c,text,43,35,725,325,40,WHITE);
            panel(c,28,377,755,117,GOLD,true);
            label(c,"\u200e"+button,60,388,691,90,35,YELLOW);
        });
    }
    void showPointsBonus(int amount){
        bonusText="+"+GameManager.points(amount)+" نقطة";
        floatBonus.update(bonusText,c->{
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xd80b1c45);
            c.drawRoundRect(8,8,352,84,38,38,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(YELLOW);
            c.drawRoundRect(8,8,352,84,38,38,p);
            label(c,bonusText,16,8,328,76,36,YELLOW);
        });
        float startY=answers[Math.max(0,Math.min(3,game.r.pick))].getY()+18;
        floatBonus.clearActions();
        floatBonus.setPosition((941-360)/2f,startY);
        floatBonus.setScale(0.85f);
        floatBonus.getColor().a=0f;
        floatBonus.setVisible(true);
        floatBonus.toFront();
        floatBonus.addAction(sequence(
            parallel(fadeIn(.18f),scaleTo(1.06f,1.06f,.22f,Interpolation.pow3Out),moveBy(0,75,.32f,Interpolation.pow2Out)),
            parallel(moveBy(0,95,.85f,Interpolation.sineOut),fadeOut(.85f)),
            run(()->floatBonus.setVisible(false))
        ));
    }
    void showAchievementToast(String title){
        toastTitle=title;
        toast.update("toast_"+title,c->{
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0,0,0,126,0xffffedaa,0xffd78921,Shader.TileMode.CLAMP));
            c.drawRoundRect(4,4,736,122,34,34,p);
            p.setShader(new LinearGradient(0,0,0,126,0xff1e3d82,0xff0a183f,Shader.TileMode.CLAMP));
            c.drawRoundRect(8,8,732,118,30,30,p);
            label(c,"★  إنجاز جديد مفتوح!",40,16,660,42,26,YELLOW);
            label(c,title,40,58,660,52,34,WHITE);
        });
        float topY=stage.getHeight()-148;
        toast.clearActions();
        toast.setPosition((stage.getWidth()-740)/2f,stage.getHeight()+20);
        toast.getColor().a=1f;
        toast.setVisible(true);
        toast.toFront();
        toast.addAction(sequence(
            moveTo((stage.getWidth()-740)/2f,topY,.35f,Interpolation.pow3Out),
            delay(2.6f),
            parallel(moveBy(0,160,.35f,Interpolation.pow2In),fadeOut(.3f)),
            run(()->toast.setVisible(false))
        ));
    }
    void intro(boolean roundStart){
        question.clearActions();
        question.setScale(0.94f);
        question.getColor().a=0f;
        question.addAction(parallel(fadeIn(0.24f),scaleTo(1f,1f,0.28f,Interpolation.pow3Out)));

        int stage=game!=null?game.stage():0;
        boolean milestone=game!=null&&AnswerVoice.milestone(game.r.index+1);
        if(!roundStart){
            if(milestone){
                play("q_epic",0.90f,1f,0f);
                lights.burst(470,1080,14,true);
            }else{
                play("q_new",0.85f,1f+stage*0.04f,0f);
            }
        }

        // Ascending D-minor pentatonic chimes (D5, F5, G5, A5) synchronized with staggered choice glide
        float[] pitches={1.000f,1.1892f,1.3348f,1.4983f};
        float[] pans={-0.18f,-0.06f,0.06f,0.18f};
        float stageBoost=1f+stage*0.045f;
        float baseDelay=roundStart?0.24f:0.16f;
        int slot=0;
        for(int i=0;i<4;i++){
            Tile t=answers[i];
            t.clearActions();
            if(game!=null&&game.hidden(i))continue;
            int idx=i;
            float pitch=pitches[slot]*stageBoost;
            float pan=pans[slot];
            float wait=baseDelay+slot*0.105f;
            slot++;
            t.setX(128);
            t.getColor().a=0f;
            t.addAction(sequence(
                delay(wait),
                run(()->{
                    if(board.isVisible()&&game!=null&&game.active()&&modal.isEmpty()&&!game.hidden(idx))
                        play("opt",0.58f,pitch,pan);
                }),
                parallel(fadeIn(0.20f),moveTo(57,t.getY(),0.26f,Interpolation.pow3Out))
            ));
        }
    }
    void startNewRound(){
        game.restart();play("start");reveal=0;refresh();intro(true);
    }
    void resolve(float dt){
        float previous=reveal;
        reveal+=dt;
        if(game.r.pick==-3){
            panels.openResult(true,false,"",15,game.r.earned,this::startNewRound,this::goHome);
            return;
        }
        if(reveal<.48f)return;
        if(previous<.48f){
            announce();
            if(game.correct()){
                boolean mile=AnswerVoice.milestone(game.r.index+1);
                float cy=answers[Math.max(0,Math.min(3,game.r.pick))].getY()+48;
                lights.burst(470,cy,mile?34:18,mile);
                showPointsBonus(game.prizes[game.r.index]);
            }else{
                board.addAction(sequence(moveBy(6,0,.045f),moveBy(-12,0,.07f),moveBy(6,0,.045f)));
            }
        }
        int right=game.current().correct();
        if(game.r.pick>=0&&!game.correct())answer(game.r.pick,game.current().options[game.r.pick],0xffda1529);
        answer(right,game.current().options[right],0xff00b45c);
        float duration=game.correct()&&AnswerVoice.milestone(game.r.index+1)?2.75f:1.65f;
        if(reveal<duration)return;
        if(game.correct()){
            int beforeMask=PlayerProfile.unlockedMask(player);
            boolean hasNext=game.advance();
            int newly=PlayerProfile.unlockedMask(player)&~beforeMask;
            if(newly!=0){
                PlayerProfile.Achievement[] all=PlayerProfile.achievements(player);
                for(int i=all.length-1;i>=0;i--){
                    if((newly&(1<<i))!=0){
                        play("unlock");
                        showAchievementToast(all[i].title);
                        break;
                    }
                }
            }
            if(hasNext){refresh();intro(false);reveal=0;}
            else{
                play("win");
                lights.burst(470,1080,42,true);
                refresh();
            }
        }else{
            waiting=true;
            play("loss",0.90f,1f,0f);
            voiceDuckLeft=Math.max(voiceDuckLeft,2.0f);
            boolean timeout=game.r.pick==-2;
            String rightAns=game.current().correct_answer;
            int answered=game.r.answered, earned=game.r.earned;
            Runnable showLoss=()->{
                if(disposed)return;
                waiting=false;
                panels.openResult(false,timeout,rightAns,answered,earned,this::startNewRound,this::goHome);
            };
            if(bridge!=null)bridge.showInterstitialOnLoss(showLoss);
            else showLoss.run();
        }
    }
    AppConfig config=AppConfig.defaults();
    boolean updatePromptShown;
    GameManager game;
    Tile loading;
    boolean fetching,disposed;
    void init(){
        Preferences old=Gdx.app.getPreferences("bank");
        old.clear();old.flush();
        player=Gdx.app.getPreferences("player");
        player.remove("round");player.flush();
        board.setVisible(false);
        loading=new Tile(0,0,800,230);
        tiles.add(loading);stage.addActor(loading);
        press=new PressEffect(this);
        press.bindStyled(loading,0,0,800,230,7,6,PressEffect.Shape.HEX,true,.62f,.88f,1f,
            ()->loading.isVisible()&&!fetching,false,this::loadRemoteConfig);
        loading.setVisible(false);
        home=new Home(this);stage.addActor(home);
        popup=new Tile(0,0,811,530);tiles.add(popup);stage.addActor(popup);
        popup.setVisible(false);bindPopup();
        options=new SettingsPanel(this);stage.addActor(options);
        panels=new StudioPanels(this);stage.addActor(panels);
        toast=new Tile(0,0,740,126);toast.setTouchable(Touchable.disabled);toast.setVisible(false);
        tiles.add(toast);stage.addActor(toast);
        stage.addActor(press);initAudioPrefs();mix();
        cloud=new CloudSave(bridge);
        fetching=true;
        cloud.connect(prefs->{
            if(disposed)return;
            player=prefs;initAudioPrefs();home.update();mix();
            if(options.isVisible())options.redraw();
            if(panels.isVisible())panels.redraw();
            loadRemoteConfig();
        });
        if(fetching)loadingStatus();
    }
    void loadRemoteConfig(){
        fetching=true;loadingStatus();
        AppConfig.fetch(cfg->{
            if(disposed)return;
            config=cfg!=null?cfg:AppConfig.defaults();
            if(bridge!=null)bridge.applyAdConfig(config);
            if(!updatePromptShown&&config.needsUpdate(appVersion())){
                updatePromptShown=true;
                panels.openUpdate(appVersion(),config.updateLatestVersion,config.updateUrl,config.forceUpdate);
            }
            if(!config.questionsEnabled){
                fetching=false;loadingStatus();return;
            }
            download();
        });
    }
    void loadingStatus(){
        String text=fetching?"جارٍ تحميل الأسئلة…":
            (config!=null&&!config.questionsEnabled
                ?"الأسئلة متوقفة مؤقتًا للصيانة\nاضغط لإعادة المحاولة لاحقًا"
                :"تعذّر تحميل الأسئلة\nتحقّق من الاتصال واضغط لإعادة المحاولة");
        loading.update(text,c->{
            panel(c,0,0,800,230,BLUE,true);
            label(c,text,75,25,650,180,38,WHITE);
        });
    }
    void download(){
        fetching=true;loadingStatus();
        QuestionRepository.fetch(config,repo->{
            if(disposed)return;
            fetching=false;
            if(repo==null){loadingStatus();return;}
            game=new GameManager(repo,player,()->cloud.push(player));
            controls();
            if(requested&&!(panels.isVisible()&&modal.equals("update")))startChallenge();
        });
    }
    void refresh(){
        Question q=game.current();
        for(int i=0;i<4;i++)answers[i].setVisible(!game.hidden(i));
        show(q.question,q.category,q.options,game.r.index+1,game.balance,game.prizes[game.r.index]);
    }
    long last;
    public void pause(){settleIntro();stage.cancelTouchFocus();press.reset();if(game!=null)game.save();last=0;}
    public void resume(){
        last=0;
        for(Tile t:tiles){
            t.key=null;
            if(t.texture!=null){t.texture.dispose();t.texture=null;}
        }
        floatBonus.setVisible(false);
        toast.setVisible(false);
        home.update();
        if(game==null)loadingStatus();
        else if(board.isVisible())refresh();
        if(options.isVisible())options.redraw();
        if(panels.isVisible())panels.redraw();
        if(popup.isVisible())dialog(modal,dialogText,dialogButton);
    }
    void step(float dt){
        if(!board.isVisible()||game==null||waiting||!modal.isEmpty())return;
        if(!game.active()){resolve(dt);return;}
        int before=(int)Math.ceil(game.r.left);
        game.tick(dt);
        float left=game.r.left;
        if(left<=10&&left>0&&Math.ceil(left)<before)play("tick");
        timer((int)Math.ceil(left));
        clock.setScale(left<=10?1+.035f*(float)Math.sin(left*7):1);
        clock.setX(345+(left<=5?3*(float)Math.sin(left*54):0));
    }
    void show(String title,String category,String[] choices,int n,int balance,int reward){
        logo.update("logo",c->{Path edge=new Path();edge.addOval(0,34,341,299,Path.Direction.CW);edge.addRoundRect(97,0,244,79,26,26,Path.Direction.CW);edge.addRect(30,205,310,270,Path.Direction.CW);c.clipPath(edge); icon(c,300,0,341,300,0,0); });
        header.update(n+" "+balance+name(),c->{
            c.save();Path user=new Path();user.addRoundRect(30,3,300,90,44,44,Path.Direction.CW);c.clipPath(user);icon(c,24,30,280,98,24,0);c.restore();
            Paint background=new Paint();background.setColor(0xff020d20);
            c.drawRect(129,43,261,78,background);label(c,name(),129,42,132,37,27,WHITE);
            panel(c,634,5,295,82,BLUE,false);
            icon(c,639,40,70,72,639,10);
            icon(c,851,42,70,68,851,12);
            label(c,GameManager.points(balance),710,8,140,75,36,WHITE);
            panel(c,17,141,265,114,BLUE,false);
            icon(c,39,182,89,87,39,152);
            label(c,"سؤال",133,149,130,45,29,WHITE);
            label(c,"\u200e"+n+" / 15",129,188,140,57,38,WHITE);
            panel(c,643,141,282,114,BLUE,false);
            icon(c,645,171,96,106,645,141);
            label(c,"الجائزة الحالية",744,149,167,48,25,WHITE);
            label(c,GameManager.points(reward)+" نقطة",745,193,166,47,30,YELLOW);
        });
        String cat=(category!=null&&!category.trim().isEmpty())?category.trim():"";
        question.update(title+"|"+cat,c->{
            panel(c,0,0,891,222,BLUE,true);
            if(!cat.isEmpty()){
                label(c,title,73,46,745,122,44,WHITE);
                Paint pill=new Paint(Paint.ANTI_ALIAS_FLAG);
                pill.setColor(0xd0091d4a);
                c.drawRoundRect(310,174,581,208,17,17,pill);
                pill.setStyle(Paint.Style.STROKE);pill.setStrokeWidth(2f);pill.setColor(0xbbffde52);
                c.drawRoundRect(310,174,581,208,17,17,pill);
                label(c,cat,318,175,255,32,21,YELLOW);
            }else{
                label(c,title,73,42,745,158,46,WHITE);
            }
        });
        for(int i=0;i<4;i++) answer(i,choices[i],BLUE);
        boolean qUsed=game!=null&&game.questionHelpUsed();
        boolean stUsed=game!=null&&game.stagePaidUsed();
        boolean pollActive=game!=null&&game.r.audience;
        boolean adAvail=game!=null&&game.canAdHalf();
        boolean halfAvail=game!=null&&game.canPaidHalf();
        boolean pollAvail=game!=null&&game.canPoll();
        help.update("help_"+qUsed+"_"+stUsed+"_"+pollActive+"_"+adAvail+"_"+halfAvail+"_"+pollAvail,c->{
            Path ribbon=new Path();
            ribbon.moveTo(304,37);ribbon.lineTo(335,8);ribbon.lineTo(596,8);
            ribbon.lineTo(627,37);ribbon.lineTo(596,64);ribbon.lineTo(335,64);ribbon.close();
            c.save();c.clipPath(ribbon);
            icon(c,307,1154,329,65,302,4);
            c.restore();
            Path cards=new Path();
            cards.addRoundRect(60,80,322,270,49,49,Path.Direction.CW);
            cards.addRoundRect(341,80,592,270,49,49,Path.Direction.CW);
            cards.addRoundRect(610,80,872,270,49,49,Path.Direction.CW);
            c.clipPath(cards);
            icon(c,61,1225,820,204,56,75);
            Paint dim=new Paint(Paint.ANTI_ALIAS_FLAG);
            dim.setColor(0x88040a1e);
            Paint badgeBg=new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint badgeRim=new Paint(Paint.ANTI_ALIAS_FLAG);
            badgeRim.setStyle(Paint.Style.STROKE);badgeRim.setStrokeWidth(2.5f);

            // Card 0: Watch Ad (exact bounds x=61..320, y=76..268)
            if(!adAvail){
                c.drawRoundRect(61,76,320,268,24,24,dim);
            }
            // Card 1: Paid 50:50 (exact bounds x=343..590, y=77..270)
            if(!halfAvail){
                c.drawRoundRect(343,77,590,270,24,24,dim);
                if(stUsed&&!qUsed){
                    // Small neat lock dot in top-left corner (never covers icon or text)
                    badgeBg.setColor(0xe0251c3a);badgeRim.setColor(0xffffb84d);
                    c.drawCircle(367,101,17,badgeBg);c.drawCircle(367,101,17,badgeRim);
                    label(c,"×",352,85,30,31,23,0xffffc866);
                }
            }
            // Card 2: Audience Poll (exact bounds x=612..870, y=76..268)
            if(pollActive){
                // Subtle glowing corner check dot (leaves icons and text 100% unobstructed)
                badgeBg.setColor(0xe6093b69);badgeRim.setColor(0xff5ee8ff);
                c.drawCircle(636,100,17,badgeBg);c.drawCircle(636,100,17,badgeRim);
                label(c,"✓",621,84,30,32,22,0xff7ef2ff);
            }else if(!pollAvail){
                c.drawRoundRect(612,76,870,268,24,24,dim);
                if(stUsed&&!qUsed){
                    badgeBg.setColor(0xe0251c3a);badgeRim.setColor(0xffffb84d);
                    c.drawCircle(636,100,17,badgeBg);c.drawCircle(636,100,17,badgeRim);
                    label(c,"×",621,84,30,31,23,0xffffc866);
                }
            }
        });
        nav.update("nav",c->icon(c,0,1480,941,192,0,0));
        timer((int)Math.ceil(game.r.left));
    }
    void answer(int i,String s,int color){
        answers[i].update(s+color,c->{
            panel(c,0,0,827,96,color,true);
            panel(c,27,3,133,90,color,true);
            label(c,"ABCD".substring(i,i+1),54,5,80,86,54,YELLOW);
            label(c,s,164,9,599,78,40,WHITE);
        });
    }
    void timer(int seconds){
        clock.update(""+seconds,c->{
            Paint p=new Paint(3);p.setColor(0xff00112b);
            c.drawCircle(125,125,120,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);p.setColor(seconds<=5?0xffff4545:YELLOW);
            p.setShadowLayer(10,0,0,seconds<=5?0xffff2020:GOLD);c.drawCircle(125,125,118,p);
            label(c,""+seconds,40,42,170,114,81,seconds<=5?0xffff8585:WHITE);
            label(c,"ثانية",50,143,150,55,33,WHITE);
        });
    }
    public void resize(int w,int h){
        stage.getViewport().update(w,h,true);
        home.layoutFor(stage.getWidth(),stage.getHeight());
        options.position(stage.getWidth(),stage.getHeight());
        panels.position(stage.getWidth(),stage.getHeight());
        popup.setPosition((stage.getWidth()-811)/2,(stage.getHeight()-530)/2);
        loading.setPosition((stage.getWidth()-800)/2,(stage.getHeight()-230)/2);
        board.setPosition((stage.getWidth()-941)/2,(stage.getHeight()-1672)/2);
        float space=Math.min(300,stage.getHeight()-1672);
        nav.setY(-space*.47f);
        help.setY(212-space*.25f);
        for(int i=0;i<4;i++) answers[i].setY(844-i*99+space*(-.01f-i*.05f));
        float scale=Math.max(stage.getWidth()/941,stage.getHeight()/1672);
        studio.setSize(941*scale,1672*scale);
        studio.setPosition((stage.getWidth()-studio.getWidth())/2,(stage.getHeight()-studio.getHeight())/2);
    }
    public void render(){
        com.badlogic.gdx.utils.ScreenUtils.clear(0,0,0,1);
        long now=System.nanoTime();
        float dt=last==0?0:Math.min(0.05f,(now-last)*1e-9f);
        updateAudioMix(dt);
        step(dt);
        last=now;
        stage.act(dt);
        logo.setY(1372+3*(float)Math.sin(lights.time*2));stage.draw();
    }
    public void dispose(){
        disposed=true;
        for(Tile t:tiles) if(t.texture!=null)t.texture.dispose();
        if(press!=null)press.dispose();
        lights.dispose();sprites.recycle();stage.dispose();assets.dispose();
    }
}

