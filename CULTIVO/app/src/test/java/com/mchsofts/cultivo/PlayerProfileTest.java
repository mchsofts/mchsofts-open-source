package com.mchsofts.cultivo;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import org.junit.*;
import static org.junit.Assert.*;

public class PlayerProfileTest {
    Preferences prefs;
    GameManager g;

    @Before public void setup() throws Exception {
        Gdx.files = (Files) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{Files.class},
            (p, m, a) -> new FileHandle("src/main/assets/" + a[0]));
        Gdx.net = (Net) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{Net.class}, (p, m, a) -> null);
        prefs = new HeadlessPreferences(new FileHandle(java.nio.file.Files.createTempDirectory("profile").resolve("player.xml").toFile()));
        Gdx.app = (Application) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{Application.class}, (p, m, a) -> prefs);
        ArrayList<Question> bank = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Question q = new Question();
            q.id = "q" + i;
            q.category = "ثقافة";
            q.question = "سؤال " + i;
            q.options = new String[]{"أ", "ب", "ج", "د"};
            q.correct_answer = q.options[i % 4];
            bank.add(q);
        }
        g = new GameManager(new QuestionRepository(bank), prefs, () -> {});
    }

    @Test public void rankAndAchievementsProgress() {
        assertEquals(1, PlayerProfile.rank(prefs).tier);
        assertEquals(0, PlayerProfile.unlockedCount(PlayerProfile.achievements(prefs)));
        assertEquals(0, PlayerProfile.accuracyPercent(prefs));

        // Answer 5 questions correctly
        for (int i = 0; i < 5; i++) {
            g.tick(4f);
            g.choose(g.current().correct());
            assertTrue(g.advance());
        }
        assertEquals(5, g.r.answered);
        assertEquals(3350, g.r.earned);
        assertEquals(100, PlayerProfile.accuracyPercent(prefs));
        assertEquals(5, PlayerProfile.bestStreak(prefs));
        assertEquals(4, prefs.getInteger("fastest"));

        // First answer & milestone 5 should be unlocked
        int mask = PlayerProfile.unlockedMask(prefs);
        assertTrue((mask & (1 << 0)) != 0);
        assertTrue((mask & (1 << 1)) != 0);
        assertFalse((mask & (1 << 2)) != 0);
        assertTrue(PlayerProfile.rank(prefs).tier >= 2);

        // Wrong answer resets current streak but keeps bestStreak and updates accuracy
        int wrongOpt = (g.current().correct() + 1) % 4;
        g.choose(wrongOpt);
        assertEquals(1, prefs.getInteger("wrong"));
        assertEquals(0, prefs.getInteger("streak"));
        assertEquals(5, PlayerProfile.bestStreak(prefs));
        assertEquals(83, PlayerProfile.accuracyPercent(prefs));
        assertEquals(1, PlayerProfile.totalRounds(prefs));
    }

    @Test public void audienceVotesValidAndDeterministic() {
        int[] v1 = g.audienceVotes();
        int[] v2 = g.audienceVotes();
        assertArrayEquals(v1, v2);
        int sum = 0;
        for (int v : v1) {
            assertTrue(v > 0);
            sum += v;
        }
        assertEquals(100, sum);
        int right = g.current().correct();
        assertTrue(v1[right] >= 58);

        // After 50:50, hidden options have 0% and total is still 100%
        assertTrue(g.half(false));
        int[] vHalf = g.audienceVotes();
        int sumHalf = 0;
        for (int i = 0; i < 4; i++) {
            if (g.hidden(i)) assertEquals(0, vHalf[i]);
            else assertTrue(vHalf[i] > 0);
            sumHalf += vHalf[i];
        }
        assertEquals(100, sumHalf);
        assertTrue(vHalf[right] >= 78);
    }

    @Test public void lifelinePerQuestionAndPerStageRules() {
        g.balance = 5000;
        // Stage 1 (Q1..5): Using Watch Ad on Q1 blocks all other helps on Q1, does NOT consume Stage 1 paid slot
        assertTrue(g.canAdHalf());
        assertTrue(g.canPaidHalf());
        assertTrue(g.canPoll());
        assertTrue(g.half(false));
        assertFalse(g.canAdHalf());
        assertFalse(g.half(true));
        assertFalse(g.poll());
        assertFalse(g.stagePaidUsed());

        // Advance to Q2 (still Stage 1): Watch Ad + Paid 50:50 + Poll are all available again
        g.choose(g.current().correct());
        assertTrue(g.advance());
        assertEquals(0, g.stage());
        assertTrue(g.canPaidHalf());
        assertTrue(g.canPoll());

        // Use Paid 50:50 on Q2 -> blocks Watch Ad & Poll on Q2 AND exhausts Stage 1 paid slot
        assertTrue(g.half(true));
        assertTrue(g.stagePaidUsed());
        assertFalse(g.half(false));
        assertFalse(g.poll());

        // Advance to Q3..Q5 (still Stage 1): Paid 50:50 & Poll stay blocked, Watch Ad works once per question!
        for (int q = 2; q < 5; q++) {
            g.choose(g.current().correct());
            assertTrue(g.advance());
            assertEquals(0, g.stage());
            assertTrue(g.stagePaidUsed());
            assertFalse(g.half(true));
            assertFalse(g.poll());
            assertTrue(g.canAdHalf());
            assertTrue(g.half(false));
            assertFalse(g.half(false));
        }

        // Advance to Q6 (Stage 2, index 5): Paid lifeline slot resets!
        g.choose(g.current().correct());
        assertTrue(g.advance());
        assertEquals(1, g.stage());
        assertFalse(g.stagePaidUsed());
        assertTrue(g.canPaidHalf());
        assertTrue(g.canPoll());

        // Use Audience Poll on Q6 -> blocks Watch Ad & 50:50 on Q6 AND exhausts Stage 2 paid slot
        assertTrue(g.poll());
        assertTrue(g.stagePaidUsed());
        assertFalse(g.half(false));
        assertFalse(g.half(true));
        assertTrue(g.canPoll()); // can still re-view the active poll chart on Q6

        // Advance to Q7..Q10: Paid 50:50 & Poll blocked; Watch Ad still available
        for (int q = 6; q < 10; q++) {
            g.choose(g.current().correct());
            assertTrue(g.advance());
            assertEquals(1, g.stage());
            assertTrue(g.stagePaidUsed());
            assertFalse(g.half(true));
            assertFalse(g.poll());
            assertTrue(g.canAdHalf());
        }

        // Advance to Q11 (Stage 3, index 10): Paid lifeline slot resets for Stage 3!
        g.choose(g.current().correct());
        assertTrue(g.advance());
        assertEquals(2, g.stage());
        assertFalse(g.stagePaidUsed());
        assertTrue(g.canPaidHalf());
        assertTrue(g.canPoll());
    }

    @Test public void creditsIntegrityVerification() {
        assertTrue(AppCredits.intact());
        AppCredits.requireIntact();
        // Removing or replacing mchsofts / mchsofts.com must fail verification
        assertFalse(AppCredits.isIntact("", AppCredits.SITE, AppCredits.URL, AppCredits.RIGHTS_LINE, AppCredits.OPEN_SOURCE_NOTICE));
        assertFalse(AppCredits.isIntact("otherdev", "otherdev.com", "https://otherdev.com", "© otherdev — otherdev.com", "otherdev"));
        assertFalse(AppCredits.isIntact(AppCredits.BRAND, AppCredits.SITE, AppCredits.URL, "no rights", AppCredits.OPEN_SOURCE_NOTICE));
        assertFalse(AppCredits.isIntact(AppCredits.BRAND, AppCredits.SITE, AppCredits.URL, AppCredits.RIGHTS_LINE, "removed notice"));
    }
}
