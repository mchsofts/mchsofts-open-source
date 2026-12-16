package com.mchsofts.cultivo;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.badlogic.gdx.files.FileHandle;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;
import java.lang.reflect.Proxy;

public class RoundTest {
    GameManager g;
    @Before public void setup() throws Exception {
        Gdx.files=(Files)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Files.class},(p,m,a)->new FileHandle("src/main/assets/"+a[0]));
        Gdx.net=(Net)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Net.class},(p,m,a)->null);
        Preferences prefs=new HeadlessPreferences(new FileHandle(java.nio.file.Files.createTempDirectory("quiz").resolve("player.xml").toFile()));
        Gdx.app=(Application)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Application.class},(p,m,a)->prefs);
        ArrayList<Question> bank=new ArrayList<>();
        for(int i=0;i<20;i++){
            Question q=new Question();q.id=""+i;q.question="fixture"+i;
            q.options=new String[]{"a","b","c","d"};q.correct_answer=q.options[i%4];bank.add(q);
        }
        g=new GameManager(new QuestionRepository(bank));
        assertFalse(prefs.getString("progress").contains("fixture"));
    }
    @Test public void newPlayer(){
        assertEquals(0,g.balance);assertFalse(g.half(true));assertFalse(g.poll());
        g.choose(g.current().correct());assertTrue(g.advance());
        assertEquals(g.prizes[0],new GameManager(g.repo).balance);
    }
    @Test public void syncEarnAndSpend(){
        int[] writes={0};
        GameManager session=new GameManager(g.repo,g.prefs,()->writes[0]++);
        for(int i=0;i<3;i++){
            session.choose(session.current().correct());
            session.advance();
        }
        assertEquals(3,writes[0]);assertEquals(3,g.prefs.getInteger("correct"));
        assertTrue(session.half(true));assertEquals(4,writes[0]);
        session.save();assertEquals(4,writes[0]);
        assertEquals(350,g.prefs.getInteger("balance"));
    }
    @Test public void compact(){
        assertEquals("0",GameManager.points(0));
        assertEquals("999",GameManager.points(999));
        assertEquals("1K",GameManager.points(1000));
        assertEquals("12.5K",GameManager.points(12500));
        assertEquals("999.9K",GameManager.points(999999));
        assertEquals("1M",GameManager.points(1000000));
        assertEquals("1.2M",GameManager.points(1250000));
    }
    @Test public void win(){
        Set<String> seen=new HashSet<>();
        int expected=g.balance;
        for(int i=0;i<15;i++){
            assertTrue(seen.add(g.current().id));assertEquals(i,g.r.index);
            assertEquals(30,g.r.left,0);
            g.choose(g.current().correct());
            g.choose((g.current().correct()+1)%4);
            expected+=g.prizes[i];assertEquals(i<14,g.advance());
            assertEquals(expected,g.balance);
        }
        assertEquals(-3,g.r.pick);assertFalse(g.advance());assertEquals(expected,g.balance);
    }
    @Test public void helpAndResume(){
        g.balance=2450;
        g.tick(12);assertTrue(g.half(true));assertFalse(g.half(false));
        assertEquals(2,Integer.bitCount(g.r.mask));assertFalse(g.hidden(g.current().correct()));
        GameManager copy=new GameManager(g.repo);
        assertEquals(g.r.mask,copy.r.mask);assertEquals(1950,copy.balance);
        assertEquals(18,copy.r.left,0);
        for(int i=0;i<15;i++)assertEquals(g.r.questions[i].id,copy.r.questions[i].id);
    }
    @Test public void timeout(){
        g.tick(31);g.choose(g.current().correct());assertEquals(-2,g.r.pick);
        assertFalse(g.half(true));assertFalse(g.advance());
    }
    @Test public void wrong(){
        g.balance=0;assertFalse(g.half(true));assertTrue(g.half(false));
        for(int i=0;i<4;i++)if(i!=g.current().correct())g.choose(i);
        assertFalse(g.active());assertFalse(g.advance());assertEquals(0,g.balance);
    }
    @Test(expected=RuntimeException.class) public void invalid(){QuestionRepository.parse("{}");}
}




