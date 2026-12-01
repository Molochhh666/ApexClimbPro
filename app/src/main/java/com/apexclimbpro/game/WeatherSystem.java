package com.apexclimbpro.game;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.List;

public final class WeatherSystem {
    private static final class Particle { float x,y,vx,vy,life,size; }
    private final List<Particle> particles=new ArrayList<>();
    private final Texture spark,smoke;
    private String weather="clear";
    private float timer=0f,flash=0f;

    public WeatherSystem(Texture spark,Texture smoke){
        this.spark=spark;this.smoke=smoke;
        for(int i=0;i<150;i++)spawn(MathUtils.random(-18f,18f),MathUtils.random(-3f,10f));
    }

    public void setWeather(String value){
        String next=value==null?"clear":value.toLowerCase();
        if(next.equals(weather))return;
        weather=next;
        for(Particle particle:particles)configureVelocity(particle);
        flash=0f;
    }

    private void configureVelocity(Particle p){
        if(weather.contains("blizzard")||weather.contains("snow")){
            p.vx=-0.9f+MathUtils.random(-0.6f,0.3f);
            p.vy=-1.1f-MathUtils.random(0.3f,1.1f);
        }else if(weather.contains("rain")||weather.contains("storm")){
            p.vx=-1.2f+MathUtils.random(-0.5f,0.25f);
            p.vy=-7f-MathUtils.random(4f);
        }else if(weather.contains("sand")||weather.contains("dust")||weather.contains("ash")){
            p.vx=-2.5f+MathUtils.random(-1f,1f);
            p.vy=MathUtils.random(-0.7f,0.7f);
        }else if(weather.contains("wind")){
            p.vx=-3.5f-MathUtils.random(2f);
            p.vy=MathUtils.random(-0.65f,0.65f);
        }else if(weather.contains("bubble")||weather.contains("underwater")){
            p.vx=MathUtils.random(-0.25f,0.25f);
            p.vy=1.0f+MathUtils.random(1.2f);
        }else if(weather.contains("fog")||weather.contains("mist")){
            p.vx=-0.18f+MathUtils.random(-0.12f,0.12f);
            p.vy=MathUtils.random(-0.08f,0.08f);
        }else{
            p.vx=MathUtils.random(-0.4f,0.4f);
            p.vy=MathUtils.random(-0.5f,0.4f);
        }
    }

    private void spawn(float x,float y){
        Particle p=new Particle();
        p.x=x;p.y=y;p.life=MathUtils.random(1.2f,4.0f);p.size=MathUtils.random(0.025f,0.11f);
        configureVelocity(p);
        particles.add(p);
    }

    public void update(float dt,Vector2 camera){
        timer+=dt;
        if(weather.contains("storm")&&MathUtils.random()<dt*0.08f)flash=0.18f;
        flash=Math.max(0,flash-dt);
        for(Particle p:particles){
            p.x+=p.vx*dt;p.y+=p.vy*dt;p.life-=dt;
            if(p.x<camera.x-18f||p.x>camera.x+26f||p.y<camera.y-8f||p.y>camera.y+14f||p.life<=0f){
                p.x=camera.x+MathUtils.random(9f,23f);
                p.y=camera.y+MathUtils.random(-1f,11f);
                p.life=MathUtils.random(1f,4f);
                configureVelocity(p);
            }
        }
    }

    public void render(SpriteBatch batch,Vector2 camera){
        if(weather.equals("clear"))return;
        for(Particle p:particles){
            float alpha=Math.min(1f,p.life);
            if(weather.contains("rain")||weather.contains("storm")){
                batch.setColor(0.62f,0.78f,1f,alpha*0.52f);
                batch.draw(spark,p.x,p.y,p.size*0.4f,p.size*3f);
            }else if(weather.contains("blizzard")||weather.contains("snow")){
                batch.setColor(0.9f,0.96f,1f,alpha*0.82f);
                batch.draw(spark,p.x,p.y,p.size,p.size);
            }else if(weather.contains("bubble")||weather.contains("underwater")){
                batch.setColor(0.3f,0.8f,1f,alpha*0.52f);
                batch.draw(smoke,p.x,p.y,p.size*1.6f,p.size*1.6f);
            }else if(weather.contains("mist")||weather.contains("fog")){
                batch.setColor(0.74f,0.82f,0.91f,alpha*0.13f);
                batch.draw(smoke,p.x,p.y,p.size*9f,p.size*5f);
            }else if(weather.contains("wind")){
                batch.setColor(0.58f,0.84f,0.98f,alpha*0.46f);
                batch.draw(spark,p.x,p.y,p.size*4.8f,p.size*0.35f);
            }else{
                batch.setColor(0.83f,0.68f,0.46f,alpha*0.34f);
                batch.draw(smoke,p.x,p.y,p.size*2.5f,p.size*2.5f);
            }
        }
        batch.setColor(1f,1f,1f,1f);
    }

    public float getFlash(){return flash;}
    public void dispose(){}
}
