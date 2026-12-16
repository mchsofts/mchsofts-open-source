package com.mchsofts.cultivo;

import com.badlogic.gdx.Preferences;
import com.google.android.gms.games.*;
import com.google.android.gms.games.snapshot.*;
import java.util.function.Consumer;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

// Confine SDK calls and the pending write queue to the Android main thread.
final class CloudSave {
    private static final String SLOT="quiz_player_v1";
    private static final String[] FIELDS={"balance","correct","wins","best"};
    private final AndroidLauncher activity;
    private SnapshotsClient client;
    private String owner;
    private byte[] pending;
    private boolean busy;
    volatile String status="الحفظ المحلي";
    volatile String playName="";
    CloudSave(AndroidLauncher activity){this.activity=activity;}

    void connect(Consumer<Preferences> ready){
        if(activity.getString(R.string.games_project_id).equals("0")){
            ready.accept(activity.getPreferences("player"));return;
        }
        activity.runOnUiThread(()->{
            PlayGames.getGamesSignInClient(activity).isAuthenticated().addOnCompleteListener(auth->{
                if(!auth.isSuccessful()||!auth.getResult().isAuthenticated()){
                    guest(ready);return;
                }
                PlayGames.getPlayersClient(activity).getCurrentPlayer().addOnCompleteListener(player->{
                    if(!player.isSuccessful()||player.getResult()==null){guest(ready);return;}
                    Player current=player.getResult();
                    owner=current.getPlayerId();
                    if(owner==null){guest(ready);return;}
                    String display=MainGame.sanitizeName(current.getDisplayName());
                    if(!display.isEmpty())playName=display;
                    Preferences local=activity.getPreferences("pgs_"+owner);
                    if(!display.isEmpty()&&!local.getBoolean("customName",false)){
                        local.putString("name",display).flush();
                    }
                    client=PlayGames.getSnapshotsClient(activity);
                    client.open(SLOT,true,SnapshotsClient.RESOLUTION_POLICY_MOST_RECENTLY_MODIFIED)
                        .addOnCompleteListener(result->{
                            try{
                                Snapshot snap=result.getResult().getData();
                                byte[] bytes;
                                try{bytes=snap.getSnapshotContents().readFully();}
                                finally{client.discardAndClose(snap);}
                                long remoteTime=0;
                                if(bytes.length>0){
                                    JSONObject data=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
                                    long stamp=data.getLong("updated");
                                    remoteTime=stamp;
                                    if(stamp>local.getLong("updated",0)){
                                        for(String key:FIELDS)if(data.getInt(key)<0)throw new IllegalArgumentException();
                                        for(String key:FIELDS)local.putInteger(key,data.getInt(key));
                                        local.putLong("updated",stamp);local.remove("progress");local.flush();
                                    }
                                }
                                status="Google Play Games";
                                if(local.getLong("updated",0)>remoteTime)push(local);
                            }catch(Exception e){
                                client=null;status="حفظ محلي مؤقت — تعذّرت المزامنة";
                            }
                            activity.postRunnable(()->ready.accept(local));
                        });
                });
            });
        });
    }
    private void guest(Consumer<Preferences> ready){
        status="حفظ محلي — سجّل الدخول في Play Games";
        activity.postRunnable(()->ready.accept(activity.getPreferences("player")));
    }
    void push(Preferences prefs){
        if(client==null)return;
        JSONObject data=new JSONObject();
        try{
            for(String key:FIELDS)data.put(key,prefs.getInteger(key,0));
            data.put("updated",prefs.getLong("updated",0));
        }catch(org.json.JSONException e){throw new IllegalStateException(e);}
        byte[] bytes=data.toString().getBytes(StandardCharsets.UTF_8);
        activity.runOnUiThread(()->{pending=bytes;drain();});
    }
    private void drain(){
        if(busy||pending==null)return;
        busy=true;
        byte[] bytes=pending;pending=null;
        PlayGames.getPlayersClient(activity).getCurrentPlayer().addOnCompleteListener(p->{
            if(!p.isSuccessful()||p.getResult()==null||!owner.equals(p.getResult().getPlayerId())){
                finish(false);return;
            }
            client.open(SLOT,true,SnapshotsClient.RESOLUTION_POLICY_MOST_RECENTLY_MODIFIED)
                .addOnCompleteListener(result->{
                    Snapshot snap=null;
                    try{
                        snap=result.getResult().getData();
                        byte[] remote=snap.getSnapshotContents().readFully();
                        if(remote.length>0&&new JSONObject(new String(remote,StandardCharsets.UTF_8)).getLong("updated")
                            >new JSONObject(new String(bytes,StandardCharsets.UTF_8)).getLong("updated")){
                            client.discardAndClose(snap);finish(false);return;
                        }
                        if(!snap.getSnapshotContents().writeBytes(bytes))throw new IllegalStateException();
                        client.commitAndClose(snap,new SnapshotMetadataChange.Builder()
                            .setDescription("CULTIVO المثقف").build()).addOnCompleteListener(t->finish(t.isSuccessful()));
                    }catch(Exception e){
                        if(snap!=null)client.discardAndClose(snap);
                        finish(false);
                    }
                });
        });
    }
    private void finish(boolean ok){
        busy=false;
        status=ok?"Google Play Games":"حفظ محلي مؤقت — تعذّرت المزامنة";
        drain();
    }
}

