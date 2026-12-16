package com.mchsofts.cultivo;

import org.junit.Test;
import static org.junit.Assert.*;

public class AppConfigTest {
    private static final String SAMPLE_JSON = "{\n" +
        "  \"app_name\": \"CULTIVO المثقف\",\n" +
        "  \"latest_version\": \"1.0\",\n" +
        "  \"questions\": {\n" +
        "    \"enabled\": true,\n" +
        "    \"json_url\": \"https://arabradiofm.com/games/idata.json\",\n" +
        "    \"random_questions\": 15,\n" +
        "    \"offline_cache\": true,\n" +
        "    \"update_on_start\": true\n" +
        "  },\n" +
        "  \"ads\": {\n" +
        "    \"banner\": {\n" +
        "      \"enabled\": true,\n" +
        "      \"ad_unit_id\": \"ca-app-pub-9069895492217919/4788469426\"\n" +
        "    },\n" +
        "    \"interstitial\": {\n" +
        "      \"enabled\": true,\n" +
        "      \"ad_unit_id\": \"ca-app-pub-9069895492217919/6124783586\",\n" +
        "      \"minimum_interval_minutes\": 3\n" +
        "    },\n" +
        "    \"rewarded\": {\n" +
        "      \"enabled\": true,\n" +
        "      \"ad_unit_id\": \"ca-app-pub-9069895492217919/8260810574\",\n" +
        "      \"reward\": { \"type\": \"lifeline_5050\", \"amount\": 1 }\n" +
        "    }\n" +
        "  },\n" +
        "  \"update\": {\n" +
        "    \"enabled\": true,\n" +
        "    \"latest_version\": \"1.2\",\n" +
        "    \"update_url\": \"https://play.google.com/store/apps/details?id=com.mchsofts.cultivo\",\n" +
        "    \"force_update\": false\n" +
        "  }\n" +
        "}";

    @Test public void parsesFullRemoteSchema() {
        AppConfig cfg = AppConfig.parse(SAMPLE_JSON);
        assertEquals("CULTIVO المثقف", cfg.appName);
        assertTrue(cfg.questionsEnabled);
        assertEquals("https://arabradiofm.com/games/idata.json", cfg.questionsUrl);
        assertEquals(15, cfg.randomQuestions);
        assertTrue(cfg.offlineCache);
        assertTrue(cfg.updateOnStart);

        assertTrue(cfg.bannerEnabled);
        assertEquals("ca-app-pub-9069895492217919/4788469426", cfg.bannerAdUnitId);
        assertTrue(cfg.interstitialEnabled);
        assertEquals("ca-app-pub-9069895492217919/6124783586", cfg.interstitialAdUnitId);
        assertEquals(3, cfg.interstitialMinIntervalMinutes);
        assertTrue(cfg.rewardedEnabled);
        assertEquals("ca-app-pub-9069895492217919/8260810574", cfg.rewardedAdUnitId);

        assertTrue(cfg.updateEnabled);
        assertEquals("1.2", cfg.updateLatestVersion);
        assertEquals("https://play.google.com/store/apps/details?id=com.mchsofts.cultivo", cfg.updateUrl);
        assertFalse(cfg.forceUpdate);
        assertTrue(cfg.needsUpdate("1.0"));
        assertFalse(cfg.needsUpdate("1.2"));
        assertFalse(cfg.needsUpdate("2.0"));
    }

    @Test public void disablesBannerWhenTurnedOff() {
        AppConfig cfg = AppConfig.parse(SAMPLE_JSON.replace("\"enabled\": true,\n      \"ad_unit_id\": \"ca-app-pub-9069895492217919/4788469426\"",
            "\"enabled\": false,\n      \"ad_unit_id\": \"ca-app-pub-9069895492217919/4788469426\""));
        assertFalse(cfg.bannerEnabled);
        assertTrue(cfg.interstitialEnabled);
    }

    @Test public void versionComparisonHandlesMultiDigitAndPatch() {
        assertFalse(AppConfig.isUpdateAvailable("1.0", "1.0"));
        assertFalse(AppConfig.isUpdateAvailable("1.0.0", "1.0"));
        assertFalse(AppConfig.isUpdateAvailable("2.0", "1.9.9"));
        assertTrue(AppConfig.isUpdateAvailable("1.0", "1.1"));
        assertTrue(AppConfig.isUpdateAvailable("1.2", "1.10"));
        assertTrue(AppConfig.isUpdateAvailable("1.0", "1.0.1"));
        assertTrue(AppConfig.isUpdateAvailable("1.9", "2.0"));
    }

    @Test public void topLevelLatestVersionTriggersUpdateEvenIfNestedIsOlder() {
        String json = SAMPLE_JSON
            .replace("\"latest_version\": \"1.0\"", "\"latest_version\": \"2.0\"")
            .replace("\"latest_version\": \"1.2\"", "\"latest_version\": \"1.0\"");
        AppConfig cfg = AppConfig.parse(json);
        assertEquals("2.0", cfg.updateLatestVersion);
        assertTrue(cfg.needsUpdate("1.0"));
    }

    @Test public void interstitialCooldownRespectsMinimumMinutes() {
        long t0 = 1_000_000L;
        // First time ever (lastShownMs == 0): allowed
        assertTrue(AndroidLauncher.interstitialCooldownElapsed(0L, t0, 3));
        // 2 minutes 59 seconds later: blocked
        assertFalse(AndroidLauncher.interstitialCooldownElapsed(t0, t0 + 179_000L, 3));
        // Exactly 3 minutes later: allowed
        assertTrue(AndroidLauncher.interstitialCooldownElapsed(t0, t0 + 180_000L, 3));
        // 0-minute interval: always allowed
        assertTrue(AndroidLauncher.interstitialCooldownElapsed(t0, t0 + 1000L, 0));
    }
}
