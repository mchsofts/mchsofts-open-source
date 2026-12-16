package com.mchsofts.cultivo;
import com.badlogic.gdx.*;
import com.badlogic.gdx.utils.Json;

final class GameManager {
    public static class Round {
        public transient Question[] questions;
        public String[] ids;
        public int index,mask,pick=-1,earned,answered,stageHelpMask;
        public float left=30;
        public boolean audience;
        public Round(){}
    }
    final Preferences prefs;
    final Runnable sync;
    final QuestionRepository repo;
    final Json json=new Json();
    final int[] prizes=json.fromJson(int[].class,Gdx.files.internal("prizes.json"));
    int balance;
    static String points(int n){
        if(n<1000)return Integer.toString(n);
        int unit=n>=1000000?1000000:1000;
        int tenth=n%(unit)/(unit/10);
        return (n/unit)+(tenth==0?"":"."+tenth)+(unit==1000?"K":"M");
    }
    Round r;
    GameManager(QuestionRepository repo){
        this(repo,Gdx.app.getPreferences("player"),()->{});
    }
    GameManager(QuestionRepository repo,Preferences prefs,Runnable sync){
        AppCredits.requireIntact();
        this.prefs=prefs;this.sync=sync;
        balance=prefs.getInteger("balance",0);
        this.repo=repo;
        try{r=json.fromJson(Round.class,prefs.getString("progress",""));}
        catch(Exception ignored){}
        if(r==null||r.ids==null||r.ids.length!=15||r.index<0||r.index>=15){restart();return;}
        r.questions=new Question[15];
        for(int i=0;i<15;i++){
            for(Question q:repo.bank)if(q.id.equals(r.ids[i])){r.questions[i]=q;break;}
            if(r.questions[i]==null){restart();return;}
        }
        if(hidden(current().correct()))r.mask=0;
    }
    void restart(){
        r=new Round();r.questions=repo.draw();
        r.ids=new String[15];
        for(int i=0;i<15;i++)r.ids[i]=r.questions[i].id;
        save();
    }
    Question current(){return r.questions[r.index];}
    synchronized void save(){
        boolean changed=balance!=prefs.getInteger("balance",0);
        if(changed)prefs.putLong("updated",Math.max(System.currentTimeMillis(),prefs.getLong("updated",0)+1));
        prefs.putInteger("balance",balance).putString("progress",json.toJson(r)).flush();
        if(changed)sync.run();
    }
    boolean active(){return r.pick==-1;}
    boolean correct(){return current().correct()==r.pick;}
    void tick(float dt){
        if(!active())return;
        r.left=Math.max(0,r.left-dt);
        if(r.left==0){
            r.pick=-2;
            recordMiss();
            save();
        }
    }
    boolean hidden(int i){return (r.mask & (1<<i))!=0;}
    void choose(int i){
        if(!active()||hidden(i))return;
        r.pick=i;
        if(!correct())recordMiss();
        save();
    }
    private void recordMiss(){
        prefs.putInteger("wrong",prefs.getInteger("wrong")+1);
        prefs.putInteger("rounds",prefs.getInteger("rounds")+1);
        prefs.putInteger("streak",0);
    }
    boolean advance(){
        AppCredits.requireIntact();
        if(!correct())return false;
        int prize=prizes[r.index];
        balance+=prize;
        r.earned+=prize;
        r.answered++;
        int total=prefs.getInteger("correct")+1;
        prefs.putInteger("correct",total);
        int best=Math.max(prefs.getInteger("best"),r.index+1);
        prefs.putInteger("best",best);
        int streak=prefs.getInteger("streak")+1;
        prefs.putInteger("streak",streak);
        if(streak>prefs.getInteger("bestStreak"))prefs.putInteger("bestStreak",streak);
        prefs.putInteger("totalEarned",prefs.getInteger("totalEarned")+prize);
        int elapsed=Math.max(1,Math.min(30,Math.round(30f-r.left)));
        int fastest=prefs.getInteger("fastest");
        if(fastest==0||elapsed<fastest)prefs.putInteger("fastest",elapsed);
        if(r.index==14){
            prefs.putInteger("wins",prefs.getInteger("wins")+1);
            prefs.putInteger("rounds",prefs.getInteger("rounds")+1);
            r.pick=-3;save();return false;
        }
        r.index++;r.left=30;r.mask=0;r.pick=-1;r.audience=false;save();return true;
    }
    int stage(){return r.index/5;}
    boolean questionHelpUsed(){return r.mask!=0||r.audience;}
    boolean stagePaidUsed(){return (r.stageHelpMask&(1<<stage()))!=0;}
    boolean canAdHalf(){return active()&&!questionHelpUsed();}
    boolean canPaidHalf(){return active()&&!questionHelpUsed()&&!stagePaidUsed()&&balance>=500;}
    boolean canPoll(){return active()&&(r.audience||(!questionHelpUsed()&&!stagePaidUsed()&&balance>=1000));}
    boolean half(boolean paid){
        if(!active()||questionHelpUsed())return false;
        if(paid&&(stagePaidUsed()||balance<500))return false;
        int right=current().correct();
        int other=(right+1+new java.util.Random().nextInt(3))%4;
        r.mask=15^(1<<right)^(1<<other);
        if(paid){
            balance-=500;
            r.stageHelpMask|=(1<<stage());
        }
        prefs.putInteger("helps",prefs.getInteger("helps")+1);
        save();return true;
    }
    boolean poll(){
        if(!active()||questionHelpUsed()||stagePaidUsed()||balance<1000)return false;
        r.audience=true;
        r.stageHelpMask|=(1<<stage());
        balance-=1000;
        prefs.putInteger("helps",prefs.getInteger("helps")+1);
        save();return true;
    }
    int[] audienceVotes(){
        int[] votes=new int[4];
        int right=current().correct();
        java.util.Random rng=new java.util.Random((current().id.hashCode()*31L)^r.mask);
        int visible=0;
        for(int i=0;i<4;i++)if(!hidden(i))visible++;
        if(visible<=2){
            int top=78+rng.nextInt(15);
            votes[right]=top;
            for(int i=0;i<4;i++)if(i!=right&&!hidden(i))votes[i]=100-top;
            return votes;
        }
        int top=58+rng.nextInt(17);
        votes[right]=top;
        int rem=100-top;
        int[] others=new int[3];
        int k=0;
        for(int i=0;i<4;i++)if(i!=right)others[k++]=i;
        int a=Math.max(4,rng.nextInt(Math.max(1,rem-8)));
        int b=Math.max(3,rng.nextInt(Math.max(1,rem-a-3)));
        int c=rem-a-b;
        votes[others[0]]=a;votes[others[1]]=b;votes[others[2]]=c;
        return votes;
    }
}



