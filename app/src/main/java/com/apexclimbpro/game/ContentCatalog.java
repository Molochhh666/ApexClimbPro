package com.apexclimbpro.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.List;

public final class ContentCatalog {
    public final List<VehicleSpec> vehicles = new ArrayList<>();
    public final List<TrackSpec> tracks = new ArrayList<>();
    public ContentCatalog() { loadVehicles(); loadTracks(); }
    private void loadVehicles() {
        JsonValue root = new JsonReader().parse(Gdx.files.internal("data/vehicles.json"));
        for (JsonValue v : root.get("vehicles")) {
            vehicles.add(new VehicleSpec(v.getInt("id"), v.getString("name"), v.getString("class"), v.getString("paint"), v.getInt("wheelCount"),
                v.getFloat("bodyWidth"), v.getFloat("bodyHeight"), v.getFloat("wheelRadius"), v.getFloat("engineTorque"), v.getFloat("topSpeed"),
                v.getFloat("suspensionFrequency"), v.getFloat("dampingRatio"), v.getFloat("grip"), v.getFloat("massScale"), v.getFloat("abilityCooldown"), v.getString("ability"),
                v.getBoolean("unlocked", false), v.getInt("unlockPrice", 0)));
        }
    }
    private void loadTracks() {
        JsonValue root = new JsonReader().parse(Gdx.files.internal("data/tracks.json"));
        for (JsonValue t : root.get("tracks")) tracks.add(new TrackSpec(t.getInt("id"), t.getString("name"), t.getString("biome"), t.getInt("seed"),
            t.getFloat("gravity"), t.getFloat("surfaceFriction"), t.getString("lightingPreset"), t.getString("weather"), t.getString("elevationProfile"),
            t.getFloat("destructiblePropDensity"), t.getFloat("coinDensity"), t.getInt("boostPadCount"), t.getInt("bridgeCount"), readHazards(t)));
    }
    private List<String> readHazards(JsonValue track) {
        List<String> hazards = new ArrayList<>();
        JsonValue values = track.get("hazards");
        if (values != null) for (JsonValue value : values) hazards.add(value.asString());
        return hazards;
    }
    public static final class TrackSpec {
        public final int id, seed, boostPadCount, bridgeCount;
        public final String name, biome, lighting, weather, profile;
        public final float gravity, friction, propDensity, coinDensity;
        public final List<String> hazards;
        TrackSpec(int id,String name,String biome,int seed,float gravity,float friction,String lighting,String weather,String profile,
                  float propDensity,float coinDensity,int boostPadCount,int bridgeCount,List<String> hazards) {
            this.id=id;this.name=name;this.biome=biome;this.seed=seed;this.gravity=gravity;this.friction=friction;this.lighting=lighting;
            this.weather=weather;this.profile=profile;this.propDensity=propDensity;this.coinDensity=coinDensity;
            this.boostPadCount=boostPadCount;this.bridgeCount=bridgeCount;this.hazards=hazards;
        }
    }
}
