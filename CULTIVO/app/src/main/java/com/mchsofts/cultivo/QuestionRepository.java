package com.mchsofts.cultivo;
import com.badlogic.gdx.*;
import com.badlogic.gdx.utils.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collections;

class Question {
    public String id,question,category,correct_answer;
    public String[] options;
    public Question(){}
    int correct(){return java.util.Arrays.asList(options).indexOf(correct_answer);}
}

final class QuestionRepository {
    static ArrayList<Question> parse(String data){
        AppCredits.requireIntact();
        ArrayList<Question> valid=new ArrayList<>();
        HashSet<String> ids=new HashSet<>(),titles=new HashSet<>();
        Json json=new Json();json.setIgnoreUnknownFields(true);json.setTypeName(null);
        for(JsonValue row:new JsonReader().parse(data).require("questions")){
            try{
                Question q=json.readValue(Question.class,row);
                if(q.id.trim().isEmpty()||q.category.trim().isEmpty()||q.question.trim().isEmpty()
                    ||q.question.length()>360||q.options.length!=4||q.correct()<0)continue;
                HashSet<String> seen=new HashSet<>();
                for(String s:q.options)if(!s.trim().isEmpty()&&s.length()<=110)seen.add(s.trim());
                if(seen.size()==4&&!ids.contains(q.id)&&titles.add(q.question.trim())){
                    ids.add(q.id);valid.add(q);
                }
            }catch(RuntimeException malformed){ /* skip invalid row */ }
        }
        if(valid.size()<15)throw new IllegalArgumentException("Insufficient questions");
        return valid;
    }
    private static final String CACHE_FILE="questions_cache.json";
    final ArrayList<Question> bank;
    QuestionRepository(ArrayList<Question> questions){bank=questions;}

    static QuestionRepository loadCached(){
        try{
            if(Gdx.files!=null&&Gdx.files.local(CACHE_FILE).exists()){
                return new QuestionRepository(parse(Gdx.files.local(CACHE_FILE).readString("UTF-8")));
            }
        }catch(Exception ignored){}
        return null;
    }

    private static void saveCache(String raw){
        try{
            if(Gdx.files!=null)Gdx.files.local(CACHE_FILE).writeString(raw,false,"UTF-8");
        }catch(Exception ignored){}
    }

    static void fetch(AppConfig config,java.util.function.Consumer<QuestionRepository> done){
        Application app=Gdx.app;
        String url=(config!=null&&config.questionsUrl!=null&&!config.questionsUrl.isEmpty())
            ?config.questionsUrl:AppConfig.DEFAULT_QUESTIONS_URL;
        boolean useCache=config==null||config.offlineCache;
        boolean updateOnStart=config==null||config.updateOnStart;
        if(useCache&&!updateOnStart){
            QuestionRepository cached=loadCached();
            if(cached!=null){app.postRunnable(()->done.accept(cached));return;}
        }
        Net.HttpRequest req=new Net.HttpRequest("GET");
        req.setUrl(url);
        req.setHeader("Cache-Control","no-store, no-cache");
        req.setTimeOut(12000);
        Gdx.net.sendHttpRequest(req,new Net.HttpResponseListener(){
            public void handleHttpResponse(Net.HttpResponse r){
                try{
                    if(r.getStatus().getStatusCode()!=200){cancelled();return;}
                    String raw=new String(r.getResult(),java.nio.charset.StandardCharsets.UTF_8);
                    QuestionRepository fresh=new QuestionRepository(parse(raw));
                    if(useCache)saveCache(raw);
                    app.postRunnable(()->done.accept(fresh));
                }catch(RuntimeException e){failed(e);}
            }
            public void cancelled(){
                QuestionRepository fallback=useCache?loadCached():null;
                app.postRunnable(()->done.accept(fallback));
            }
            public void failed(Throwable e){cancelled();}
        });
    }
    Question[] draw(){
        Collections.shuffle(bank);
        return bank.subList(0,15).toArray(new Question[15]);
    }
}

