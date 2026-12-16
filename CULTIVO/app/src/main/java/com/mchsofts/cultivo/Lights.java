package com.mchsofts.cultivo;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.scenes.scene2d.Actor;

final class Lights extends Actor {
    final Texture pixel;
    final ShaderProgram glow;
    float time;

    // Lightweight pooled celebration sparkles for correct answers and milestones
    private static final int MAX_SPARKS = 44;
    private final float[] sx = new float[MAX_SPARKS], sy = new float[MAX_SPARKS];
    private final float[] vx = new float[MAX_SPARKS], vy = new float[MAX_SPARKS];
    private final float[] life = new float[MAX_SPARKS], maxLife = new float[MAX_SPARKS], size = new float[MAX_SPARKS];
    private final float[] cr = new float[MAX_SPARKS], cg = new float[MAX_SPARKS], cb = new float[MAX_SPARKS];
    private int cursor;

    Lights(){
        Pixmap p=new Pixmap(1,1,Pixmap.Format.RGBA8888);
        p.setColor(Color.WHITE);p.fill();pixel=new Texture(p);p.dispose();
        glow=new ShaderProgram(
            "attribute vec4 a_position,a_color;attribute vec2 a_texCoord0;uniform mat4 u_projTrans;varying vec4 col;varying vec2 uv;void main(){uv=a_texCoord0;col=a_color;gl_Position=u_projTrans*a_position;}",
            "precision mediump float;varying vec4 col;varying vec2 uv;uniform sampler2D u_texture;void main(){vec2 v=uv*2.-1.;float r=max(0.,1.-length(v));gl_FragColor=texture2D(u_texture,uv)*vec4(col.rgb,col.a*r*r);}");
        if(!glow.isCompiled())throw new IllegalStateException(glow.getLog());
    }

    void burst(float cx, float cy, int count, boolean golden) {
        for (int i = 0; i < count; i++) {
            int idx = cursor++ % MAX_SPARKS;
            double ang = (Math.PI * 2.0 * i / count) + (Math.random() - 0.5) * 0.45;
            float speed = (float) (140 + Math.random() * (golden ? 360 : 230));
            sx[idx] = cx + (float) ((Math.random() - 0.5) * 40);
            sy[idx] = cy + (float) ((Math.random() - 0.5) * 24);
            vx[idx] = (float) (Math.cos(ang) * speed);
            vy[idx] = (float) (Math.sin(ang) * speed + (golden ? 140 : 80));
            maxLife[idx] = life[idx] = (float) (0.75 + Math.random() * (golden ? 0.85 : 0.45));
            size[idx] = (float) (14 + Math.random() * (golden ? 22 : 14));
            if (golden || i % 2 == 0) {
                cr[idx] = 1f; cg[idx] = 0.84f; cb[idx] = 0.28f;
            } else {
                cr[idx] = 0.25f; cg[idx] = 0.92f; cb[idx] = 0.72f;
            }
        }
    }

    public void act(float dt){
        time+=dt;
        for (int i = 0; i < MAX_SPARKS; i++) {
            if (life[i] <= 0) continue;
            life[i] = Math.max(0, life[i] - dt);
            sx[i] += vx[i] * dt;
            sy[i] += vy[i] * dt;
            vy[i] -= 320f * dt;
            vx[i] *= (1f - 0.8f * dt);
        }
    }
    public void draw(Batch b,float alpha){
        b.setShader(glow);b.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE);
        for(int i=-1;i<=1;i+=2){
            b.setColor(.06f,.49f,1,.46f);
            b.draw(pixel,370+360*i,1040,100,650,200,1250,1,1,i*(25+15*(float)Math.sin(time)),0,0,1,1,false,false);
        }
        b.setColor(1,.57f,.1f,.88f);
        b.draw(pixel,270,1310,400,400);
        for(int i=1;i<=48;i++){
            float x=(i*127)%941,y=(i*317+time*(13+i%20))%1672;
            b.draw(pixel,x,y,10,10);
        }
        for (int i = 0; i < MAX_SPARKS; i++) {
            if (life[i] <= 0) continue;
            float a = Math.min(1f, life[i] / (maxLife[i] * 0.45f));
            float sz = size[i] * (0.55f + 0.45f * a);
            b.setColor(cr[i], cg[i], cb[i], a * 0.95f);
            b.draw(pixel, sx[i] - sz * 0.5f, sy[i] - sz * 0.5f, sz, sz);
        }
        b.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA);
        b.setColor(Color.WHITE);b.setShader(null);
    }
    void dispose(){pixel.dispose();glow.dispose();}
}
