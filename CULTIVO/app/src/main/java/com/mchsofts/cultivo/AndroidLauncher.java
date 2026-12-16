package com.mchsofts.cultivo;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import com.badlogic.gdx.backends.android.*;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.interstitial.*;
import com.google.android.gms.ads.rewarded.*;
import java.util.function.Consumer;

public class AndroidLauncher extends AndroidApplication {
    private static final String AD_PREFS = "ad_timing";
    private static final String KEY_LAST_INTERSTITIAL = "last_interstitial_ms";

    private MainGame mainGame;
    private Object backCallback;
    private boolean backRegistered;

    private FrameLayout bannerBox;
    private AdView bannerView;
    private String activeBannerUnit = "";
    private boolean bannerLoadedOnce;

    private RewardedAd rewardedReady;
    private boolean rewardedLoading;
    private InterstitialAd interstitialReady;
    private boolean interstitialLoading;

    private AppConfig adConfig;
    private boolean adsSdkReady;

    public void onCreate(Bundle state) {
        super.onCreate(state);
        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useImmersiveMode = true;
        config.useAccelerometer = config.useCompass = false;
        if (!getString(R.string.games_project_id).equals("0"))
            com.google.android.gms.games.PlayGamesSdk.initialize(this);

        mainGame = new MainGame(this);
        View gameView = initializeForView(mainGame, config);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff040a21);
        root.addView(gameView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bannerBox = new FrameLayout(this);
        bannerBox.setBackgroundColor(0xff040a21);
        bannerBox.setVisibility(View.GONE);
        root.addView(bannerBox, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        if (android.os.Build.VERSION.SDK_INT >= 33) {
            backCallback = (android.window.OnBackInvokedCallback) () -> postRunnable(() -> {
                if (mainGame != null) mainGame.handleBack();
            });
        }
        new Thread(() -> MobileAds.initialize(this, status -> runOnUiThread(() -> {
            adsSdkReady = true;
            syncAds();
        }))).start();
    }

    void applyAdConfig(AppConfig cfg) {
        runOnUiThread(() -> {
            if (isDestroyed()) return;
            adConfig = cfg;
            syncAds();
        });
    }

    private void syncAds() {
        if (!adsSdkReady || adConfig == null || isDestroyed()) return;
        syncBanner();
        loadRewarded();
        loadInterstitial();
    }

    private void syncBanner() {
        if (!adConfig.bannerEnabled || adConfig.bannerAdUnitId.isEmpty()) {
            if (bannerView != null) {
                bannerBox.removeAllViews();
                bannerView.destroy();
                bannerView = null;
                activeBannerUnit = "";
                bannerLoadedOnce = false;
            }
            bannerBox.setVisibility(View.GONE);
            return;
        }
        if (bannerView != null && adConfig.bannerAdUnitId.equals(activeBannerUnit)) {
            if (bannerLoadedOnce) bannerBox.setVisibility(View.VISIBLE);
            return;
        }
        if (bannerView != null) {
            bannerBox.removeAllViews();
            bannerView.destroy();
            bannerView = null;
            bannerLoadedOnce = false;
        }
        activeBannerUnit = adConfig.bannerAdUnitId;
        AdView view = new AdView(this);
        view.setAdUnitId(activeBannerUnit);
        view.setAdSize(adaptiveBannerSize());
        view.setAdListener(new AdListener() {
            public void onAdLoaded() {
                if (isDestroyed() || bannerView != view) return;
                bannerLoadedOnce = true;
                if (adConfig != null && adConfig.bannerEnabled) {
                    bannerBox.setVisibility(View.VISIBLE);
                }
            }
            public void onAdFailedToLoad(LoadAdError error) {
                if (isDestroyed() || bannerView != view) return;
                if (!bannerLoadedOnce) bannerBox.setVisibility(View.GONE);
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        bannerBox.removeAllViews();
        bannerBox.addView(view, lp);
        bannerView = view;
        view.loadAd(new AdRequest.Builder().build());
    }

    private AdSize adaptiveBannerSize() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int widthPx = dm.widthPixels;
        int widthDp = Math.max(320, Math.round(widthPx / Math.max(1f, dm.density)));
        return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, widthDp);
    }

    private void loadRewarded() {
        if (!adsSdkReady || adConfig == null || !adConfig.rewardedEnabled || adConfig.rewardedAdUnitId.isEmpty()) {
            rewardedReady = null;
            return;
        }
        if (rewardedLoading || isDestroyed() || rewardedReady != null) return;
        rewardedLoading = true;
        RewardedAd.load(this, adConfig.rewardedAdUnitId,
            new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
                public void onAdLoaded(RewardedAd ad) { rewardedReady = ad; rewardedLoading = false; }
                public void onAdFailedToLoad(LoadAdError error) { rewardedLoading = false; }
            });
    }

    private void loadInterstitial() {
        if (!adsSdkReady || adConfig == null || !adConfig.interstitialEnabled || adConfig.interstitialAdUnitId.isEmpty()) {
            interstitialReady = null;
            return;
        }
        if (interstitialLoading || isDestroyed() || interstitialReady != null) return;
        interstitialLoading = true;
        InterstitialAd.load(this, adConfig.interstitialAdUnitId,
            new AdRequest.Builder().build(), new InterstitialAdLoadCallback() {
                public void onAdLoaded(InterstitialAd ad) { interstitialReady = ad; interstitialLoading = false; }
                public void onAdFailedToLoad(LoadAdError error) { interstitialLoading = false; }
            });
    }

    static boolean interstitialCooldownElapsed(long lastShownMs, long nowMs, int minIntervalMinutes) {
        if (minIntervalMinutes <= 0 || lastShownMs <= 0) return true;
        long minMs = minIntervalMinutes * 60_000L;
        return (nowMs - lastShownMs) >= minMs;
    }

    void showInterstitialOnLoss(Runnable onComplete) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || adConfig == null || !adConfig.interstitialEnabled) {
                postRunnable(onComplete);
                return;
            }
            SharedPreferences sp = getSharedPreferences(AD_PREFS, MODE_PRIVATE);
            long lastMs = sp.getLong(KEY_LAST_INTERSTITIAL, 0L);
            long nowMs = System.currentTimeMillis();
            if (!interstitialCooldownElapsed(lastMs, nowMs, adConfig.interstitialMinIntervalMinutes)) {
                loadInterstitial();
                postRunnable(onComplete);
                return;
            }
            InterstitialAd ad = interstitialReady;
            interstitialReady = null;
            if (ad == null) {
                loadInterstitial();
                postRunnable(onComplete);
                return;
            }
            sp.edit().putLong(KEY_LAST_INTERSTITIAL, nowMs).apply();
            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                public void onAdDismissedFullScreenContent() {
                    postRunnable(onComplete);
                    loadInterstitial();
                }
                public void onAdFailedToShowFullScreenContent(AdError error) {
                    postRunnable(onComplete);
                    loadInterstitial();
                }
            });
            ad.show(this);
        });
    }

    void reward(Consumer<Boolean> result) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || adConfig == null || !adConfig.rewardedEnabled) {
                postRunnable(() -> result.accept(false));
                return;
            }
            RewardedAd ad = rewardedReady;
            rewardedReady = null;
            if (ad == null) {
                postRunnable(() -> result.accept(false));
                loadRewarded();
                return;
            }
            boolean[] earned = {false};
            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                public void onAdDismissedFullScreenContent() {
                    postRunnable(() -> result.accept(earned[0]));
                    loadRewarded();
                }
                public void onAdFailedToShowFullScreenContent(AdError error) {
                    postRunnable(() -> result.accept(false));
                    loadRewarded();
                }
            });
            ad.show(this, item -> earned[0] = true);
        });
    }

    void setInterceptBack(boolean intercept) {
        if (android.os.Build.VERSION.SDK_INT < 33 || backCallback == null) return;
        runOnUiThread(() -> {
            if (isDestroyed() || intercept == backRegistered) return;
            backRegistered = intercept;
            android.window.OnBackInvokedCallback cb = (android.window.OnBackInvokedCallback) backCallback;
            if (intercept) {
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
            } else {
                getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(cb);
            }
        });
    }

    void haptic() {
        runOnUiThread(() -> {
            if (isDestroyed()) return;
            View v = getWindow() != null ? getWindow().getDecorView() : null;
            if (v != null) v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        });
    }

    String versionName() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return (v == null || v.trim().isEmpty()) ? "1.0" : v;
        } catch (Exception e) {
            return "1.0";
        }
    }

    @Override
    protected void onPause() {
        if (bannerView != null) bannerView.pause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bannerView != null) bannerView.resume();
    }

    @Override
    protected void onDestroy() {
        if (bannerView != null) {
            bannerView.destroy();
            bannerView = null;
        }
        super.onDestroy();
    }
}
