package com.mchsofts.cultivo;

import android.graphics.*;
import android.text.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.*;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.*;
import static com.mchsofts.cultivo.Tile.*;

/**
 * Unified studio-grade modal panels matching SettingsPanel's dark-navy and gold broadcast design:
 * Statistics, Achievements & Rank, Game Rules, Prize Ladder, Audience Poll Chart, and Round Results.
 */
final class StudioPanels extends Group {
    enum Mode { STATS, ACHIEVEMENTS, RULES, PRIZES, POLL, RESULT, ABOUT, UPDATE }

    private static final int CARD_W = 860, CARD_H = 1260;
    private final MainGame app;
    private final Group card = new Group();
    private final Tile body, primarySingle, primaryRight, secondaryLeft;

    private Mode mode = Mode.STATS;
    private int[] pollVotes;
    private String[] pollOptions;
    private boolean resultWin, resultTimeout;
    private String resultCorrectAnswer = "";
    private int resultQuestionNum, resultEarned;
    private String updateCurrentVer = "1.0", updateLatestVer = "1.0", updateUrl = "";
    private boolean updateForce;
    private Runnable onPrimary, onSecondary;
    private boolean dismissOnBackdrop = true;
    private int renderNonce;

    StudioPanels(MainGame app) {
        this.app = app;
        setVisible(false);
        addActor(card);
        card.setSize(CARD_W, CARD_H);
        card.setOrigin(CARD_W / 2f, CARD_H / 2f);

        body = addTile(0, 0, CARD_W, CARD_H);
        primarySingle = addTile(230, 1122, 400, 102);
        secondaryLeft = addTile(46, 1122, 366, 102);
        primaryRight = addTile(432, 1122, 382, 102);

        app.press.bindStyled(primarySingle, 0, 0, primarySingle.w, primarySingle.h, 6, 6, PressEffect.Shape.PILL, true,
            1f, 0.90f, 0.52f, () -> isVisible() && primarySingle.isVisible(), false, () -> { if (onPrimary != null) onPrimary.run(); });
        app.press.bindStyled(primaryRight, 0, 0, primaryRight.w, primaryRight.h, 6, 6, PressEffect.Shape.PILL, true,
            1f, 0.90f, 0.52f, () -> isVisible() && primaryRight.isVisible(), false, () -> { if (onPrimary != null) onPrimary.run(); });
        app.press.bindStyled(secondaryLeft, 0, 0, secondaryLeft.w, secondaryLeft.h, 6, 6, PressEffect.Shape.PILL, true,
            0.58f, 0.88f, 1f, () -> isVisible() && secondaryLeft.isVisible(), false, () -> { if (onSecondary != null) onSecondary.run(); });
        // Interactive "mchsofts" badge inside the About page (canvas x=66, top=448, w=220, h=74 -> gdx y=738)
        app.press.bindStyled(body, 66, CARD_H - 448 - 74, 220, 74, 2, 2, PressEffect.Shape.ROUNDED, false,
            0.55f, 0.86f, 1f, () -> isVisible() && mode == Mode.ABOUT, false, () -> Gdx.net.openURI(AppCredits.URL));

        addListener(new InputListener() {
            public boolean touchDown(InputEvent e, float x, float y, int pointer, int button) {
                if (pointer != 0 || !isVisible()) return false;
                // Absorb touches behind modal; tap outside card dismisses informational panels
                float cx = card.getX(), cy = card.getY();
                float cw = CARD_W * card.getScaleX(), ch = CARD_H * card.getScaleY();
                boolean inside = x >= cx && x <= cx + cw && y >= cy && y <= cy + ch;
                if (!inside && dismissOnBackdrop) close();
                return true;
            }
        });
    }

    private Tile addTile(int x, int top, int w, int h) {
        Tile t = new Tile(0, 0, w, h);
        t.setPosition(x, CARD_H - top - h);
        card.addActor(t);
        app.tiles.add(t);
        return t;
    }

    void position(float w, float h) {
        setSize(w, h);
        float scale = Math.min(1f, Math.min((w - 32f) / CARD_W, (h - 64f) / CARD_H));
        card.setScale(scale);
        card.setPosition((w - CARD_W) / 2f, (h - CARD_H) / 2f);
    }

    public void draw(Batch b, float alpha) {
        b.setColor(.005f, .012f, .065f, .85f);
        b.draw(app.lights.pixel, 0, 0, getWidth(), getHeight());
        b.setColor(1, 1, 1, 1);
        super.draw(b, alpha);
    }

    void openStats() {
        mode = Mode.STATS;
        dismissOnBackdrop = true;
        configureDualButtons("الإنجازات", this::openAchievements, "تم", this::close);
        showModal("stats");
    }

    void openAchievements() {
        mode = Mode.ACHIEVEMENTS;
        dismissOnBackdrop = true;
        configureDualButtons("الإحصائيات", this::openStats, "تم", this::close);
        showModal("achievements");
    }

    void openRules() {
        mode = Mode.RULES;
        dismissOnBackdrop = true;
        configureDualButtons("سُلّم الجوائز", this::openPrizes, "تم", this::close);
        showModal("rules");
    }

    void openPrizes() {
        mode = Mode.PRIZES;
        dismissOnBackdrop = true;
        configureDualButtons("قواعد اللعبة", this::openRules, "تم", this::close);
        showModal("prizes");
    }

    void openAbout() {
        mode = Mode.ABOUT;
        dismissOnBackdrop = true;
        configureDualButtons("زيارة الموقع", () -> Gdx.net.openURI(AppCredits.URL), "تم", this::close);
        showModal("about");
    }

    void openUpdate(String currentVer, String latestVer, String url, boolean force) {
        mode = Mode.UPDATE;
        updateCurrentVer = currentVer == null ? "1.0" : currentVer;
        updateLatestVer = latestVer == null ? "1.0" : latestVer;
        updateUrl = url == null ? "" : url;
        updateForce = force;
        dismissOnBackdrop = !force;
        Runnable openStore = () -> {
            if (!updateUrl.isEmpty()) Gdx.net.openURI(updateUrl);
            if (!updateForce) close();
        };
        if (force) {
            configureSingleButton("تحديث الآن", openStore);
        } else {
            configureDualButtons("تخطّي", this::close, "تحديث الآن", openStore);
        }
        showModal("update");
    }

    void openPoll(int[] votes, String[] options) {
        mode = Mode.POLL;
        pollVotes = votes;
        pollOptions = options;
        dismissOnBackdrop = true;
        configureSingleButton("متابعة", this::close);
        showModal("poll");
    }

    void openResult(boolean win, boolean timeout, String correctAnswer, int questionNum, int earned,
                    Runnable onNewRound, Runnable onHome) {
        mode = Mode.RESULT;
        resultWin = win;
        resultTimeout = timeout;
        resultCorrectAnswer = correctAnswer == null ? "" : correctAnswer;
        resultQuestionNum = questionNum;
        resultEarned = earned;
        dismissOnBackdrop = false;
        configureDualButtons("الرئيسية", () -> { close(); onHome.run(); },
            "جولة جديدة", () -> { close(); onNewRound.run(); });
        showModal(win ? "win" : "loss");
    }

    private void configureSingleButton(String primaryText, Runnable primaryAction) {
        primarySingle.setVisible(true);
        primaryRight.setVisible(false);
        secondaryLeft.setVisible(false);
        onPrimary = primaryAction;
        onSecondary = null;
        drawGoldButton(primarySingle, primaryText);
    }

    private void configureDualButtons(String secondaryText, Runnable secondaryAction,
                                      String primaryText, Runnable primaryAction) {
        primarySingle.setVisible(false);
        primaryRight.setVisible(true);
        secondaryLeft.setVisible(true);
        onPrimary = primaryAction;
        onSecondary = secondaryAction;
        drawSecondaryButton(secondaryLeft, secondaryText);
        drawGoldButton(primaryRight, primaryText);
    }

    private void showModal(String kind) {
        boolean alreadyOpen = isVisible();
        app.press.reset();
        app.modal = kind;
        redraw();
        setVisible(true);
        toFront();
        app.press.toFront();
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        app.updateBackIntercept();
        app.stage.setKeyboardFocus(this);
        if (!alreadyOpen) {
            float targetScale = Math.min(1f, Math.min((getWidth() - 32f) / CARD_W, (getHeight() - 64f) / CARD_H));
            card.clearActions();
            card.setScale(targetScale * .94f);
            card.getColor().a = 0;
            card.addAction(parallel(fadeIn(.15f), scaleTo(targetScale, targetScale, .2f, Interpolation.pow3Out)));
        }
    }

    void close() {
        app.stage.cancelTouchFocus();
        app.press.reset();
        Gdx.input.setCatchKey(Input.Keys.BACK, false);
        app.stage.setKeyboardFocus(null);
        setVisible(false);
        app.modal = "";
        app.last = 0;
        app.updateBackIntercept();
    }

    boolean onBack() {
        if (!isVisible()) return false;
        if (mode == Mode.UPDATE && updateForce) return true;
        if (dismissOnBackdrop) close();
        else if (onSecondary != null) onSecondary.run();
        return true;
    }

    void redraw() {
        renderNonce++;
        if (primarySingle.isVisible()) {
            String txt = mode == Mode.POLL ? "متابعة" : (mode == Mode.UPDATE ? "تحديث الآن" : "تم");
            primarySingle.key = null;
            drawGoldButton(primarySingle, txt);
        }
        if (primaryRight.isVisible()) {
            primaryRight.key = null;
            secondaryLeft.key = null;
            if (mode == Mode.STATS) { drawSecondaryButton(secondaryLeft, "الإنجازات"); drawGoldButton(primaryRight, "تم"); }
            else if (mode == Mode.ACHIEVEMENTS) { drawSecondaryButton(secondaryLeft, "الإحصائيات"); drawGoldButton(primaryRight, "تم"); }
            else if (mode == Mode.RULES) { drawSecondaryButton(secondaryLeft, "سُلّم الجوائز"); drawGoldButton(primaryRight, "تم"); }
            else if (mode == Mode.PRIZES) { drawSecondaryButton(secondaryLeft, "قواعد اللعبة"); drawGoldButton(primaryRight, "تم"); }
            else if (mode == Mode.ABOUT) { drawSecondaryButton(secondaryLeft, "زيارة الموقع"); drawGoldButton(primaryRight, "تم"); }
            else if (mode == Mode.UPDATE) { drawSecondaryButton(secondaryLeft, "تخطّي"); drawGoldButton(primaryRight, "تحديث الآن"); }
            else if (mode == Mode.RESULT) { drawSecondaryButton(secondaryLeft, "الرئيسية"); drawGoldButton(primaryRight, "جولة جديدة"); }
        }
        body.update(mode.name() + "_" + renderNonce, c -> {
            drawCardFrame(c, mode == Mode.RESULT && resultWin);
            switch (mode) {
                case STATS: paintStats(c); break;
                case ACHIEVEMENTS: paintAchievements(c); break;
                case RULES: paintRules(c); break;
                case PRIZES: paintPrizes(c); break;
                case POLL: paintPoll(c); break;
                case RESULT: paintResult(c); break;
                case ABOUT: paintAbout(c); break;
                case UPDATE: paintUpdate(c); break;
            }
        });
    }

    // ==================== Shared Paint Helpers ====================

    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        return p;
    }

    private static Paint stroke(int color, float width) {
        Paint p = fill(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    private static Paint vGrad(float y0, float y1, int a, int b) {
        Paint p = fill(a);
        p.setShader(new LinearGradient(0, y0, 0, y1, a, b, Shader.TileMode.CLAMP));
        return p;
    }

    private static Paint hGrad(float x0, float x1, int a, int b) {
        Paint p = fill(a);
        p.setShader(new LinearGradient(x0, 0, x1, 0, a, b, Shader.TileMode.CLAMP));
        return p;
    }

    private static void drawCardFrame(Canvas c, boolean goldenTheme) {
        int borderTop = goldenTheme ? 0xfffff4b8 : 0xffffedaa;
        int borderBot = goldenTheme ? 0xffffa600 : 0xffd78921;
        c.drawRoundRect(5, 5, CARD_W - 5, CARD_H - 5, 60, 60, vGrad(0, CARD_H, borderTop, borderBot));
        c.drawRoundRect(11, 11, CARD_W - 11, CARD_H - 11, 55, 55,
            vGrad(0, 520, goldenTheme ? 0xff284688 : 0xff173a85, 0xff060f30));
        // Subtle inner rim highlight
        c.drawRoundRect(16, 16, CARD_W - 16, CARD_H - 16, 51, 51, stroke(0x28ffffff, 2));
        // Top ambient studio spotlight glow
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(CARD_W / 2f, 90, 340,
            goldenTheme ? 0x38ffcf48 : 0x2a4da3ff, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(16, 16, CARD_W - 16, 380, glow);
    }

    private static void drawHeader(Canvas c, String title) {
        Paint line = fill(0xff5084d5);
        line.setStrokeWidth(2.5f);
        c.drawLine(58, 78, 212, 78, line);
        c.drawLine(648, 78, 802, 78, line);
        label(c, "✦", 204, 42, 66, 72, 36, YELLOW);
        label(c, "✦", 590, 42, 66, 72, 36, YELLOW);
        label(c, title, 265, 22, 330, 108, 48, WHITE);
    }

    private static void drawSubCard(Canvas c, float x, float y, float w, float h, float r,
                                    int border, int topCol, int botCol) {
        c.drawRoundRect(x, y, x + w, y + h, r, r, fill(border));
        c.drawRoundRect(x + 2.5f, y + 2.5f, x + w - 2.5f, y + h - 2.5f, r - 2, r - 2,
            vGrad(y, y + h, topCol, botCol));
    }

    private static void drawProgressBar(Canvas c, float x, float y, float w, float h, float ratio,
                                        int fillStart, int fillEnd) {
        float r = h / 2f;
        c.drawRoundRect(x, y, x + w, y + h, r, r, fill(0xff203563));
        float clamped = Math.max(0f, Math.min(1f, ratio));
        float fw = w * clamped;
        if (fw > 4f) {
            c.drawRoundRect(x, y, x + Math.max(h, fw), y + h, r, r, hGrad(x, x + w, fillStart, fillEnd));
            // Glossy top highlight inside bar
            c.drawRoundRect(x + 4, y + 2, x + Math.max(h, fw) - 4, y + h * 0.45f, r, r, fill(0x40ffffff));
        }
    }

    private static void drawTextRight(Canvas c, String text, float rightX, float baselineY, int size, int color, boolean bold) {
        Paint p = fill(color);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTextSize(size);
        if (bold) p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setShadowLayer(3, 0, 2, 0x99000018);
        c.drawText(text, rightX, baselineY, p);
    }

    private static void drawTextLeft(Canvas c, String text, float leftX, float baselineY, int size, int color, boolean bold) {
        Paint p = fill(color);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(size);
        if (bold) p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setShadowLayer(3, 0, 2, 0x99000018);
        c.drawText(text, leftX, baselineY, p);
    }

    private static void drawParagraphRtl(Canvas c, String text, int x, int y, int width, int height, int size, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setShadowLayer(2, 0, 2, 0x88000018);
        StaticLayout layout;
        do {
            p.setTextSize(size--);
            layout = StaticLayout.Builder.obtain(text, 0, text.length(), p, width)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.12f)
                .setIncludePad(false).build();
        } while (layout.getHeight() > height && size > 14);
        c.save();
        c.translate(x, y + (height - layout.getHeight()) * 0.5f);
        layout.draw(c);
        c.restore();
    }

    private static void drawGoldButton(Tile t, String text) {
        t.update("gold_" + text, c -> {
            c.drawRoundRect(4, 4, t.w - 4, t.h - 4, 46, 46, fill(0xffffefb9));
            c.drawRoundRect(8, 8, t.w - 8, t.h - 8, 42, 42, vGrad(8, t.h - 8, 0xffffed87, 0xffef9207));
            label(c, text, 10, 0, t.w - 20, t.h, 39, 0xff101530);
        });
    }

    private static void drawSecondaryButton(Tile t, String text) {
        t.update("sec_" + text, c -> {
            c.drawRoundRect(4, 4, t.w - 4, t.h - 4, 46, 46, fill(0xff5480cc));
            c.drawRoundRect(7, 7, t.w - 7, t.h - 7, 43, 43, vGrad(7, t.h - 7, 0xff1a3470, 0xff0d1d46));
            label(c, text, 10, 0, t.w - 20, t.h, 33, WHITE);
        });
    }

    // ==================== Vector Studio Icons ====================

    private static void drawIconBadge(Canvas c, float cx, float cy, float r, int tint, int kind) {
        // Soft aura + circular badge
        c.drawCircle(cx, cy, r + 5, fill((tint & 0x00ffffff) | 0x26000000));
        c.drawCircle(cx, cy, r, vGrad(cy - r, cy + r, (tint & 0x00ffffff) | 0x45000000, 0xff0b183d));
        c.drawCircle(cx, cy, r, stroke(tint, 3f));

        Paint p = fill(tint);
        Paint s = stroke(tint, 4.5f);
        switch (kind) {
            case 0: // Checkmark
                Path ck = new Path();
                ck.moveTo(cx - r * .42f, cy + r * .02f);
                ck.lineTo(cx - r * .10f, cy + r * .36f);
                ck.lineTo(cx + r * .44f, cy - r * .32f);
                c.drawPath(ck, stroke(tint, 6f));
                break;
            case 1: // Trophy
                c.drawRoundRect(cx - r * .38f, cy - r * .40f, cx + r * .38f, cy + r * .08f, 10, 10, p);
                c.drawRect(cx - r * .10f, cy + r * .06f, cx + r * .10f, cy + r * .32f, p);
                c.drawRoundRect(cx - r * .34f, cy + r * .28f, cx + r * .34f, cy + r * .42f, 5, 5, p);
                c.drawArc(cx - r * .58f, cy - r * .32f, cx - r * .24f, cy + r * .04f, 90, 180, false, s);
                c.drawArc(cx + r * .24f, cy - r * .32f, cx + r * .58f, cy + r * .04f, -90, 180, false, s);
                break;
            case 2: // Flame / Streak
                Path fl = new Path();
                fl.moveTo(cx, cy - r * .50f);
                fl.cubicTo(cx + r * .46f, cy - r * .05f, cx + r * .42f, cy + r * .44f, cx, cy + r * .46f);
                fl.cubicTo(cx - r * .42f, cy + r * .44f, cx - r * .46f, cy - r * .05f, cx, cy - r * .50f);
                c.drawPath(fl, p);
                c.drawCircle(cx, cy + r * .16f, r * .16f, fill(0xfffff2b2));
                break;
            case 3: // Clock
                c.drawCircle(cx, cy, r * .45f, s);
                c.drawLine(cx, cy, cx, cy - r * .27f, stroke(tint, 4.5f));
                c.drawLine(cx, cy, cx + r * .22f, cy + r * .12f, stroke(tint, 4.5f));
                break;
            case 4: // Lightning
                Path lt = new Path();
                lt.moveTo(cx + r * .10f, cy - r * .48f);
                lt.lineTo(cx - r * .30f, cy + r * .04f);
                lt.lineTo(cx + r * .02f, cy + r * .04f);
                lt.lineTo(cx - r * .14f, cy + r * .48f);
                lt.lineTo(cx + r * .34f, cy - r * .06f);
                lt.lineTo(cx + r * .02f, cy - r * .06f);
                lt.close();
                c.drawPath(lt, p);
                break;
            case 5: // Star
                drawStar(c, cx, cy, r * .48f, r * .22f, p);
                break;
            case 6: // Crown
                Path cr = new Path();
                cr.moveTo(cx - r * .46f, cy + r * .30f);
                cr.lineTo(cx - r * .52f, cy - r * .22f);
                cr.lineTo(cx - r * .18f, cy + r * .02f);
                cr.lineTo(cx, cy - r * .38f);
                cr.lineTo(cx + r * .18f, cy + r * .02f);
                cr.lineTo(cx + r * .52f, cy - r * .22f);
                cr.lineTo(cx + r * .46f, cy + r * .30f);
                cr.close();
                c.drawPath(cr, p);
                c.drawRoundRect(cx - r * .46f, cy + r * .28f, cx + r * .46f, cy + r * .42f, 4, 4, fill(0xfffff2b2));
                break;
            case 7: // Layers / Rounds
                c.drawRoundRect(cx - r * .42f, cy - r * .36f, cx + r * .42f, cy - r * .14f, 6, 6, p);
                c.drawRoundRect(cx - r * .42f, cy - r * .04f, cx + r * .42f, cy + r * .14f, 6, 6, fill((tint & 0x00ffffff) | 0xbb000000));
                c.drawRoundRect(cx - r * .42f, cy + r * .24f, cx + r * .42f, cy + r * .42f, 6, 6, fill((tint & 0x00ffffff) | 0x77000000));
                break;
            default: // Shield / Cloud-Save
                Path sh = new Path();
                sh.moveTo(cx, cy - r * .46f);
                sh.lineTo(cx + r * .40f, cy - r * .26f);
                sh.lineTo(cx + r * .34f, cy + r * .18f);
                sh.lineTo(cx, cy + r * .46f);
                sh.lineTo(cx - r * .34f, cy + r * .18f);
                sh.lineTo(cx - r * .40f, cy - r * .26f);
                sh.close();
                c.drawPath(sh, p);
                break;
        }
    }

    private static void drawStar(Canvas c, float cx, float cy, float outerR, float innerR, Paint paint) {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2.0 + i * Math.PI / 5.0;
            float r = (i % 2 == 0) ? outerR : innerR;
            float x = cx + (float) (Math.cos(ang) * r);
            float y = cy + (float) (Math.sin(ang) * r);
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        c.drawPath(p, paint);
    }

    // ==================== Page 1: Statistics ====================

    private void paintStats(Canvas c) {
        drawHeader(c, "الإحصائيات");
        PlayerProfile.Rank rank = PlayerProfile.rank(app.player);
        int balance = app.player.getInteger("balance", 0);
        int correct = app.player.getInteger("correct", 0);
        int wins = app.player.getInteger("wins", 0);
        int best = app.player.getInteger("best", 0);
        int accuracy = PlayerProfile.accuracyPercent(app.player);
        int streak = PlayerProfile.bestStreak(app.player);
        int rounds = PlayerProfile.totalRounds(app.player);
        int fastest = app.player.getInteger("fastest", 0);
        int earned = PlayerProfile.totalEarned(app.player);

        // 1. Player Profile & Rank Hero Card
        drawSubCard(c, 42, 134, 776, 198, 30, 0xff5a7cc2, 0xff1c3a7a, 0xff0c1c45);
        // Right side: Crown/Rank emblem + Name + Rank badge
        drawIconBadge(c, 750, 200, 38, rank.accentColor, 6);
        drawTextRight(c, app.name(), 694, 194, 36, WHITE, true);
        // Rank pill
        c.drawRoundRect(460, 209, 694, 249, 20, 20, fill(0x33ffffff));
        c.drawRoundRect(460, 209, 694, 249, 20, 20, stroke(rank.accentColor, 2f));
        label(c, rank.title, 466, 210, 222, 38, 23, rank.accentColor);

        // Left side: Balance pill + Cloud sync indicator
        drawSubCard(c, 64, 154, 248, 86, 22, 0xffc69435, 0xff2b2e4d, 0xff131936);
        drawStar(c, 280, 197, 17, 8, fill(YELLOW));
        label(c, GameManager.points(balance), 74, 158, 180, 50, 36, YELLOW);
        label(c, "الرصيد الحالي", 74, 204, 180, 30, 20, 0xffc8d8f5);

        // Sync status badge (concise so it never collides with rank progress label)
        boolean cloudOk = app.cloud != null && app.cloud.status.contains("Google");
        String syncLabel = cloudOk ? "Google Play Games"
            : (app.cloud != null && app.cloud.status.contains("مؤقت") ? "حفظ محلي مؤقت" : "الحفظ المحلي");
        c.drawCircle(80, 268, 7, fill(cloudOk ? 0xff28e88a : 0xff62b6ff));
        drawTextLeft(c, syncLabel, 98, 276, 21, 0xffa7c0e8, false);

        // XP Progress bar inside hero card
        String xpLabel = rank.nextTitle != null
            ? "الرتبة التالية: " + rank.nextTitle
            : "أعلى رتبة في المسابقة ★";
        drawTextRight(c, xpLabel, 788, 276, 21, 0xffd2e2ff, false);
        drawProgressBar(c, 68, 294, 720, 16, rank.progress(), 0xff3cb5ff, rank.accentColor);

        // 2. Performance Progress Card (Accuracy + Best Run)
        drawSubCard(c, 42, 350, 776, 186, 28, 0xff355699, 0xff152e66, 0xff0a193f);
        // Accuracy bar
        drawTextRight(c, "نسبة الدقة", 788, 396, 27, WHITE, true);
        drawTextLeft(c, "\u200e" + accuracy + "%", 72, 396, 28, 0xff46f0b0, true);
        drawProgressBar(c, 72, 412, 716, 18, accuracy / 100f, 0xff17a2ff, 0xff2ee89a);
        // Best round progress bar
        drawTextRight(c, "أفضل تقدم في الجولة", 788, 476, 27, WHITE, true);
        drawTextLeft(c, "\u200e" + best + " / 15", 72, 476, 28, YELLOW, true);
        drawProgressBar(c, 72, 492, 716, 18, best / 15f, 0xfff59e0b, 0xffffe566);
        // Milestone ticks at 5 & 10
        Paint tick = fill(0xaaffffff);
        c.drawRect(72 + 716 * (5 / 15f) - 1, 490, 72 + 716 * (5 / 15f) + 1, 512, tick);
        c.drawRect(72 + 716 * (10 / 15f) - 1, 490, 72 + 716 * (10 / 15f) + 1, 512, tick);

        // 3. 6 Metric Stat Cards (2 columns x 3 rows)
        String[] labels = {
            "إجابات صحيحة", "مرات الفوز",
            "أطول سلسلة", "الجولات المُلعوبة",
            "أسرع إجابة", "إجمالي المكتسب"
        };
        String[] values = {
            "\u200e" + correct, "\u200e" + wins,
            "\u200e" + streak, "\u200e" + rounds,
            fastest > 0 ? (fastest + " ثانية") : "—", "\u200e" + GameManager.points(earned)
        };
        int[] colors = {
            0xff2ee89a, YELLOW,
            0xffff9233, 0xff52b8ff,
            0xfffee440, 0xffc882ff
        };
        int[] icons = {0, 1, 2, 7, 4, 5};

        for (int i = 0; i < 6; i++) {
            int col = i % 2; // 0 = right column for RTL balance, 1 = left column
            int row = i / 2;
            float x = (col == 0) ? 442 : 42;
            float y = 556 + row * 182;
            drawSubCard(c, x, y, 376, 164, 26, 0xff32518f, 0xff162f68, 0xff0b1a40);
            drawIconBadge(c, x + 312, y + 82, 36, colors[i], icons[i]);
            drawTextRight(c, values[i], x + 256, y + 78, 38, WHITE, true);
            drawTextRight(c, labels[i], x + 256, y + 124, 24, 0xffb3c9ef, false);
        }
    }

    // ==================== Page 2: Achievements ====================

    private void paintAchievements(Canvas c) {
        drawHeader(c, "الإنجازات");
        PlayerProfile.Rank rank = PlayerProfile.rank(app.player);
        PlayerProfile.Achievement[] list = PlayerProfile.achievements(app.player);
        int unlocked = PlayerProfile.unlockedCount(list);

        // Top Trophy Summary Banner
        drawSubCard(c, 42, 134, 776, 150, 28, 0xffc69435, 0xff1f3c7c, 0xff0d1c46);
        drawIconBadge(c, 748, 198, 40, YELLOW, 1);
        drawTextRight(c, "رتبتك: " + rank.title, 690, 184, 32, WHITE, true);
        drawTextRight(c, "الأوسمة المفتوحة  " + unlocked + " من " + list.length, 690, 224, 24, YELLOW, false);
        drawTextLeft(c, "\u200e" + Math.round(unlocked * 100f / list.length) + "%", 72, 206, 36, YELLOW, true);
        drawProgressBar(c, 72, 248, 716, 16, unlocked / (float) list.length, 0xffef9700, 0xffffef7a);

        // 8 Achievement Cards (2 cols x 4 rows)
        int[] icons = {0, 5, 5, 1, 2, 7, 4, 6};
        for (int i = 0; i < list.length; i++) {
            PlayerProfile.Achievement a = list[i];
            int col = i % 2;
            int row = i / 2;
            float x = (col == 0) ? 442 : 42;
            float y = 304 + row * 198;
            boolean done = a.unlocked();

            int border = done ? 0xffe4aa3a : 0xff2d477d;
            int topCol = done ? 0xff243b73 : 0xff122552;
            int botCol = done ? 0xff10204a : 0xff0a1535;
            drawSubCard(c, x, y, 376, 180, 24, border, topCol, botCol);

            // Subtle gold sheen inside unlocked achievements
            if (done) {
                Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
                sheen.setShader(new RadialGradient(x + 318, y + 54, 140, 0x33ffd859, 0x00000000, Shader.TileMode.CLAMP));
                c.drawRoundRect(x + 3, y + 3, x + 373, y + 177, 22, 22, sheen);
            }

            // Icon emblem on top right
            drawIconBadge(c, x + 322, y + 56, 30, done ? YELLOW : 0xff6e84b0, icons[i % icons.length]);

            // Status pill on top left
            int pillBg = done ? 0x332ee89a : 0x2278a0e6;
            int pillCol = done ? 0xff45f2a8 : 0xff9eb6df;
            c.drawRoundRect(x + 14, y + 14, x + 120, y + 46, 15, 15, fill(pillBg));
            label(c, done ? "مفتوح ✓" : "\u200e" + a.progressLabel(), (int) x + 16, (int) y + 14, 102, 32, 19, pillCol);

            // Title & Description
            drawTextRight(c, a.title, x + 282, y + 70, 25, done ? WHITE : 0xffd2def5, true);
            drawParagraphRtl(c, a.description, (int) x + 18, (int) y + 88, 338, 52, 20, done ? 0xffe8eefc : 0xff8ea6cf);

            // Mini progress bar
            drawProgressBar(c, x + 20, y + 148, 336, 12, a.progress(),
                done ? 0xff2ee89a : 0xff3b7cff, done ? 0xffffe566 : 0xff64c8ff);
        }
    }

    // ==================== Page 3: Game Rules ====================

    private void paintRules(Canvas c) {
        drawHeader(c, "قواعد اللعبة");

        // Card 1: Round Structure & Milestones
        drawSubCard(c, 42, 134, 776, 206, 28, 0xffc69435, 0xff1c3978, 0xff0c1b42);
        drawIconBadge(c, 750, 198, 38, YELLOW, 1);
        drawTextRight(c, "نظام الجولة والتدرّج", 694, 184, 31, YELLOW, true);
        drawParagraphRtl(c, "تتكون كل جولة من ١٥ سؤالًا متدرّج الجوائز من 100 حتى 100K نقطة، مع احتفالية خاصة عند الأسئلة ٥ و ١٠ و ١٥.",
            66, 194, 628, 86, 24, 0xffeef4ff);
        // Visual milestone track
        float trackY = 304;
        c.drawRoundRect(74, trackY - 4, 782, trackY + 4, 4, 4, hGrad(74, 782, 0xff2957a8, 0xffffd859));
        String[] stops = {"15 👑", "10 ★", "5 ★", "1"};
        float[] stopX = {112, 330, 548, 756};
        for (int i = 0; i < stops.length; i++) {
            boolean gold = i < 3;
            c.drawRoundRect(stopX[i] - 46, trackY - 20, stopX[i] + 46, trackY + 20, 18, 18,
                fill(gold ? 0xff2b3668 : 0xff172d5e));
            c.drawRoundRect(stopX[i] - 46, trackY - 20, stopX[i] + 46, trackY + 20, 18, 18,
                stroke(gold ? YELLOW : 0xff5a8be0, 2.2f));
            label(c, stops[i], (int) stopX[i] - 44, (int) trackY - 18, 88, 36, 21, gold ? YELLOW : WHITE);
        }

        // Card 2: Timer & End of Round
        drawSubCard(c, 42, 358, 776, 172, 28, 0xff3b68b8, 0xff163069, 0xff0a193f);
        drawIconBadge(c, 750, 444, 38, 0xff52d1ff, 3);
        drawTextRight(c, "الوقت المحدد (٣٠ ثانية)", 694, 408, 30, 0xff7ae0ff, true);
        drawParagraphRtl(c, "لكل سؤال ٣٠ ثانية للإجابة؛ يتحوّل العداد إلى تحذير في آخر ١٠ ثوانٍ. الخطأ أو نفاد الوقت ينهي الجولة دون خصم رصيدك.",
            66, 418, 628, 98, 24, 0xffe4eeff);

        // Card 3: Lifelines (3 visual rows matching board colors)
        drawSubCard(c, 42, 548, 776, 336, 28, 0xff4c6cb0, 0xff152e64, 0xff09183c);
        drawTextRight(c, "وسائل المساعدة المتاحة", 784, 594, 30, YELLOW, true);
        drawTextLeft(c, "وسيلة واحدة لكل سؤال", 72, 592, 21, 0xff9ec0f2, false);

        String[] hBadges = {"لكل سؤال", "مرة بالمرحلة", "مرة بالمرحلة"};
        String[] hTitles = {"شاهد إعلانًا لحذف إجابتين (مجانًا)", "حذف إجابتين 50:50 (500 نقطة)", "مساعدة الجمهور (1,000 نقطة)"};
        String[] hDescs = {
            "متاحة مرة واحدة لكل سؤال دون استهلاك حصة المرحلة",
            "تختار إما 50:50 أو الجمهور مرة واحدة في كل مرحلة (1–5، 6–10، 11–15)",
            "تختار إما الجمهور أو 50:50 مرة واحدة في كل مرحلة مع رسم بياني للتصويت"
        };
        int[] hColors = {0xffb84dff, 0xffff4d6d, 0xff2eb8ff};

        for (int i = 0; i < 3; i++) {
            float ry = 616 + i * 86;
            drawSubCard(c, 66, ry, 728, 74, 20, (hColors[i] & 0x00ffffff) | 0x88000000, 0xff122452, 0xff0b1738);
            // Cost/Type pill on left
            c.drawRoundRect(80, ry + 15, 224, ry + 59, 18, 18, fill((hColors[i] & 0x00ffffff) | 0x33000000));
            c.drawRoundRect(80, ry + 15, 224, ry + 59, 18, 18, stroke(hColors[i], 2f));
            label(c, hBadges[i], 82, (int) ry + 16, 140, 42, 21, WHITE);
            // Title & description on right
            drawTextRight(c, hTitles[i], 774, ry + 34, 24, WHITE, true);
            drawTextRight(c, hDescs[i], 774, ry + 61, 19, 0xffb7cdf2, false);
        }

        // Card 4: Points, Saving & Ranks
        drawSubCard(c, 42, 902, 776, 186, 28, 0xff2b937a, 0xff113358, 0xff091a38);
        drawIconBadge(c, 750, 995, 38, 0xff36e8a0, 8);
        drawTextRight(c, "النقاط، الحفظ التلقائي والرتب", 694, 952, 30, 0xff5cf2b8, true);
        drawParagraphRtl(c, "تُضاف نقاط كل إجابة صحيحة فورًا إلى رصيدك الدائم، وتُحفظ جولتك تلقائيًا للعودة في أي وقت. كلما تقدّمت فتحت أوسمة ورتبًا أعلى.",
            66, 962, 628, 110, 24, 0xffe4f5ee);
    }

    // ==================== Page 4: Prize Ladder ====================

    private void paintPrizes(Canvas c) {
        drawHeader(c, "سُلّم الجوائز");
        int[] prizes = app.prizes();
        int currentIdx = (app.game != null && app.game.active()) ? app.game.r.index : -1;

        // Grand Prize Hero Banner (#15)
        boolean atGrand = currentIdx == 14;
        drawSubCard(c, 42, 134, 776, 132, 28, atGrand ? 0xff4de4ff : 0xffffe57f, 0xff4f3a12, 0xff1e1b38);
        drawIconBadge(c, 748, 200, 38, YELLOW, 6);
        drawTextRight(c, "السؤال ١٥  —  الجائزة الكبرى", 690, 188, 30, YELLOW, true);
        drawTextRight(c, "أكمل جميع الأسئلة لتفوز بوسام بطل التحدي", 690, 228, 22, 0xfff5e4b8, false);
        label(c, "\u200f\u200e" + GameManager.points(prizes[14]) + "\u200f نقطة", 64, 162, 220, 74, 38, WHITE);

        // 14 steps in 2 columns (right col: 1..7 bottom-to-top or top-to-bottom -> top-to-bottom 1..7 right, 8..14 left)
        for (int i = 0; i < 14; i++) {
            int col = i < 7 ? 0 : 1; // 0 = right column (Q1..Q7), 1 = left column (Q8..Q14)
            int row = i % 7;
            float x = (col == 0) ? 442 : 42;
            float y = 286 + row * 115;
            boolean milestone = AnswerVoice.milestone(i + 1);
            boolean current = (i == currentIdx);
            boolean passed = (currentIdx > i);

            int border = current ? 0xff3ee0ff : (milestone ? 0xffe3aa38 : (passed ? 0xff2dd48f : 0xff32508c));
            int topCol = current ? 0xff184b8c : (milestone ? 0xff2b3869 : 0xff142b5e);
            int botCol = current ? 0xff0d2858 : (milestone ? 0xff151f46 : 0xff0a183b);
            drawSubCard(c, x, y, 376, 100, 22, border, topCol, botCol);

            // Step number circle on right
            int numBg = current ? 0xff22c8ff : (milestone ? YELLOW : (passed ? 0xff28d489 : 0xff254280));
            int numFg = (milestone || current || passed) ? 0xff0a132b : WHITE;
            c.drawCircle(x + 330, y + 50, 26, fill(numBg));
            label(c, passed ? "✓" : ("\u200e" + (i + 1)), (int) x + 304, (int) y + 24, 52, 52, 26, numFg);

            // Label & Milestone/Current tag
            String tag = current ? "سؤالك الحالي" : (milestone ? "محطة احتفالية ★" : "السؤال " + (i + 1));
            drawTextRight(c, tag, x + 292, y + 44, 21, current ? 0xff7ae8ff : (milestone ? YELLOW : 0xffb3c9ef), milestone || current);
            drawTextRight(c, "\u200f\u200e" + GameManager.points(prizes[i]) + "\u200f نقطة", x + 292, y + 80, 30, WHITE, true);
        }
    }

    // ==================== Page 5: Audience Poll Chart ====================

    private void paintPoll(Canvas c) {
        drawHeader(c, "مساعدة الجمهور");
        int[] votes = pollVotes != null ? pollVotes : new int[]{70, 10, 10, 10};
        String[] letters = {"A", "B", "C", "D"};
        int topIdx = 0;
        for (int i = 1; i < 4; i++) if (votes[i] > votes[topIdx]) topIdx = i;

        // Chart container
        drawSubCard(c, 42, 146, 776, 686, 30, 0xff3b68b8, 0xff132b61, 0xff091638);
        label(c, "نتائج تصويت جمهور المسرح", 80, 166, 700, 48, 30, 0xffb8d4ff);

        // Horizontal grid lines (25%, 50%, 75%, 100%)
        float chartLeft = 104, chartRight = 776, chartTop = 264, chartBottom = 708;
        float chartH = chartBottom - chartTop;
        Paint grid = stroke(0x2885b2ff, 2f);
        for (int step = 0; step <= 4; step++) {
            float gy = chartBottom - chartH * (step / 4f);
            c.drawLine(chartLeft, gy, chartRight, gy, grid);
            if (step > 0) {
                drawTextLeft(c, "\u200e" + (step * 25) + "%", 56, gy + 7, 18, 0xff7697cf, false);
            }
        }

        // 4 Vertical Bars
        float colW = (chartRight - chartLeft) / 4f;
        for (int i = 0; i < 4; i++) {
            int pct = Math.max(0, Math.min(100, votes[i]));
            boolean isTop = (i == topIdx && pct > 0);
            boolean eliminated = (pct == 0);
            float bx = chartLeft + i * colW + (colW - 96) / 2f;
            float bh = Math.max(eliminated ? 10f : 26f, chartH * (pct / 100f));
            float by = chartBottom - bh;

            if (isTop) {
                c.drawRoundRect(bx - 4, by - 4, bx + 100, chartBottom, 18, 18, fill(0x33ffd859));
                c.drawRoundRect(bx, by, bx + 96, chartBottom, 16, 16, vGrad(by, chartBottom, 0xffffea75, 0xffee8b00));
                c.drawRoundRect(bx, by, bx + 96, chartBottom, 16, 16, stroke(0xfffff5be, 2.5f));
            } else if (!eliminated) {
                c.drawRoundRect(bx, by, bx + 96, chartBottom, 16, 16, vGrad(by, chartBottom, 0xff36b5ff, 0xff1554b5));
                c.drawRoundRect(bx, by, bx + 96, chartBottom, 16, 16, stroke(0x887ad4ff, 2f));
            } else {
                c.drawRoundRect(bx, by, bx + 96, chartBottom, 8, 8, fill(0xff253559));
            }

            // Percentage above bar
            label(c, eliminated ? "—" : ("\u200e" + pct + "%"), (int) bx - 16, (int) by - 54, 128, 46,
                isTop ? 34 : 28, isTop ? YELLOW : (eliminated ? 0xff62769c : WHITE));

            // Letter badge below bar
            c.drawRoundRect(bx + 12, chartBottom + 20, bx + 84, chartBottom + 86, 20, 20,
                fill(isTop ? 0xffeaa218 : (eliminated ? 0xff1a2645 : 0xff1b3c7d)));
            label(c, letters[i], (int) bx + 12, (int) chartBottom + 20, 72, 66, 36,
                isTop ? 0xff101530 : (eliminated ? 0xff65789c : YELLOW));
        }

        // Bottom Recommendation Summary Card
        drawSubCard(c, 42, 856, 776, 224, 28, 0xffc69435, 0xff1c3773, 0xff0b1a40);
        String topOption = (pollOptions != null && topIdx < pollOptions.length) ? pollOptions[topIdx] : "";
        label(c, "\u200fالاختيار الأرجح:  \u200e" + letters[topIdx] + "\u200f  بنسبة  \u200e" + votes[topIdx] + "%",
            68, 876, 724, 54, 30, YELLOW);
        drawSubCard(c, 74, 944, 712, 108, 22, 0xff466cb5, 0xff10234f, 0xff091636);
        label(c, topOption, 92, 954, 676, 88, 34, WHITE);
    }

    // ==================== Page 6: Round Summary (Win / Loss) ====================

    private void paintResult(Canvas c) {
        drawHeader(c, resultWin ? "مبروك الفوز" : (resultTimeout ? "انتهى الوقت" : "نهاية الجولة"));

        // Hero Emblem & Headline
        drawIconBadge(c, CARD_W / 2f, 242, 74, resultWin ? YELLOW : (resultTimeout ? 0xffffa62b : 0xffff4d64),
            resultWin ? 6 : (resultTimeout ? 3 : 5));
        String headline = resultWin
            ? "★  بطل CULTIVO المثقف  ★"
            : (resultTimeout ? "انتهى وقت الإجابة!" : "إجابة خاطئة");
        String subtitle = resultWin
            ? "أجبت ببراعة عن جميع الأسئلة الـ ١٥!"
            : "أحسنت المحاولة — يمكنك بدء جولة جديدة فورًا";
        label(c, headline, 60, 342, 740, 68, 44, resultWin ? YELLOW : WHITE);
        label(c, subtitle, 60, 412, 740, 52, 27, 0xffc2d7fa);

        // Correct Answer Reveal Card (on loss/timeout) or Victory Banner (on win)
        if (!resultWin && !resultCorrectAnswer.isEmpty()) {
            drawSubCard(c, 46, 492, 768, 208, 28, 0xff2ee89a, 0xff0e3a54, 0xff071f36);
            label(c, "الإجابة الصحيحة كانت", 74, 514, 712, 48, 28, 0xff5ef5b8);
            label(c, resultCorrectAnswer, 74, 566, 712, 114, 42, WHITE);
        } else {
            drawSubCard(c, 46, 492, 768, 208, 28, 0xffffe57f, 0xff3b365e, 0xff161c42);
            label(c, "أتممت المسابقة الكاملة بنجاح", 74, 526, 712, 58, 34, YELLOW);
            label(c, "تُضاف الجوائز تلقائيًا إلى رصيدك الدائم", 74, 594, 712, 56, 26, WHITE);
        }

        // Round Stats Summary Row (2 side-by-side cards)
        drawSubCard(c, 442, 730, 372, 174, 26, 0xff466cb5, 0xff162f68, 0xff0b1a40);
        label(c, "التقدّم في الجولة", 458, 750, 340, 44, 25, 0xffb3c9ef);
        label(c, "\u200e" + resultQuestionNum + " / 15", 458, 800, 340, 74, 46, WHITE);

        drawSubCard(c, 46, 730, 372, 174, 26, 0xffc69435, 0xff22325c, 0xff0d193a);
        label(c, "نقاط هذه الجولة", 62, 750, 340, 44, 25, 0xfff5d88e);
        label(c, "\u200e+" + GameManager.points(resultEarned), 62, 800, 340, 74, 46, YELLOW);

        // Total Balance & Best Strip
        drawSubCard(c, 46, 926, 768, 134, 24, 0xff355699, 0xff132859, 0xff091638);
        int bal = app.player.getInteger("balance", 0);
        int best = app.player.getInteger("best", 0);
        drawTextRight(c, "الرصيد الكلي:  " + GameManager.points(bal) + " نقطة", 778, 982, 27, YELLOW, true);
        drawTextRight(c, "أفضل رقم قياسي شخصي:  " + best + " / 15", 778, 1026, 24, 0xffc2d7fa, false);
        drawIconBadge(c, 114, 993, 34, YELLOW, 5);
    }

    // ==================== Page 7: About & Open-Source Rights ====================

    private void paintAbout(Canvas c) {
        AppCredits.requireIntact();
        drawHeader(c, "حول اللعبة");

        // 1. Game Identity & Version Hero Card
        drawSubCard(c, 42, 134, 776, 238, 30, 0xffe4aa3a, 0xff223d7e, 0xff0d1c45);
        drawIconBadge(c, CARD_W / 2f, 198, 42, YELLOW, 6);
        label(c, "CULTIVO المثقف", 80, 248, 700, 56, 42, WHITE);
        label(c, "مسابقة ثقافية ممتعة — ١٥ سؤالًا عبر ٣ مراحل", 80, 300, 700, 34, 22, 0xffc2d8fc);
        // Version pill
        c.drawRoundRect(310, 336, 550, 366, 15, 15, fill(0x33ffd859));
        c.drawRoundRect(310, 336, 550, 366, 15, 15, stroke(YELLOW, 1.8f));
        label(c, "\u200fالإصدار  \u200e" + app.appVersion(), 316, 336, 228, 30, 21, YELLOW);

        // 2. Developer & Official Website Card
        drawSubCard(c, 42, 392, 776, 186, 28, 0xff466cb5, 0xff163069, 0xff0a193f);
        drawIconBadge(c, 748, 485, 38, 0xff52d1ff, 5);
        drawTextRight(c, "تطوير وبرمجة", 690, 444, 24, 0xffa8c4f0, false);
        drawTextRight(c, "\u200e" + AppCredits.SITE, 690, 496, 38, YELLOW, true);
        drawTextRight(c, "المبرمج والموقع الرسمي للمشروع", 690, 540, 22, 0xffd2e2ff, false);
        // Left site tag badge
        drawSubCard(c, 66, 448, 220, 74, 22, 0xff3b80d8, 0xff193c82, 0xff0d2252);
        label(c, "\u200e" + AppCredits.BRAND, 72, 456, 208, 58, 29, WHITE);

        // 3. Open-Source License & Copyright Notice Card
        drawSubCard(c, 42, 598, 776, 314, 28, 0xff2fa688, 0xff113358, 0xff081936);
        drawIconBadge(c, 748, 668, 36, 0xff3ee8a6, 8);
        drawTextRight(c, "لعبة مفتوحة المصدر وحقوق الملكية", 690, 678, 29, 0xff5cf2b8, true);
        drawParagraphRtl(c, AppCredits.OPEN_SOURCE_NOTICE, 68, 712, 718, 114, 24, 0xffeef6ff);
        // Highlighted rights strip
        drawSubCard(c, 66, 834, 728, 58, 18, 0xffc69435, 0xff242e57, 0xff121938);
        label(c, AppCredits.RIGHTS_LINE, 76, 840, 708, 46, 23, YELLOW);

        // 4. Compact Feature Summary Strip (3 mini cards)
        String[] fTitles = {"١٥ سؤالًا", "٣ مراحل", "حفظ سحابي"};
        String[] fSubs = {"متدرّجة الجوائز", "بوسائل مساعدة", "Play Games"};
        int[] fIcons = {1, 2, 8};
        int[] fColors = {YELLOW, 0xffff9233, 0xff52b8ff};
        for (int i = 0; i < 3; i++) {
            float fx = 42 + (2 - i) * 264; // RTL order right to left
            drawSubCard(c, fx, 932, 248, 148, 24, 0xff32518f, 0xff152e64, 0xff0a183b);
            drawIconBadge(c, fx + 124, 976, 26, fColors[i], fIcons[i]);
            label(c, fTitles[i], (int) fx + 10, 1008, 228, 36, 25, WHITE);
            label(c, fSubs[i], (int) fx + 10, 1042, 228, 30, 19, 0xffa7c0e8);
        }
    }

    // ==================== Page 8: App Update Prompt ====================

    private void paintUpdate(Canvas c) {
        drawHeader(c, "تحديث جديد");

        // Hero badge & headline
        drawIconBadge(c, CARD_W / 2f, 258, 72, updateForce ? 0xffffa62b : YELLOW, 4);
        String headline = updateForce ? "تحديث مطلوب للمتابعة" : "يتوفر إصدار جديد من اللعبة!";
        String sub = updateForce
            ? "يرجى تحديث CULTIVO المثقف الآن للاستمرار في اللعب"
            : "حدّث اللعبة للحصول على أحدث التحسينات والأسئلة";
        label(c, headline, 56, 356, 748, 66, 40, YELLOW);
        label(c, sub, 56, 424, 748, 52, 26, 0xffc6dafb);

        // Version comparison cards (Current vs New)
        drawSubCard(c, 442, 514, 372, 186, 26, 0xff3b68b8, 0xff152e64, 0xff0a183b);
        label(c, "الإصدار الحالي", 458, 536, 340, 44, 25, 0xffa8c4f0);
        label(c, "\u200e" + updateCurrentVer, 458, 590, 340, 80, 48, WHITE);

        drawSubCard(c, 46, 514, 372, 186, 26, 0xffe4aa3a, 0xff28396e, 0xff111e46);
        label(c, "الإصدار الجديد ★", 62, 536, 340, 44, 25, YELLOW);
        label(c, "\u200e" + updateLatestVer, 62, 590, 340, 80, 48, YELLOW);

        // Detailed notice card
        drawSubCard(c, 46, 732, 768, 226, 28, updateForce ? 0xffd97732 : 0xff2fa688, 0xff12315a, 0xff081836);
        drawIconBadge(c, 744, 845, 36, updateForce ? 0xffffb04d : 0xff3ee8a6, 8);
        String bodyText = updateForce
            ? "يحتوي هذا التحديث على تغييرات أساسية وتحسينات مهمة في الأداء والأسئلة. لا يمكن تخطّي هذا التحديث."
            : "يتضمن الإصدار الجديد تحسينات في الأداء والتجربة وإضافات جديدة. يمكنك التحديث الآن أو التخطّي والتحديث لاحقًا.";
        drawParagraphRtl(c, bodyText, 74, 756, 616, 178, 26, 0xffeef6ff);

        // Store link preview bar
        drawSubCard(c, 46, 982, 768, 88, 22, 0xff355699, 0xff132859, 0xff091638);
        label(c, "سيتم توجيهك إلى صفحة التحديث الرسمية لتطبيق CULTIVO المثقف", 66, 996, 728, 60, 23, 0xffb8d4ff);
    }
}
