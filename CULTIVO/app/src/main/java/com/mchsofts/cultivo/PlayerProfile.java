package com.mchsofts.cultivo;

import com.badlogic.gdx.Preferences;

/**
 * Computes player rank, rich statistics, and unlockable achievements from saved Preferences.
 * Pure logic with zero Android UI dependencies so it can be unit-tested cleanly.
 */
final class PlayerProfile {
    static final class Rank {
        final int tier; // 1..6
        final String title;
        final String nextTitle;
        final int xp;
        final int floorXp;
        final int nextXp;
        final int accentColor;

        Rank(int tier, String title, String nextTitle, int xp, int floorXp, int nextXp, int accentColor) {
            this.tier = tier;
            this.title = title;
            this.nextTitle = nextTitle;
            this.xp = xp;
            this.floorXp = floorXp;
            this.nextXp = nextXp;
            this.accentColor = accentColor;
        }

        float progress() {
            if (nextXp <= floorXp) return 1f;
            return Math.max(0f, Math.min(1f, (xp - floorXp) / (float) (nextXp - floorXp)));
        }
    }

    static final class Achievement {
        final int index;
        final String id;
        final String title;
        final String description;
        final int current;
        final int target;
        final boolean formatPoints;

        Achievement(int index, String id, String title, String description, int current, int target, boolean formatPoints) {
            this.index = index;
            this.id = id;
            this.title = title;
            this.description = description;
            this.current = Math.max(0, current);
            this.target = Math.max(1, target);
            this.formatPoints = formatPoints;
        }

        boolean unlocked() {
            return current >= target;
        }

        float progress() {
            return Math.max(0f, Math.min(1f, current / (float) target));
        }

        String progressLabel() {
            int shown = Math.min(current, target);
            if (formatPoints) {
                return GameManager.points(shown) + " / " + GameManager.points(target);
            }
            return shown + " / " + target;
        }
    }

    private static final String[] RANK_TITLES = {
        "مبتدئ المعرفة",
        "باحث واعد",
        "مثقف متميّز",
        "خبير المسابقة",
        "أستاذ المعرفة",
        "أسطورة التحدي"
    };
    private static final int[] RANK_THRESHOLDS = {0, 100, 300, 700, 1400, 2500};
    private static final int[] RANK_COLORS = {
        0xff63c5ff, 0xff46e0b8, 0xffffd859, 0xffffa62b, 0xffd27dff, 0xffffe57f
    };

    static int xp(Preferences prefs) {
        int correct = prefs.getInteger("correct", 0);
        int best = prefs.getInteger("best", 0);
        int wins = prefs.getInteger("wins", 0);
        return correct * 10 + best * 15 + wins * 150;
    }

    static Rank rank(Preferences prefs) {
        int score = xp(prefs);
        int idx = 0;
        for (int i = RANK_THRESHOLDS.length - 1; i >= 0; i--) {
            if (score >= RANK_THRESHOLDS[i]) {
                idx = i;
                break;
            }
        }
        String nextTitle = idx + 1 < RANK_TITLES.length ? RANK_TITLES[idx + 1] : null;
        int nextXp = idx + 1 < RANK_THRESHOLDS.length ? RANK_THRESHOLDS[idx + 1] : RANK_THRESHOLDS[idx];
        return new Rank(idx + 1, RANK_TITLES[idx], nextTitle, score, RANK_THRESHOLDS[idx], nextXp, RANK_COLORS[idx]);
    }

    static int accuracyPercent(Preferences prefs) {
        int correct = prefs.getInteger("correct", 0);
        int wrong = prefs.getInteger("wrong", 0);
        int total = correct + wrong;
        if (total <= 0) return 0;
        return Math.round(correct * 100f / total);
    }

    static int bestStreak(Preferences prefs) {
        return Math.max(prefs.getInteger("bestStreak", 0), prefs.getInteger("best", 0));
    }

    static int totalRounds(Preferences prefs) {
        int recorded = prefs.getInteger("rounds", 0);
        int wins = prefs.getInteger("wins", 0);
        int wrong = prefs.getInteger("wrong", 0);
        return Math.max(recorded, wins + wrong);
    }

    static int totalEarned(Preferences prefs) {
        return Math.max(prefs.getInteger("totalEarned", 0), prefs.getInteger("balance", 0));
    }

    static Achievement[] achievements(Preferences prefs) {
        int correct = prefs.getInteger("correct", 0);
        int best = prefs.getInteger("best", 0);
        int wins = prefs.getInteger("wins", 0);
        int streak = bestStreak(prefs);
        int earned = totalEarned(prefs);
        return new Achievement[] {
            new Achievement(0, "first_answer", "الخطوة الأولى", "أجب عن أول سؤال صحيح", correct, 1, false),
            new Achievement(1, "milestone_5", "بداية واثقة", "بلغ السؤال الخامس في جولة", best, 5, false),
            new Achievement(2, "milestone_10", "نصف القمة", "بلغ السؤال العاشر في جولة", best, 10, false),
            new Achievement(3, "first_win", "بطل التحدي", "أكمل جولة من ١٥ سؤالًا", wins, 1, false),
            new Achievement(4, "streak_7", "سلسلة نارية", "٧ إجابات صحيحة متتالية", streak, 7, false),
            new Achievement(5, "scholar_25", "موسوعة متحركة", "٢٥ إجابة صحيحة إجمالًا", correct, 25, false),
            new Achievement(6, "rich_10k", "جامع النقاط", "اجمع 10K نقطة مكتسبة", earned, 10000, true),
            new Achievement(7, "legend_3", "أسطورة المسرح", "فُز بـ ٣ جولات كاملة", wins, 3, false)
        };
    }

    static int unlockedCount(Achievement[] list) {
        int count = 0;
        for (Achievement a : list) if (a.unlocked()) count++;
        return count;
    }

    static int unlockedMask(Preferences prefs) {
        int mask = 0;
        Achievement[] list = achievements(prefs);
        for (int i = 0; i < list.length; i++) {
            if (list[i].unlocked()) mask |= (1 << i);
        }
        return mask;
    }
}
