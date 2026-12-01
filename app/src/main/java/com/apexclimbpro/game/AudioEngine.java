package com.apexclimbpro.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import java.util.HashMap;
import java.util.Map;

public final class AudioEngine {
    private final Map<String,Sound> sounds = new HashMap<>();
    private Music ambient; private Sound engine; private long engineId=-1; private boolean enabled=true;
    public void create(String engineClass, String biome) {
        if(engine!=null){engine.stop();engineId=-1;}
        if(ambient!=null){ambient.stop();ambient.dispose();ambient=null;}
        String engineFile = engineClass.contains("Heavy") ? "engine_heavy.wav" : (engineClass.contains("Street") || engineClass.contains("Sci-Fi") ? "engine_sport.wav" : "engine_offroad.wav");
        engine = loadSound(engineFile);
        engineId=enabled?engine.loop(0.22f,0.90f,0f):-1;
        ambient = Gdx.audio.newMusic(Gdx.files.internal("audio/"+(biome.contains("Cyberpunk") ? "ambient_cyber.wav" : "ambient_alpine.wav")));
        ambient.setLooping(true);ambient.setVolume(0.18f);
        if(enabled)ambient.play();
    }
    private Sound loadSound(String file) {
        Sound s=sounds.get(file); if(s==null){s=Gdx.audio.newSound(Gdx.files.internal("audio/"+file));sounds.put(file,s);} return s;
    }
    public void update(float speed, float maxSpeed) { if(engine!=null && engineId!=-1 && enabled) { float pitch=0.72f+Math.min(0.9f,speed/Math.max(1f,maxSpeed))*0.62f; engine.setPitch(engineId,pitch); engine.setVolume(engineId,0.13f+0.16f*Math.min(1f,speed/Math.max(1f,maxSpeed))); } }
    public void play(String name) { if(!enabled)return; String file=name+".wav"; Sound s=sounds.get(file); if(s==null && Gdx.files.internal("audio/"+file).exists()) s=loadSound(file); if(s!=null)s.play(0.55f); }
    public void setEnabled(boolean v) {
        if(enabled==v)return;
        enabled=v;
        if(!v){
            if(engine!=null)engine.stop();
            engineId=-1;
            if(ambient!=null)ambient.pause();
        }else{
            if(engine!=null)engineId=engine.loop(0.22f,0.90f,0f);
            if(ambient!=null)ambient.play();
        }
    }
    public void dispose() { if(engine!=null)engine.stop(); if(ambient!=null)ambient.dispose(); for(Sound s:sounds.values())s.dispose(); sounds.clear(); }
}
