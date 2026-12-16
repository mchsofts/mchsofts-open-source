package com.mchsofts.cultivo;

import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Studio-grade tactile button press overlay:
 * - Anti-aliased GPU SDF shader (exact Pill, Rounded-Rect, Circle, and Studio Hexagon shapes)
 * - Touch-origin radial glass ripple + luminous leading wave
 * - Crisp contour specular rim highlight + angled glass sheen sweep
 * - True physical spring press & overshoot release on standalone Tile actors (zero double-vision)
 */
final class PressEffect extends Actor {
    enum Shape { ROUNDED, PILL, CIRCLE, HEX }

    private static final float PRESS_IN_DUR = 0.075f;
    private static final float RELEASE_DUR = 0.24f;
    private static final float RIPPLE_DUR = 0.36f;
    private static final float ACTION_BEAT = 0.045f;

    private final MainGame app;
    private final ShaderProgram shader;

    private Actor owner;
    private Actor scaledActor;
    private float baseScaleX = 1f, baseScaleY = 1f;
    private float visualX, visualY, visualW, visualH;
    private float touchLocalX, touchLocalY;
    private Shape shape = Shape.ROUNDED;
    private float cornerRadius = 28f;
    private float tintR = 1f, tintG = 0.88f, tintB = 0.48f;

    private boolean held, inside, releasing;
    private float pressT, rippleT, releaseT, sweepT;
    private Runnable pending;
    private float pendingDelay;

    PressEffect(MainGame app) {
        this.app = app;
        setTouchable(Touchable.disabled);
        setVisible(false);
        shader = new ShaderProgram(
            "attribute vec4 a_position,a_color;attribute vec2 a_texCoord0;" +
            "uniform mat4 u_projTrans;varying vec2 v_uv;varying vec4 v_col;" +
            "void main(){v_uv=a_texCoord0;v_col=a_color;gl_Position=u_projTrans*a_position;}",

            "precision mediump float;" +
            "varying vec2 v_uv;varying vec4 v_col;" +
            "uniform sampler2D u_texture;" +
            "uniform vec2 u_size,u_touch;" +
            "uniform float u_radius,u_shape,u_press,u_ripple,u_rippleA,u_sweep;" +
            "float sdRoundBox(vec2 p,vec2 b,float r){" +
            "  vec2 q=abs(p)-b+vec2(r);" +
            "  return length(max(q,0.0))+min(max(q.x,q.y),0.0)-r;" +
            "}" +
            "float sdHex(vec2 p,vec2 b,float d){" +
            "  vec2 a=abs(p);" +
            "  vec2 n=normalize(vec2(b.y,max(1.0,d)));" +
            "  float slope=dot(a-vec2(b.x,0.0),n);" +
            "  return max(max(a.y-b.y,a.x-b.x),slope);" +
            "}" +
            "void main(){" +
            "  vec2 halfS=u_size*0.5;" +
            "  vec2 p=vec2(v_uv.x-0.5,0.5-v_uv.y)*u_size;" +
            "  float dist=(u_shape>0.5)?sdHex(p,halfS,u_radius):sdRoundBox(p,halfS,u_radius);" +
            "  float mask=1.0-smoothstep(-1.5,1.5,dist);" +
            "  if(mask<=0.002)discard;" +
            "  float topDepth=smoothstep(0.38,0.0,v_uv.y)*0.16*u_press;" +
            "  float maxR=length(u_size)*0.88;" +
            "  float curR=maxR*u_ripple;" +
            "  float dTouch=length(p-u_touch);" +
            "  float ripFill=(1.0-smoothstep(curR-36.0,curR+6.0,dTouch))*0.10*u_rippleA;" +
            "  float ripRing=exp(-pow((dTouch-curR)/max(14.0,curR*0.14),2.0))*0.24*u_rippleA*(1.0-u_ripple*0.55);" +
            "  float rimGlow=smoothstep(-9.0,-1.0,dist)*(0.44*u_press+0.22*u_rippleA);" +
            "  float crispRim=smoothstep(-2.8,-0.3,dist)*(0.66*u_press+0.28*u_rippleA);" +
            "  float diag=v_uv.x*0.86+v_uv.y*0.24;" +
            "  float sheen=exp(-pow((diag-u_sweep)/0.10,2.0))*0.22*max(u_press,u_rippleA);" +
            "  float bright=clamp(0.035*u_press+ripFill+ripRing+rimGlow+crispRim+sheen,0.0,0.82);" +
            "  vec3 hiCol=mix(v_col.rgb,vec3(1.0,0.98,0.92),0.42+0.46*crispRim);" +
            "  vec3 rgb=mix(hiCol,vec3(0.01,0.03,0.10),clamp(topDepth*(1.0-rimGlow),0.0,0.40));" +
            "  float a=max(bright,topDepth)*mask*v_col.a;" +
            "  gl_FragColor=texture2D(u_texture,v_uv)*vec4(rgb,a);" +
            "}"
        );
        if (!shader.isCompiled()) throw new IllegalStateException("PressEffect shader: " + shader.getLog());
    }

    // Legacy-compatible overload (defaults to sleek rounded shape)
    void bind(Actor target, int x, int y, int w, int h, Supplier<Texture> texture,
              int srcX, int srcY, BooleanSupplier enabled, boolean immediate, Runnable action) {
        boolean fullActor = (target instanceof Tile) && x == 0 && y == 0 && w == ((Tile) target).w && h == ((Tile) target).h;
        Shape autoShape = (w > h * 2.2f) ? Shape.PILL : (Math.abs(w - h) < 12 && w < 100 ? Shape.CIRCLE : Shape.ROUNDED);
        bindStyled(target, x, y, w, h, 4, 4, autoShape, fullActor, 1f, 0.88f, 0.48f, enabled, immediate, action);
    }

    void bindStyled(Actor target, int x, int y, int w, int h, int padX, int padY,
                    Shape buttonShape, boolean scaleTarget,
                    float r, float g, float b,
                    BooleanSupplier enabled, boolean immediate, Runnable action) {
        bindVisual(target, x, y, w, h, x + padX, y + padY, w - 2 * padX, h - 2 * padY,
            buttonShape, scaleTarget, r, g, b, enabled, immediate, action);
    }

    /**
     * Decouples the forgiving touch hit-rect from the exact visual contour rect
     * (e.g. tapping a nav label illuminates only its circular gold medallion above it).
     */
    void bindVisual(Actor target, int hitX, int hitY, int hitW, int hitH,
                    int visX, int visY, int visW, int visH,
                    Shape buttonShape, boolean scaleTarget,
                    float r, float g, float b,
                    BooleanSupplier enabled, boolean immediate, Runnable action) {
        target.addListener(new InputListener() {
            boolean captured;
            boolean contains(float a, float bPos) {
                return a >= hitX && a < hitX + hitW && bPos >= hitY && bPos < hitY + hitH;
            }
            public boolean touchDown(InputEvent event, float a, float bPos, int pointer, int button) {
                if (pointer != 0 || held || pending != null || !contains(a, bPos) || !enabled.getAsBoolean())
                    return false;
                restoreScaledActor();
                Vector2 pos = target.localToStageCoordinates(new Vector2(visX, visY));
                Vector2 end = target.localToStageCoordinates(new Vector2(visX + visW, visY + visH));
                Vector2 touchStage = target.localToStageCoordinates(new Vector2(a, bPos));

                visualX = pos.x;
                visualY = pos.y;
                visualW = Math.max(8f, end.x - pos.x);
                visualH = Math.max(8f, end.y - pos.y);
                setBounds(visualX, visualY, visualW, visualH);

                // Clamp ripple origin neatly inside visual contour
                float relX = touchStage.x - (visualX + visualW * 0.5f);
                float relY = touchStage.y - (visualY + visualH * 0.5f);
                touchLocalX = Math.max(-visualW * 0.45f, Math.min(visualW * 0.45f, relX));
                touchLocalY = Math.max(-visualH * 0.45f, Math.min(visualH * 0.45f, relY));

                shape = buttonShape;
                if (buttonShape == Shape.PILL || buttonShape == Shape.CIRCLE) {
                    cornerRadius = Math.min(visualW, visualH) * 0.49f;
                } else if (buttonShape == Shape.HEX) {
                    cornerRadius = Math.min(68f * (visualH / Math.max(1f, (float) visH)), visualH * 0.41f);
                } else {
                    cornerRadius = Math.min(28f, Math.min(visualW, visualH) * 0.24f);
                }

                tintR = r; tintG = g; tintB = b;
                owner = target;
                if (scaleTarget) {
                    scaledActor = target;
                    baseScaleX = target.getScaleX();
                    baseScaleY = target.getScaleY();
                } else {
                    scaledActor = null;
                }

                pressT = 0f;
                rippleT = 0f;
                releaseT = 0f;
                sweepT = -0.25f;
                captured = held = inside = true;
                releasing = false;
                pending = null;
                pendingDelay = 0f;
                setVisible(true);
                toFront();
                app.play("click");
                app.haptic();
                return true;
            }
            public void touchDragged(InputEvent event, float a, float bPos, int pointer) {
                if (captured) inside = contains(a, bPos);
            }
            public void touchUp(InputEvent event, float a, float bPos, int pointer, int button) {
                if (!captured) return;
                captured = held = false;
                if (event.isTouchFocusCancel() || !contains(a, bPos) || !enabled.getAsBoolean()) {
                    inside = false;
                    releasing = true;
                    releaseT = 0f;
                    return;
                }
                inside = true;
                releasing = true;
                releaseT = 0f;
                if (immediate) {
                    action.run();
                } else {
                    pendingDelay = ACTION_BEAT;
                    pending = () -> { if (enabled.getAsBoolean()) action.run(); };
                }
            }
        });
    }

    private void restoreScaledActor() {
        if (scaledActor != null) {
            scaledActor.setScale(baseScaleX, baseScaleY);
            scaledActor = null;
        }
    }

    void reset() {
        restoreScaledActor();
        held = false;
        inside = false;
        releasing = false;
        pending = null;
        owner = null;
        setVisible(false);
    }

    public void act(float delta) {
        if (owner == null) return;
        for (Actor a = owner; a != null; a = a.getParent()) {
            if (!a.isVisible()) {
                reset();
                return;
            }
        }
        float dt = Math.min(delta, 0.04f);

        // Smooth press depression while held inside; smoothly eases off if dragged outside
        float targetPress = (held && inside) ? 1f : 0f;
        float pressSpeed = (targetPress > pressT) ? (1f / PRESS_IN_DUR) : (1f / 0.12f);
        if (pressT < targetPress) pressT = Math.min(targetPress, pressT + dt * pressSpeed);
        else pressT = Math.max(targetPress, pressT - dt * pressSpeed);

        // Touch ripple & sheen progression
        rippleT = Math.min(1f, rippleT + dt / RIPPLE_DUR);
        sweepT += dt * 3.1f;

        // Physical spring scale on standalone Tile actors
        if (scaledActor != null) {
            float s;
            if (!releasing) {
                float p = Interpolation.pow3Out.apply(pressT);
                s = 1f - 0.042f * p;
            } else {
                float rt = Math.min(1f, releaseT / RELEASE_DUR);
                // Elastic overshoot spring back: 0.958 -> 1.012 -> 1.0
                float damped = (float) (Math.exp(-8.5 * rt) * Math.cos(rt * Math.PI * 2.1));
                s = 1f - 0.042f * damped;
            }
            scaledActor.setScale(baseScaleX * s, baseScaleY * s);
        }

        if (releasing) {
            releaseT += dt;
            if (pending != null) {
                pendingDelay -= dt;
                if (pendingDelay <= 0f) {
                    Runnable fire = pending;
                    pending = null;
                    fire.run();
                }
            }
            if (releaseT >= RELEASE_DUR) {
                reset();
            }
        }
    }

    public void draw(Batch b, float alpha) {
        if (owner == null || !isVisible()) return;
        float pSmooth = Interpolation.pow2Out.apply(pressT);
        float ripProgress = Interpolation.pow3Out.apply(rippleT);
        float ripAlpha = releasing
            ? Math.max(0f, 1f - releaseT / RELEASE_DUR) * (inside ? 1f : 0.45f)
            : (inside ? (1f - 0.35f * rippleT) : pSmooth * 0.5f);

        if (pSmooth <= 0.005f && ripAlpha <= 0.005f) return;

        // Keep overlay locked to scaled actor bounds if scaling
        float drawX = visualX, drawY = visualY, drawW = visualW, drawH = visualH;
        if (scaledActor != null) {
            float sx = scaledActor.getScaleX() / Math.max(0.001f, baseScaleX);
            float sy = scaledActor.getScaleY() / Math.max(0.001f, baseScaleY);
            drawW = visualW * sx;
            drawH = visualH * sy;
            drawX = visualX + (visualW - drawW) * 0.5f;
            drawY = visualY + (visualH - drawH) * 0.5f;
        }

        b.flush();
        b.setShader(shader);
        shader.setUniformf("u_size", drawW, drawH);
        shader.setUniformf("u_touch", touchLocalX, touchLocalY);
        shader.setUniformf("u_radius", cornerRadius);
        shader.setUniformf("u_shape", shape == Shape.HEX ? 1f : 0f);
        shader.setUniformf("u_press", pSmooth);
        shader.setUniformf("u_ripple", ripProgress);
        shader.setUniformf("u_rippleA", ripAlpha);
        shader.setUniformf("u_sweep", sweepT);

        b.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        b.setColor(tintR, tintG, tintB, alpha);
        b.draw(app.lights.pixel, drawX, drawY, drawW, drawH);
        b.flush();
        b.setShader(null);
        b.setColor(Color.WHITE);
    }

    void dispose() {
        shader.dispose();
    }
}
