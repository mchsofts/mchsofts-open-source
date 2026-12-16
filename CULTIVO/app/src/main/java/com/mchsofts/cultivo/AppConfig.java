package com.mchsofts.cultivo;

import com.badlogic.gdx.*;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Fetches and parses remote application configuration from mchsofts.yoo7.com:
 * questions URL & caching, AdMob Banner/Interstitial/Rewarded unit IDs & toggles,
 * and app update checks (optional or forced).
 */
final class AppConfig {
    static final String CONFIG_URL = "https://mchsofts.yoo7.com/h8-cultivo-data.json";
    static final String DEFAULT_QUESTIONS_URL = "https://arabradiofm.com/games/idata.json";
    private static final String CACHE_FILE = "app_config_cache.json";

    String appName = "CULTIVO المثقف";
    String latestVersion = "1.0";

    // Questions section
    boolean questionsEnabled = true;
    String questionsUrl = DEFAULT_QUESTIONS_URL;
    int randomQuestions = 15;
    boolean offlineCache = true;
    boolean updateOnStart = true;

    // Ads section
    boolean bannerEnabled = false;
    String bannerAdUnitId = "";
    boolean interstitialEnabled = false;
    String interstitialAdUnitId = "";
    int interstitialMinIntervalMinutes = 3;
    boolean rewardedEnabled = false;
    String rewardedAdUnitId = "";

    // Update section
    boolean updateEnabled = false;
    String updateLatestVersion = "1.0";
    String updateUrl = "https://play.google.com/store/apps/details?id=com.mchsofts.cultivo";
    boolean forceUpdate = false;

    static AppConfig defaults() {
        return new AppConfig();
    }

    static AppConfig parse(String raw) {
        if (raw == null) throw new IllegalArgumentException("Empty config");
        String cleaned = raw.trim();
        if (!cleaned.isEmpty() && cleaned.charAt(0) == '\ufeff') {
            cleaned = cleaned.substring(1).trim();
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) throw new IllegalArgumentException("Invalid JSON config");
        JsonValue root = new JsonReader().parse(cleaned.substring(start, end + 1));

        AppConfig cfg = new AppConfig();
        cfg.appName = root.getString("app_name", cfg.appName);
        cfg.latestVersion = root.getString("latest_version", cfg.latestVersion);
        cfg.updateLatestVersion = cfg.latestVersion;

        JsonValue q = root.get("questions");
        if (q != null) {
            cfg.questionsEnabled = q.getBoolean("enabled", true);
            String url = q.getString("json_url", DEFAULT_QUESTIONS_URL);
            cfg.questionsUrl = (url == null || url.trim().isEmpty()) ? DEFAULT_QUESTIONS_URL : url.trim();
            cfg.randomQuestions = Math.max(15, q.getInt("random_questions", 15));
            cfg.offlineCache = q.getBoolean("offline_cache", true);
            cfg.updateOnStart = q.getBoolean("update_on_start", true);
        }

        JsonValue ads = root.get("ads");
        if (ads != null) {
            JsonValue banner = ads.get("banner");
            if (banner != null) {
                cfg.bannerEnabled = banner.getBoolean("enabled", false);
                cfg.bannerAdUnitId = safeStr(banner.getString("ad_unit_id", ""));
                if (cfg.bannerAdUnitId.isEmpty()) cfg.bannerEnabled = false;
            }
            JsonValue inter = ads.get("interstitial");
            if (inter != null) {
                cfg.interstitialEnabled = inter.getBoolean("enabled", false);
                cfg.interstitialAdUnitId = safeStr(inter.getString("ad_unit_id", ""));
                cfg.interstitialMinIntervalMinutes = Math.max(0, inter.getInt("minimum_interval_minutes", 3));
                if (cfg.interstitialAdUnitId.isEmpty()) cfg.interstitialEnabled = false;
            }
            JsonValue rew = ads.get("rewarded");
            if (rew != null) {
                cfg.rewardedEnabled = rew.getBoolean("enabled", false);
                cfg.rewardedAdUnitId = safeStr(rew.getString("ad_unit_id", ""));
                if (cfg.rewardedAdUnitId.isEmpty()) cfg.rewardedEnabled = false;
            }
        }

        JsonValue upd = root.get("update");
        if (upd != null) {
            cfg.updateEnabled = upd.getBoolean("enabled", false);
            String lv = safeStr(upd.getString("latest_version", ""));
            if (!lv.isEmpty() && isUpdateAvailable(cfg.latestVersion, lv)) {
                cfg.updateLatestVersion = lv;
            } else {
                cfg.updateLatestVersion = cfg.latestVersion;
            }
            String uUrl = safeStr(upd.getString("update_url", cfg.updateUrl));
            if (!uUrl.isEmpty()) cfg.updateUrl = uUrl;
            cfg.forceUpdate = upd.getBoolean("force_update", false);
        }
        return cfg;
    }

    private static String safeStr(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * Semantic numeric version comparison: returns true if latest > current (e.g. "1.0" < "1.1", "1.2" < "1.10").
     */
    static boolean isUpdateAvailable(String currentVersion, String latestVersion) {
        int[] cur = parseVersionParts(currentVersion);
        int[] lat = parseVersionParts(latestVersion);
        int len = Math.max(cur.length, lat.length);
        for (int i = 0; i < len; i++) {
            int a = i < cur.length ? cur[i] : 0;
            int b = i < lat.length ? lat[i] : 0;
            if (b > a) return true;
            if (b < a) return false;
        }
        return false;
    }

    private static int[] parseVersionParts(String version) {
        if (version == null || version.trim().isEmpty()) return new int[]{0};
        String[] tokens = version.trim().split("\\.");
        int[] nums = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            String digits = tokens[i].replaceAll("[^0-9].*$", "");
            try {
                nums[i] = digits.isEmpty() ? 0 : Integer.parseInt(digits);
            } catch (NumberFormatException e) {
                nums[i] = 0;
            }
        }
        return nums;
    }

    boolean needsUpdate(String currentVersion) {
        return updateEnabled && isUpdateAvailable(currentVersion, updateLatestVersion);
    }

    static AppConfig loadCached() {
        try {
            if (Gdx.files != null && Gdx.files.local(CACHE_FILE).exists()) {
                return parse(Gdx.files.local(CACHE_FILE).readString("UTF-8"));
            }
        } catch (Exception ignored) { }
        return defaults();
    }

    private static void saveCache(String raw) {
        try {
            if (Gdx.files != null) Gdx.files.local(CACHE_FILE).writeString(raw, false, "UTF-8");
        } catch (Exception ignored) { }
    }

    static void fetch(Consumer<AppConfig> done) {
        Application app = Gdx.app;
        Net.HttpRequest req = new Net.HttpRequest("GET");
        req.setUrl(CONFIG_URL);
        req.setHeader("Cache-Control", "no-store, no-cache");
        req.setTimeOut(10000);
        Gdx.net.sendHttpRequest(req, new Net.HttpResponseListener() {
            public void handleHttpResponse(Net.HttpResponse r) {
                try {
                    if (r.getStatus().getStatusCode() != 200) { fallback(); return; }
                    String raw = new String(r.getResult(), StandardCharsets.UTF_8);
                    AppConfig fresh = parse(raw);
                    saveCache(raw);
                    app.postRunnable(() -> done.accept(fresh));
                } catch (RuntimeException e) {
                    fallback();
                }
            }
            public void cancelled() { fallback(); }
            public void failed(Throwable e) { fallback(); }
            private void fallback() {
                AppConfig cached = loadCached();
                app.postRunnable(() -> done.accept(cached));
            }
        });
    }
}
