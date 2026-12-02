package com.apexclimbpro.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.physics.box2d.joints.RevoluteJointDef;
import com.badlogic.gdx.physics.box2d.joints.WheelJoint;
import com.badlogic.gdx.physics.box2d.joints.WheelJointDef;
import box2dLight.ConeLight;
import box2dLight.PointLight;
import box2dLight.RayHandler;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.IdentityHashMap;
import java.util.Calendar;

public final class ApexClimbGame extends ApplicationAdapter {
    private static final float PPM=32f, STEP=1f/60f;
    private SpriteBatch batch; private ShapeRenderer shapes; private OrthographicCamera camera; private BitmapFont font;
    private ShaderProgram bloomShader, vignetteShader; private RayHandler rayHandler; private World world; private Body terrainBody;
    private Texture[] backgrounds=new Texture[6]; private int loadedBackgroundBiome=-1; private Texture[] groundTexture, edgeTexture; private Texture tire, spring, helmet, driverSuit, glow, coinGlow, boostGlow, smoke, spark, crateTexture, glassTexture, boulderTexture, coinTexture, exhaustTexture;
    private final List<Texture> vehicleTextures=new ArrayList<>(); private final List<Body> props=new ArrayList<>(); private final List<Body> coinBodies=new ArrayList<>(); private final List<Body> fuelBodies=new ArrayList<>(); private final List<Vector2> terrainPoints=new ArrayList<>();
    private final List<List<Vector2>> terrainSegments=new ArrayList<>(); private final List<Vector2> terrainGaps=new ArrayList<>();
    private final List<Vector3> ghostFrames=new ArrayList<>(); private final List<Vector3> previousGhost=new ArrayList<>(); private final List<Body> pendingDeactivate=new ArrayList<>(); private final Deque<Vector2> replayFrames=new ArrayDeque<>();
    private final Map<Body,Integer> wheelGroundContacts=new IdentityHashMap<>();
    private ContentCatalog catalog; private VehicleSpec selectedSpec, ghostSpec; private ContentCatalog.TrackSpec track; private Vehicle vehicle, rival;
    private AudioEngine audio; private WeatherSystem weather; private Preferences prefs;
    private ConeLight headlight; private PointLight underglow, brakeLight; private Body hazardBody;
    private enum Screen { MENU, PLAYING, GARAGE, PAUSED, CRASHED } private Screen screen=Screen.MENU;
    private enum Mode { ENDLESS, GHOST, RIVAL, HAZARD, STUNT } private Mode mode=Mode.ENDLESS;
    private int vehicleIndex=0,trackIndex=0,coins=1800,upgradeEngine=1,upgradeSuspension=1,upgradeTires=1,upgradeAbility=1,upgradeCage=1;
    private float spawnX=1.8f; private boolean rescueUsed=false; private int lastRunBonus=0; private static final int RESCUE_COST=350;
    private int runCoins=0,trackSegments=0,lastRunCoins=0;
    private int dailyDayKey=0,dailyMissionIndex=0,dailyProgress=0,dailyDistanceCheckpoint=0;
    private boolean dailyRewardClaimed=false;
    private float fuel=100f,bestDistance=0f,lastRunDistance=0f,lastRunStunt=0f,hazardGripMultiplier=1f;
    private float landingTimer=0f,airImpactSpeed=0f;
    private int perfectLandings=0;
    private String landingFeedback="";
    private float gravityFlipTimer=0f,superGripTimer=0f,driftTimer=0f;
    private String crashReason="WIPEOUT";
    private String runtimeFailure="";
    private String runtimeStage="idle";
    private boolean safeRenderMode=false;
    private boolean safePhysicsMode=false;
    private float tuneStiffness=1f,tuneHeight=0f,tuneGrip=1f,abilityCharge=1f,abilityCooldown=0f,runTime=0f,dayCycle=0f,shake=0f,bulletTime=1f,airTime=0f,lastX=0f,stuntScore=0f,comboTimer=0f,combo=1f,boostTimer=0f,crashTimer=0f,elapsed=0f,physicsAccumulator=0f;
    private boolean accelerate=false,brake=false,abilityPressed=false,replayMode=false,shield=true,magnet=false,doubleCoins=false,superGrip=false;
    private int throttlePointer=-1,brakePointer=-1,abilityPointer=-1;
    private int nextVehicleCollisionGroup=-1;
    private int flips=0,lastFlipCount=0; private float previousAngle=0f,angleAccum=0f;
    private String currentBiome="Alpine Highlands"; private float timeSinceGhost=0f;

    private static final String VERT="attribute vec4 a_position; attribute vec4 a_color; attribute vec2 a_texCoord0; uniform mat4 u_projTrans; varying vec4 v_color; varying vec2 v_texCoords; void main(){v_color=a_color;v_texCoords=a_texCoord0;gl_Position=u_projTrans*a_position;}";

    private static final class Vehicle { Body chassis, torso, head; final List<Body>wheels=new ArrayList<>(); final List<Joint> joints=new ArrayList<>(); VehicleSpec spec; Texture skin; Color paintColor=Color.WHITE.cpy(); float angleAtStart; }

    @Override public void create(){
        Box2D.init(); Gdx.graphics.setVSync(true); batch=new SpriteBatch(); shapes=new ShapeRenderer(); camera=new OrthographicCamera(); camera.setToOrtho(false, Gdx.graphics.getWidth()/PPM, Gdx.graphics.getHeight()/PPM);
        font=new BitmapFont(); font.getData().setScale(0.72f); prefs=Gdx.app.getPreferences("apex-climb-pro");
        coins=prefs.getInteger("coins",1800); bestDistance=prefs.getFloat("best_distance",0f);
        loadDailyChallenge();
        vehicleIndex=MathUtils.clamp(prefs.getInteger("vehicle_index",0),0,29);
        trackIndex=MathUtils.clamp(prefs.getInteger("track_index",0),0,69);
        upgradeEngine=prefs.getInteger("upgrade_engine",1);upgradeSuspension=prefs.getInteger("upgrade_suspension",1);
        upgradeTires=prefs.getInteger("upgrade_tires",1);upgradeAbility=prefs.getInteger("upgrade_ability",1);
        upgradeCage=prefs.getInteger("upgrade_cage",1);
        catalog=new ContentCatalog();
        if(!isVehicleUnlocked(catalog.vehicles.get(vehicleIndex))){
            vehicleIndex=0;
            while(vehicleIndex<catalog.vehicles.size()-1&&!isVehicleUnlocked(catalog.vehicles.get(vehicleIndex)))vehicleIndex++;
        }
        selectedSpec=catalog.vehicles.get(vehicleIndex); track=catalog.tracks.get(trackIndex);
        loadVehicleProgress();
        loadTextures(); initShaders(); audio=new AudioEngine();
        weather=new WeatherSystem(spark,smoke); weather.setWeather(track.weather);
        Gdx.input.setInputProcessor(new InputAdapter(){
            @Override public boolean touchDown(int x,int y,int pointer,int button){
                try{
                    if(screen==Screen.PLAYING){
                        float nx=x/(float)Gdx.graphics.getWidth();
                        float ny=1f-y/(float)Gdx.graphics.getHeight();
                        if(ny>0.78f && nx>0.82f){pauseRun();return true;}
                        if(ny>0.78f && nx<0.15f){replayMode=!replayMode;return true;}
                        setTouchControl(pointer,x,y);
                    }else{
                        handleTouch(x,y);
                    }
                }catch(RuntimeException error){recordRuntimeFailure("touchDown",error);}
                return true;
            }
            @Override public boolean touchDragged(int x,int y,int pointer){
                try{setTouchControl(pointer,x,y);}catch(RuntimeException error){recordRuntimeFailure("touchDragged",error);}
                return true;
            }
            @Override public boolean touchUp(int x,int y,int pointer,int button){
                try{releaseTouchControl(pointer);}catch(RuntimeException error){recordRuntimeFailure("touchUp",error);}
                return true;
            }
            @Override public boolean keyDown(int key){
                try{if(key==Input.Keys.RIGHT||key==Input.Keys.D)accelerate=true;if(key==Input.Keys.LEFT||key==Input.Keys.A)brake=true;if(key==Input.Keys.SPACE)abilityPressed=true;if(key==Input.Keys.ESCAPE){if(screen==Screen.PLAYING)pauseRun();else if(screen==Screen.PAUSED)screen=Screen.PLAYING;}if(key==Input.Keys.R)replayMode=!replayMode;}
                catch(RuntimeException error){recordRuntimeFailure("keyDown",error);}return true;
            }
            @Override public boolean keyUp(int key){
                try{if(key==Input.Keys.RIGHT||key==Input.Keys.D)accelerate=false;if(key==Input.Keys.LEFT||key==Input.Keys.A)brake=false;if(key==Input.Keys.SPACE)abilityPressed=false;}
                catch(RuntimeException error){recordRuntimeFailure("keyUp",error);}return true;
            }
        });
        buildWorld();
    }

    private void loadTextures(){
        for(int i=1;i<=6;i++)vehicleTextures.add(new Texture(Gdx.files.internal("images/vehicles/chassis_"+i+".png")));
        tire=new Texture(Gdx.files.internal("images/vehicles/tire_tread.png"));spring=new Texture(Gdx.files.internal("images/vehicles/shock_spring.png"));helmet=new Texture(Gdx.files.internal("images/vehicles/driver_helmet.png"));driverSuit=new Texture(Gdx.files.internal("images/vehicles/driver_suit.png"));
        glow=new Texture(Gdx.files.internal("images/effects/glow.png"));coinGlow=new Texture(Gdx.files.internal("images/effects/coin_glow.png"));boostGlow=new Texture(Gdx.files.internal("images/effects/boost_glow.png"));smoke=new Texture(Gdx.files.internal("images/effects/smoke.png"));spark=new Texture(Gdx.files.internal("images/effects/spark.png"));crateTexture=new Texture(Gdx.files.internal("images/effects/crate_wood.png"));glassTexture=new Texture(Gdx.files.internal("images/effects/glass_barrier.png"));boulderTexture=new Texture(Gdx.files.internal("images/effects/boulder.png"));coinTexture=new Texture(Gdx.files.internal("images/effects/coin.png"));exhaustTexture=new Texture(Gdx.files.internal("images/vehicles/exhaust_flame.png"));
        loadBiomeBackground((track.id-1)/7);
        groundTexture=new Texture[10]; edgeTexture=new Texture[10];for(int i=0;i<10;i++){groundTexture[i]=new Texture(Gdx.files.internal(String.format("images/biomes/ground_%02d.png",i+1)));edgeTexture[i]=new Texture(Gdx.files.internal(String.format("images/biomes/edge_%02d.png",i+1)));}
        tire.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
    }
    private void loadBiomeBackground(int biomeIndex){if(loadedBackgroundBiome==biomeIndex&&backgrounds[0]!=null)return;for(Texture t:backgrounds)if(t!=null)t.dispose();for(int layer=1;layer<=6;layer++){backgrounds[layer-1]=new Texture(Gdx.files.internal("images/backgrounds/biome_"+String.format("%02d",biomeIndex+1)+"_layer_"+layer+".png"));backgrounds[layer-1].setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);}loadedBackgroundBiome=biomeIndex;}
    private void initShaders(){
        ShaderProgram.pedantic=false;
        bloomShader=new ShaderProgram(Gdx.files.internal("shaders/batch.vert"),Gdx.files.internal("shaders/bloom_glow.frag"));
        vignetteShader=new ShaderProgram(Gdx.files.internal("shaders/batch.vert"),Gdx.files.internal("shaders/vignette_speed.frag"));
        if(!bloomShader.isCompiled())Gdx.app.error("Apex","Bloom shader compile: "+bloomShader.getLog());
        if(!vignetteShader.isCompiled())Gdx.app.error("Apex","Vignette shader compile: "+vignetteShader.getLog());
    }

    private boolean isPlayerVehicleBody(Body body){
        if(vehicle==null||body==null)return false;
        return body==vehicle.chassis||body==vehicle.torso||body==vehicle.head||vehicle.wheels.contains(body);
    }

    private void buildWorld(){
        runtimeStage="load background";
        loadBiomeBackground((track.id-1)/7);
        runtimeStage="audio setup";
        try{audio.create(selectedSpec.vehicleClass,track.biome);}
        catch(RuntimeException error){Gdx.app.error("ApexClimbPro","Audio disabled during world setup",error);}
        runtimeStage="dispose previous world";
        if(world!=null){if(rayHandler!=null){try{rayHandler.dispose();}catch(RuntimeException ignored){}rayHandler=null;}world.dispose();}
        props.clear();coinBodies.clear();fuelBodies.clear();pendingDeactivate.clear();wheelGroundContacts.clear();hazardBody=null;
        headlight=null;underglow=null;brakeLight=null;
        gravityFlipTimer=0f;superGripTimer=0f;driftTimer=0f;superGrip=false;
        runtimeStage="create physics world";
        world=new World(new Vector2(0,track.gravity),true);world.setContactListener(new ContactListener(){
            @Override public void beginContact(Contact c){
                Body bodyA=c.getFixtureA().getBody(),bodyB=c.getFixtureB().getBody();
                Object a=bodyA.getUserData(),b=bodyB.getUserData();
                if(!c.getFixtureA().isSensor()&&!c.getFixtureB().isSensor()){
                    if("wheel".equals(a))addWheelGroundContact(bodyA);
                    if("wheel".equals(b))addWheelGroundContact(bodyB);
                }
                if(("coin".equals(a)&&isPlayerVehicleBody(bodyB))||("coin".equals(b)&&isPlayerVehicleBody(bodyA))){
                    Body coin="coin".equals(a)?bodyA:bodyB;
                    if(!"collectedCoin".equals(coin.getUserData())){
                        coin.setUserData("collectedCoin");pendingDeactivate.add(coin);
                        int value=doubleCoins?20:10;coins+=value;runCoins+=value;audio.play("coin_chime");
                        if(dailyMissionIndex==1)addDailyProgress(1);
                    }
                }
                if(("fuel".equals(a)&&isPlayerVehicleBody(bodyB))||("fuel".equals(b)&&isPlayerVehicleBody(bodyA))){
                    Body can="fuel".equals(a)?bodyA:bodyB;
                    if(!"collectedFuel".equals(can.getUserData())){
                        can.setUserData("collectedFuel");pendingDeactivate.add(can);
                        fuel=Math.min(100f,fuel+34f);audio.play("coin_chime");
                    }
                }
                if(("boost".equals(a)&&isPlayerVehicleBody(bodyB))||("boost".equals(b)&&isPlayerVehicleBody(bodyA))){
                    Body pad="boost".equals(a)?bodyA:bodyB;
                    pad.setUserData("collectedBoost");pendingDeactivate.add(pad);
                    boostTimer=1.2f;vehicle.chassis.applyLinearImpulse(new Vector2(7f,4f),vehicle.chassis.getWorldCenter(),true);audio.play("boost_launch");
                }
                boolean playerGetsPower=(a instanceof String&&((String)a).startsWith("power_")&&isPlayerVehicleBody(bodyB))||
                    (b instanceof String&&((String)b).startsWith("power_")&&isPlayerVehicleBody(bodyA));
                if(playerGetsPower){
                    Body power=String.valueOf(a).startsWith("power_")?bodyA:bodyB;
                    String type=String.valueOf(power.getUserData());
                    if(!"collectedPower".equals(type)){
                        if(type.equals("power_magnet"))magnet=true;
                        if(type.equals("power_shield"))shield=true;
                        if(type.equals("power_double"))doubleCoins=true;
                        if(type.equals("power_grip")){superGrip=true;superGripTimer=4.0f;}
                        power.setUserData("collectedPower");pendingDeactivate.add(power);audio.play("coin_chime");
                    }
                }}
            @Override public void endContact(Contact c){
                if(!c.getFixtureA().isSensor()&&!c.getFixtureB().isSensor()){
                    Body bodyA=c.getFixtureA().getBody(),bodyB=c.getFixtureB().getBody();
                    if("wheel".equals(bodyA.getUserData()))removeWheelGroundContact(bodyA);
                    if("wheel".equals(bodyB.getUserData()))removeWheelGroundContact(bodyB);
                }
            }
            @Override public void preSolve(Contact c,Manifold old){}
            @Override public void postSolve(Contact c,ContactImpulse impulse){float total=0;for(float n:impulse.getNormalImpulses())total+=n;Object ua=c.getFixtureA().getBody().getUserData(),ub=c.getFixtureB().getBody().getUserData();if(total>8f){if("crate".equals(ua)||"glass".equals(ua)){c.getFixtureA().getBody().setUserData("broken");pendingDeactivate.add(c.getFixtureA().getBody());audio.play("crate_smash");}if("crate".equals(ub)||"glass".equals(ub)){c.getFixtureB().getBody().setUserData("broken");pendingDeactivate.add(c.getFixtureB().getBody());audio.play("crate_smash");}}if(vehicle!=null && screen==Screen.PLAYING){boolean head=c.getFixtureA().getBody()==vehicle.head||c.getFixtureB().getBody()==vehicle.head;if(head&&total>3.4f*upgradeCage&&!shield){crash("DRIVER DOWN");}else if(head&&total>4.4f*upgradeCage&&shield){shield=false;audio.play("suspension_thud");}}}
        });
        runtimeStage="create terrain";
        createTerrain();
        runtimeStage="create track props";
        try{createProps();}
        catch(RuntimeException error){Gdx.app.error("ApexClimbPro","Some track props were skipped; continuing without the remaining props",error);}
        runtimeStage="create player vehicle";
        vehicle=createVehicle(selectedSpec,spawnX,getTerrainHeight(spawnX)+2.2f);
        if(mode==Mode.HAZARD){runtimeStage="create hazard";createHazard();}
        if(mode==Mode.RIVAL){runtimeStage="create AI rival";rival=createVehicle(catalog.vehicles.get(5),spawnX-3.6f,getTerrainHeight(spawnX-3.6f)+2.6f);}else rival=null;
        runtimeStage="create lighting";
        try{
            rayHandler=new RayHandler(world);rayHandler.setAmbientLight(0.17f,0.19f,0.25f,1f);rayHandler.setBlur(true);rayHandler.setShadows(true);
            headlight=new ConeLight(rayHandler,96,new Color(0.72f,0.88f,1f,0.76f),22f,vehicle.chassis.getPosition().x,vehicle.chassis.getPosition().y,0f,28f);headlight.setSoft(true);headlight.setSoftnessLength(2.2f);
            underglow=new PointLight(rayHandler,48,new Color(0.08f,0.72f,1f,0.72f),4f,vehicle.chassis.getPosition().x,vehicle.chassis.getPosition().y-0.4f);underglow.setSoft(true);
            brakeLight=new PointLight(rayHandler,24,new Color(1f,0.12f,0.08f,0.5f),2.5f,vehicle.chassis.getPosition().x,vehicle.chassis.getPosition().y);brakeLight.setSoft(true);
        }catch(RuntimeException error){
            Gdx.app.error("ApexClimbPro","Lighting disabled; gameplay will continue without dynamic lights",error);
            try{if(rayHandler!=null)rayHandler.dispose();}catch(RuntimeException ignored){}
            rayHandler=null;headlight=null;underglow=null;brakeLight=null;
        }
        runtimeStage="configure weather";
        try{weather.setWeather(track.weather);}catch(RuntimeException error){Gdx.app.error("ApexClimbPro","Weather effects skipped",error);}
        camera.position.set(0,4,0);camera.update();
        runtimeStage="world ready";
    }

    private void createTerrain(){
        terrainPoints.clear();
        java.util.Random random=new java.util.Random(track.seed);
        float x=-24f;
        float difficulty=0.90f+track.id*0.004f;
        // Keep the driving surface beyond the 400 m stage trigger.
        for(int i=0;i<275;i++){
            float phase=i*0.17f+(track.seed%997)*0.013f;
            float broad=(float)Math.sin(phase*0.34f)*1.22f;
            float medium=(float)Math.sin(phase)*0.58f;
            float detail=(float)Math.sin(phase*2.7f)*0.16f;
            float base=1.25f+broad+medium+detail;
            if(i<8)base=1.1f+(float)Math.sin(i*0.16f)*0.12f;
            if(track.profile.equals("climbing"))base+=Math.max(0,i-8)*0.018f+(float)Math.sin(i*0.11f)*0.34f;
            else if(track.profile.equals("downhill"))base-=Math.max(0,i-8)*0.014f+(float)Math.sin(i*0.12f)*0.30f;
            else if(track.profile.equals("big-air")){
                int segment=i%42;
                float ramp=segment<17?segment/17f:(segment<23?1f-(segment-17)/6f:0f);
                base+=ramp*2.7f;
            }else if(track.profile.equals("stepped"))base+=((i/11)%2==0?0f:0.72f)+((i%11)<3?0.18f:0f);
            else if(track.profile.equals("technical")){
                base+=(float)Math.sin(i*0.31f)*0.62f+(float)Math.sin(i*0.075f)*0.78f;
                if(i%38>28&&i%38<34)base-=0.85f;
            }else if(track.profile.equals("mixed")){
                base+=(float)Math.sin(i*0.095f)*0.66f+(float)Math.sin(i*0.42f)*0.24f;
                if(i%57>43&&i%57<49)base+=0.9f;
            }
            float worldX=x+i*1.7f;
            // Shape a short take-off ramp before every physical gap so jumps are skill-based, not random.
            for(int h=0;h<track.hazards.size();h++){
                String hazardName=track.hazards.get(h).toLowerCase();
                if(!(hazardName.contains("gap")||hazardName.contains("crevasse")||hazardName.contains("broken bridge")))continue;
                float distance=(45f+h*108f)-worldX;
                if(distance>=0f&&distance<8f){
                    float t=1f-distance/8f;
                    float ramp=t*t*(3f-2f*t);
                    float rampHeight=hazardName.contains("broken bridge")?1.75f:(hazardName.contains("crevasse")?1.5f:1.25f);
                    base+=rampHeight*ramp;
                }
            }
            base+=(random.nextFloat()-0.5f)*0.05f*difficulty;
            base=MathUtils.clamp(base,-2.8f,8.5f);
            terrainPoints.add(new Vector2(worldX,base));
        }
        BodyDef bd=new BodyDef();bd.type=BodyDef.BodyType.StaticBody;
        terrainBody=world.createBody(bd);
        terrainSegments.clear();terrainGaps.clear();
        List<Vector2> segment=new ArrayList<>();
        for(Vector2 point:terrainPoints){
            if(isTerrainGapVertex(point.x)){
                if(segment.size()>=2){
                    List<Vector2> path=new ArrayList<>(segment);
                    terrainSegments.add(path);addTerrainSegment(path);
                }
                segment.clear();
            }else{
                segment.add(point);
            }
        }
        if(segment.size()>=2){
            List<Vector2> path=new ArrayList<>(segment);
            terrainSegments.add(path);addTerrainSegment(path);
        }
        for(int i=0;i<terrainSegments.size()-1;i++){
            List<Vector2> before=terrainSegments.get(i);
            List<Vector2> after=terrainSegments.get(i+1);
            terrainGaps.add(new Vector2(before.get(before.size()-1).x,after.get(0).x));
        }
        terrainBody.setUserData("terrain");
    }
    private void addTerrainSegment(List<Vector2> points){
        if(points.size()<2)return;
        ChainShape chain=new ChainShape();
        chain.createChain(points.toArray(new Vector2[0]));
        FixtureDef fd=new FixtureDef();fd.shape=chain;fd.friction=track.friction;fd.restitution=0.05f;
        terrainBody.createFixture(fd);
        chain.dispose();
    }
    private float terrainGapHalfWidth(String name){
        if(name.contains("broken bridge"))return 2.6f;
        if(name.contains("crevasse"))return 1.8f;
        return 0.95f;
    }
    private boolean isTerrainGapVertex(float x){
        for(int i=0;i<track.hazards.size();i++){
            String name=track.hazards.get(i).toLowerCase();
            if(!(name.contains("gap")||name.contains("crevasse")||name.contains("broken bridge")))continue;
            float hazardX=45f+i*108f;
            if(Math.abs(x-hazardX)<=terrainGapHalfWidth(name))return true;
        }
        return false;
    }
    private boolean isTerrainGapAt(float x){
        for(Vector2 gap:terrainGaps)if(x>=gap.x-1.7f&&x<=gap.y+1.7f)return true;
        return false;
    }
    private float findSafeRescueX(float crashX){
        float candidate=MathUtils.clamp(crashX+2.5f,1.8f,398.0f);
        for(int attempt=0;attempt<10;attempt++){
            boolean insideGap=false;
            for(Vector2 gap:terrainGaps){
                if(candidate>=gap.x-1.7f&&candidate<=gap.y+1.7f){
                    candidate=MathUtils.clamp(gap.y+2.3f,1.8f,398.0f);
                    insideGap=true;break;
                }
            }
            if(candidate>=398f)return 398f;
            if(insideGap)continue;
            float ground=getTerrainHeight(candidate);
            boolean blocked=false;
            for(Body prop:props){
                if(!prop.isActive())continue;
                boolean solid=false;
                for(Fixture fixture:prop.getFixtureList())if(!fixture.isSensor()){solid=true;break;}
                if(!solid||"broken".equals(prop.getUserData()))continue;
                Vector2 position=prop.getPosition();
                if(Math.abs(position.x-candidate)<1.7f&&position.y>ground-0.7f&&position.y<ground+5.5f){
                    blocked=true;break;
                }
            }
            if(!blocked)return candidate;
            candidate=MathUtils.clamp(candidate+2.0f,1.8f,398.0f);
        }
        return MathUtils.clamp(candidate,1.8f,398.0f);
    }

    private void createHazard(){BodyDef d=new BodyDef();d.type=BodyDef.BodyType.DynamicBody;d.position.set(vehicle.chassis.getPosition().x-15f,vehicle.chassis.getPosition().y+2.5f);d.bullet=true;d.linearDamping=0.08f;hazardBody=world.createBody(d);CircleShape s=new CircleShape();s.setRadius(1.35f);FixtureDef f=new FixtureDef();f.shape=s;f.density=5.0f;f.friction=0.95f;f.restitution=0.15f;hazardBody.createFixture(f);s.dispose();hazardBody.setUserData("chaseHazard");props.add(hazardBody);}
    private void createCoin(float x,float y){
        BodyDef d=new BodyDef();d.type=BodyDef.BodyType.KinematicBody;d.position.set(x,y);
        Body body=world.createBody(d);CircleShape circle=new CircleShape();circle.setRadius(0.12f);
        FixtureDef fixture=new FixtureDef();fixture.shape=circle;fixture.isSensor=true;body.createFixture(fixture);circle.dispose();
        body.setUserData("coin");coinBodies.add(body);
    }
    private void createProps(){
        java.util.Random random=new java.util.Random(track.seed*3L);
        int propCount=MathUtils.clamp(18+Math.round(track.propDensity*110f),20,42);
        for(int i=0;i<propCount;i++){
            float x=12f+i*(350f/Math.max(1,propCount-1))+random.nextFloat()*1.4f;
            float y=getTerrainHeight(x)+0.7f+random.nextFloat()*1.5f;
            BodyDef d=new BodyDef();d.type=BodyDef.BodyType.DynamicBody;d.position.set(x,y);d.angularDamping=0.15f;
            Body body=world.createBody(d);PolygonShape shape=new PolygonShape();
            shape.setAsBox(0.34f+random.nextFloat()*0.32f,0.34f+random.nextFloat()*0.34f);
            FixtureDef fixture=new FixtureDef();fixture.shape=shape;fixture.density=1.2f;fixture.friction=0.7f;fixture.restitution=0.08f;
            body.createFixture(fixture);shape.dispose();body.setUserData(i%5==0?"glass":"crate");props.add(body);
        }
        int rockCount=Math.max(5,Math.round(propCount*0.22f));
        for(int i=0;i<rockCount;i++){
            float x=35f+i*(315f/Math.max(1,rockCount-1));float y=getTerrainHeight(x)+0.8f;
            BodyDef bd=new BodyDef();bd.type=BodyDef.BodyType.DynamicBody;bd.position.set(x,y);
            Body rock=world.createBody(bd);CircleShape circle=new CircleShape();circle.setRadius(0.58f+(i%3)*0.14f);
            FixtureDef rf=new FixtureDef();rf.shape=circle;rf.density=2.7f;rf.friction=0.92f;rf.restitution=0.12f;
            rock.createFixture(rf);circle.dispose();rock.setUserData("boulder");props.add(rock);
        }
        int coinCount=MathUtils.clamp(42+Math.round(track.coinDensity*100f),50,80);
        for(int i=0;i<coinCount;i++){
            float x=10f+i*(370f/(float)coinCount);float y=getTerrainHeight(x)+1.5f+((i%5)==2?0.8f:0f);
            createCoin(x,y);
        }
        // Reward the skill required to clear a gap with an airborne coin arc.
        for(int h=0;h<track.hazards.size();h++){
            String name=track.hazards.get(h).toLowerCase();
            if(!(name.contains("gap")||name.contains("crevasse")||name.contains("broken bridge")))continue;
            float gapX=45f+h*108f;
            for(int step=-1;step<=1;step++){
                float coinX=gapX+step*1.35f;
                createCoin(coinX,getTerrainHeight(coinX)+2.1f+(step==0?0.8f:0f));
            }
        }
        for(int i=0;i<4;i++){
            float x=68f+i*86f,y=getTerrainHeight(x)+1.4f;
            BodyDef fd=new BodyDef();fd.type=BodyDef.BodyType.StaticBody;fd.position.set(x,y);
            Body can=world.createBody(fd);CircleShape cs=new CircleShape();cs.setRadius(0.34f);
            FixtureDef fixture=new FixtureDef();fixture.shape=cs;fixture.isSensor=true;can.createFixture(fixture);cs.dispose();
            can.setUserData("fuel");fuelBodies.add(can);props.add(can);
        }
        String[] powerTypes={"power_magnet","power_shield","power_double","power_grip"};
        for(int i=0;i<powerTypes.length;i++){
            float x=54f+i*47f,y=getTerrainHeight(x)+1.8f;
            BodyDef pd=new BodyDef();pd.type=BodyDef.BodyType.StaticBody;pd.position.set(x,y);
            Body power=world.createBody(pd);CircleShape ps=new CircleShape();ps.setRadius(0.28f);
            FixtureDef pf=new FixtureDef();pf.shape=ps;pf.isSensor=true;power.createFixture(pf);ps.dispose();
            power.setUserData(powerTypes[i]);props.add(power);
        }
        int boostCount=MathUtils.clamp(track.boostPadCount,1,5);
        for(int i=0;i<boostCount;i++){
            float x=30f+(i+1)*(340f/(boostCount+1));float y=getTerrainHeight(x)+0.35f;
            BodyDef d=new BodyDef();d.type=BodyDef.BodyType.StaticBody;d.position.set(x,y);
            Body pad=world.createBody(d);PolygonShape shape=new PolygonShape();shape.setAsBox(0.95f,0.16f);
            FixtureDef fixture=new FixtureDef();fixture.shape=shape;fixture.isSensor=true;pad.createFixture(fixture);shape.dispose();
            pad.setUserData("boost");props.add(pad);
        }
        for(int h=0;h<track.hazards.size();h++){
            String hazardName=track.hazards.get(h).toLowerCase();
            float x=45f+h*108f;
            boolean falling=hazardName.contains("fall")||hazardName.contains("meteor")||hazardName.contains("rolling snow");
            float y=getTerrainHeight(x)+(falling?5.2f:0.5f);
            boolean solid=falling||hazardName.contains("spike")||hazardName.contains("rock")||
                hazardName.contains("boulder")||hazardName.contains("drone")||
                hazardName.contains("gate")||hazardName.contains("laser")||
                hazardName.contains("cactus")||hazardName.contains("coral")||
                hazardName.contains("cannon")||hazardName.contains("pine")||
                hazardName.contains("log")||hazardName.contains("root bridge")||
                hazardName.contains("wreck")||hazardName.contains("crater");
            BodyDef d=new BodyDef();d.type=BodyDef.BodyType.StaticBody;d.position.set(x,y);
            Body hazard=world.createBody(d);PolygonShape shape=new PolygonShape();
            float halfWidth=hazardName.contains("island")?1.15f:(hazardName.contains("slab")||hazardName.contains("basalt")?0.72f:0.42f);
            float halfHeight=hazardName.contains("island")?0.72f:(hazardName.contains("slab")||hazardName.contains("basalt")?0.48f:0.42f);
            shape.setAsBox(halfWidth,halfHeight);
            FixtureDef fixture=new FixtureDef();fixture.shape=shape;fixture.isSensor=!solid;
            fixture.density=2.2f;fixture.friction=0.85f;fixture.restitution=0.04f;
            hazard.createFixture(fixture);shape.dispose();hazard.setUserData("hazard:"+track.hazards.get(h));props.add(hazard);
        }
        for(int bridge=0;bridge<track.bridgeCount;bridge++){
            float bridgeX=92f+bridge*(260f/Math.max(1,track.bridgeCount));float bridgeY=getTerrainHeight(bridgeX)+2.25f;
            Body previous=null;
            for(int plankIndex=0;plankIndex<5;plankIndex++){
                float x=bridgeX+plankIndex*0.88f;
                BodyDef d=new BodyDef();d.type=BodyDef.BodyType.DynamicBody;d.position.set(x,bridgeY);
                Body plank=world.createBody(d);PolygonShape shape=new PolygonShape();shape.setAsBox(0.46f,0.10f);
                FixtureDef fixture=new FixtureDef();fixture.shape=shape;fixture.density=1.6f;fixture.friction=0.8f;plank.createFixture(fixture);shape.dispose();
                if(previous==null){
                    BodyDef anchorDef=new BodyDef();anchorDef.type=BodyDef.BodyType.StaticBody;anchorDef.position.set(x-0.44f,bridgeY);
                    Body anchor=world.createBody(anchorDef);RevoluteJointDef joint=new RevoluteJointDef();
                    joint.initialize(anchor,plank,new Vector2(x-0.44f,bridgeY));joint.enableLimit=true;joint.lowerAngle=-0.34f;joint.upperAngle=0.34f;world.createJoint(joint);
                }else{
                    RevoluteJointDef joint=new RevoluteJointDef();joint.initialize(previous,plank,new Vector2(x-0.44f,bridgeY));
                    joint.enableLimit=true;joint.lowerAngle=-0.34f;joint.upperAngle=0.34f;world.createJoint(joint);
                }
                previous=plank;props.add(plank);
            }
        }
    }

    private float getTerrainHeight(float x){if(terrainPoints.isEmpty())return 1f;int idx=MathUtils.clamp((int)((x+24f)/1.7f),0,terrainPoints.size()-2);Vector2 a=terrainPoints.get(idx),b=terrainPoints.get(idx+1);return MathUtils.lerp(a.y,b.y,MathUtils.clamp((x-a.x)/(b.x-a.x),0,1));}
    private float getTerrainAngle(float x){
        if(terrainPoints.size()<2)return 0f;
        int idx=MathUtils.clamp((int)((x+24f)/1.7f),0,terrainPoints.size()-2);
        Vector2 a=terrainPoints.get(idx),b=terrainPoints.get(idx+1);
        return MathUtils.atan2(b.y-a.y,b.x-a.x);
    }

    private Vehicle createVehicle(VehicleSpec spec,float x,float y){
        Vehicle v=new Vehicle();v.spec=spec;v.skin=vehicleTextures.get(Math.min(5,Math.max(0,(spec.id-1)/5)));try{v.paintColor=Color.valueOf(spec.paint.replace("#",""));}catch(Exception ignored){v.paintColor.set(Color.WHITE);}
        // Negative Box2D groups suppress self-collision within one vehicle while
        // distinct group IDs keep separate vehicles collidable (for rival races).
        short collisionGroup=(short)nextVehicleCollisionGroup;
        nextVehicleCollisionGroup=nextVehicleCollisionGroup==Short.MIN_VALUE?-1:nextVehicleCollisionGroup-1;
        BodyDef bd=new BodyDef();bd.type=BodyDef.BodyType.DynamicBody;bd.position.set(x,y);bd.allowSleep=false;bd.linearDamping=0.06f;bd.angularDamping=0.42f;bd.bullet=true;v.chassis=world.createBody(bd);
        PolygonShape box=new PolygonShape();box.setAsBox(spec.bodyWidth*0.5f,spec.bodyHeight*0.5f);FixtureDef chassisFd=new FixtureDef();chassisFd.shape=box;chassisFd.density=2.1f*spec.massScale;chassisFd.friction=0.55f;chassisFd.restitution=0.05f;chassisFd.filter.groupIndex=collisionGroup;v.chassis.createFixture(chassisFd);box.dispose();v.chassis.setUserData("chassis");
        int wheelCount=Math.max(2,Math.min(6,spec.wheelCount));
        float wheelSpacing=spec.bodyWidth*(wheelCount>=6?0.28f:(wheelCount>=4?0.36f:0.65f));
        for(int i=0;i<wheelCount;i++){
            float wx=x+(i-(wheelCount-1)*0.5f)*wheelSpacing;
            float wy=y-spec.bodyHeight*0.5f-spec.wheelRadius*0.70f+tuneHeight;
            BodyDef wd=new BodyDef();wd.type=BodyDef.BodyType.DynamicBody;wd.position.set(wx,wy);wd.allowSleep=false;wd.angularDamping=0.25f;
            Body wheel=world.createBody(wd);CircleShape circle=new CircleShape();circle.setRadius(spec.wheelRadius);
            FixtureDef wfd=new FixtureDef();wfd.shape=circle;wfd.density=1.35f;wfd.friction=(track.friction*spec.grip*tuneGrip);wfd.restitution=0.08f;wfd.filter.groupIndex=collisionGroup;
            wheel.createFixture(wfd);circle.dispose();wheel.setUserData("wheel");
            WheelJointDef wjd=new WheelJointDef();wjd.initialize(v.chassis,wheel,new Vector2(wx,wy),new Vector2(0,1));
            wjd.frequencyHz=MathUtils.clamp(spec.suspensionFrequency*suspensionUpgradeMultiplier()*tuneStiffness,1f,12f);wjd.dampingRatio=spec.dampingRatio;
            wjd.enableMotor=true;wjd.motorSpeed=0;wjd.maxMotorTorque=spec.engineTorque*engineUpgradeMultiplier()*3.2f;
            Joint joint=world.createJoint(wjd);v.wheels.add(wheel);v.joints.add(joint);
        }
        // Ragdoll driver: torso and helmet are distinct rigid bodies with spring-return revolute joints.
        BodyDef td=new BodyDef();td.type=BodyDef.BodyType.DynamicBody;td.position.set(x,y+spec.bodyHeight*0.62f);td.linearDamping=0.25f;v.torso=world.createBody(td);PolygonShape torsoShape=new PolygonShape();torsoShape.setAsBox(0.16f,0.29f);FixtureDef tfd=new FixtureDef();tfd.shape=torsoShape;tfd.density=0.28f;tfd.filter.groupIndex=collisionGroup;v.torso.createFixture(tfd);torsoShape.dispose();v.torso.setUserData("driverTorso");
        BodyDef hd=new BodyDef();hd.type=BodyDef.BodyType.DynamicBody;hd.position.set(x,y+spec.bodyHeight*0.62f+0.42f);hd.linearDamping=0.18f;hd.bullet=true;v.head=world.createBody(hd);CircleShape hs=new CircleShape();hs.setRadius(0.20f);FixtureDef hfd=new FixtureDef();hfd.shape=hs;hfd.density=0.12f;hfd.filter.groupIndex=collisionGroup;v.head.createFixture(hfd);hs.dispose();v.head.setUserData("driverHead");
        RevoluteJointDef rj=new RevoluteJointDef();rj.initialize(v.chassis,v.torso,new Vector2(x,y+spec.bodyHeight*0.42f));rj.enableLimit=true;rj.lowerAngle=-0.34f;rj.upperAngle=0.34f;rj.enableMotor=true;rj.motorSpeed=0;rj.maxMotorTorque=1.8f*upgradeCage;world.createJoint(rj);
        RevoluteJointDef hj=new RevoluteJointDef();hj.initialize(v.torso,v.head,new Vector2(x,y+spec.bodyHeight*0.62f+0.18f));hj.enableLimit=true;hj.lowerAngle=-0.30f;hj.upperAngle=0.30f;hj.enableMotor=true;hj.motorSpeed=0;hj.maxMotorTorque=0.8f*upgradeCage;world.createJoint(hj);
        return v;
    }

    private String getModeObjective(){
        switch(mode){
            case GHOST:return "GHOST TRIAL  |  Beat your saved best time on this track";
            case RIVAL:return "RIVAL RACE  |  Reach the 400m finish before the AI driver";
            case HAZARD:return "HAZARD ESCAPE  |  Stay ahead of the pursuing boulder";
            case STUNT:return "STUNT ARENA  |  Reach 1200 stunt points before the finish";
            default:return "ENDLESS  |  Chain stages, collect coins and unlock new rides";
        }
    }
    private String getModeName(){
        switch(mode){
            case GHOST:return "GHOST TRIAL";
            case RIVAL:return "RIVAL RACE";
            case HAZARD:return "HAZARD ESCAPE";
            case STUNT:return "STUNT ARENA";
            default:return "ENDLESS";
        }
    }

    private void selectMode(Mode selected){
        mode=selected;
        if(mode==Mode.STUNT&&!track.profile.equals("big-air")){
            for(int i=0;i<catalog.tracks.size();i++){
                if(catalog.tracks.get(i).profile.equals("big-air")){
                    trackIndex=i;track=catalog.tracks.get(i);
                    loadBiomeBackground((track.id-1)/7);saveProgress();break;
                }
            }
        }
    }
    private String getModeStat(){
        switch(mode){
            case STUNT:return "SCORE "+(int)stuntScore+"/1200  FLIPS "+flips;
            case RIVAL:
                if(rival==null)return "RIVAL RACE";
                float lead=vehicle.chassis.getPosition().x-rival.chassis.getPosition().x;
                return (lead>=0f?"LEAD ":"BEHIND ")+Math.round(Math.abs(lead))+" m";
            case HAZARD:
                return hazardBody==null?"CHASE":("GAP "+Math.round(vehicle.chassis.getPosition().x-hazardBody.getPosition().x)+" m");
            case GHOST:
                float record=prefs.getFloat(ghostTimeKey(),Float.MAX_VALUE);
                return record==Float.MAX_VALUE?"FIRST RECORD":"PB "+String.format("%.1f",record)+" s";
            default:return "BEST "+(int)bestDistance+" m";
        }
    }

    private void recordRuntimeFailure(String stage,RuntimeException error){
        runtimeFailure=stage+" @ "+runtimeStage+": "+error.getClass().getSimpleName();
        if(error.getMessage()!=null&&!error.getMessage().isEmpty())runtimeFailure+=" - "+error.getMessage();
        if(runtimeFailure.length()>220)runtimeFailure=runtimeFailure.substring(0,220);
        Gdx.app.error("ApexClimbPro",runtimeFailure,error);
        releaseTouchControls();
        screen=Screen.MENU;
        runtimeStage="diagnostic";
        // A failed frame may have left a renderer open. Close either renderer defensively
        // so the diagnostic menu can be drawn on the next frame.
        try{if(batch!=null)batch.end();}catch(RuntimeException ignored){}
        try{if(shapes!=null)shapes.end();}catch(RuntimeException ignored){}
        try{Gdx.gl.glDisable(GL20.GL_BLEND);}catch(RuntimeException ignored){}
    }

    private void recordSafeRenderFallback(RuntimeException error){
        runtimeFailure="Compatibility rendering active ("+runtimeStage+"): "+error.getClass().getSimpleName();
        if(error.getMessage()!=null&&!error.getMessage().isEmpty())runtimeFailure+=" - "+error.getMessage();
        if(runtimeFailure.length()>180)runtimeFailure=runtimeFailure.substring(0,180);
        Gdx.app.error("ApexClimbPro",runtimeFailure,error);
        safeRenderMode=true;
        releaseTouchControls();
        runtimeStage="safe renderer";
        try{if(batch!=null)batch.end();}catch(RuntimeException ignored){}
        try{if(shapes!=null)shapes.end();}catch(RuntimeException ignored){}
        try{Gdx.gl.glDisable(GL20.GL_BLEND);}catch(RuntimeException ignored){}
    }

    private void recordSafePhysicsFallback(RuntimeException error){
        runtimeFailure="Compatibility physics active ("+runtimeStage+"): "+error.getClass().getSimpleName();
        if(error.getMessage()!=null&&!error.getMessage().isEmpty())runtimeFailure+=" - "+error.getMessage();
        if(runtimeFailure.length()>180)runtimeFailure=runtimeFailure.substring(0,180);
        Gdx.app.error("ApexClimbPro",runtimeFailure,error);
        safePhysicsMode=true;
        safeRenderMode=true;
        // Drop optional contact effects in fallback mode; Box2D core simulation and controls remain.
        world.setContactListener(new ContactListener(){
            @Override public void beginContact(Contact c){}
            @Override public void endContact(Contact c){}
            @Override public void preSolve(Contact c,Manifold old){}
            @Override public void postSolve(Contact c,ContactImpulse impulse){}
        });
        runtimeStage="safe physics";
    }

    private void updateSafePhysics(float dt){
        if(world==null||vehicle==null||vehicle.chassis==null)throw new IllegalStateException("Vehicle physics is unavailable");
        float direction=accelerate?1f:0f;
        for(Joint joint:vehicle.joints)if(joint instanceof WheelJoint){
            WheelJoint wheel=(WheelJoint)joint;
            wheel.setMotorSpeed(direction>0f?-vehicle.spec.topSpeed/Math.max(0.1f,vehicle.spec.wheelRadius):0f);
            wheel.setMaxMotorTorque(vehicle.spec.engineTorque*2.0f*engineUpgradeMultiplier());
        }
        if(brake){
            Vector2 velocity=vehicle.chassis.getLinearVelocity();
            vehicle.chassis.applyForceToCenter(new Vector2(-velocity.x*vehicle.chassis.getMass()*2.5f,0f),true);
        }
        world.step(dt,8,3);
        Vector2 p=vehicle.chassis.getPosition();
        if(p.y<-7f)crash("VEHICLE LOST");
        else if(p.x>400f)crash("STAGE COMPLETE");
        runTime+=dt;
    }

    private void renderRuntimeFailure(){
        float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight();
        Matrix4 ui=new Matrix4().setToOrtho2D(0,0,w,h);
        shapes.setProjectionMatrix(ui);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.02f,0.025f,0.04f,0.96f);
        shapes.rect(w*0.035f,h*0.035f,w*0.93f,h*0.20f);
        shapes.setColor(0.85f,0.20f,0.12f,1f);
        shapes.rect(w*0.035f,h*0.225f,w*0.93f,Math.max(3f,h*0.005f));
        shapes.end();
        batch.setShader(null);
        batch.setProjectionMatrix(ui);
        batch.begin();
        font.getData().setScale(Math.max(0.9f,h/720f));
        font.setColor(new Color(1f,0.55f,0.42f,1f));
        font.draw(batch,"RUN START ERROR - SEND THIS SCREENSHOT",w*0.06f,h*0.195f);
        font.getData().setScale(Math.max(0.72f,h/900f));
        font.setColor(Color.WHITE);
        String message=runtimeFailure;
        int split=Math.min(100,message.length());
        font.draw(batch,message.substring(0,split),w*0.06f,h*0.145f);
        if(split<message.length())font.draw(batch,message.substring(split),w*0.06f,h*0.105f);
        font.setColor(new Color(0.65f,0.82f,0.94f,1f));
        font.draw(batch,"Tap START RUN again after sharing the error",w*0.06f,h*0.065f);
        batch.end();
    }

    private void handleTouch(int x,int y){float nx=x/(float)Gdx.graphics.getWidth(),ny=(Gdx.graphics.getHeight()-y)/(float)Gdx.graphics.getHeight();
        if(screen==Screen.MENU){if(ny>0.66f){int m=Math.min(4,(int)(nx*5));selectMode(Mode.values()[m]);}else if(ny>0.34f){startRun();}else{if(nx<0.34f){screen=Screen.GARAGE;}else{trackIndex=(trackIndex+1)%catalog.tracks.size();track=catalog.tracks.get(trackIndex);loadBiomeBackground((track.id-1)/7);saveProgress();}}}
        else if(screen==Screen.GARAGE){
            if(nx<0.18f){selectVehicle(vehicleIndex-1);}
            else if(nx>0.82f){selectVehicle(vehicleIndex+1);}
            else if(ny>0.675f&&ny<0.78f&&nx>0.30f&&nx<0.70f&&!isVehicleUnlocked(selectedSpec)){
                if(coins>=selectedSpec.unlockPrice){
                    coins-=selectedSpec.unlockPrice;
                    prefs.putBoolean("vehicle_unlocked_"+selectedSpec.id,true);
                    saveProgress();
                }
            }
            else if(!isVehicleUnlocked(selectedSpec)){ }
            else if(ny>0.50f&&ny<0.67f){
                if(nx<0.34f)tuneStiffness=0.65f+nx*3.2f;
                else if(nx<0.67f)tuneHeight=(nx-0.34f)*1.5f-0.25f;
                else tuneGrip=0.65f+(nx-0.67f)*2.5f;
            }
            else if(ny<0.10f)screen=Screen.MENU;
            else if(ny<0.18f){int price=280*upgradeCage;if(coins>=price&&upgradeCage<20){coins-=price;upgradeCage++;}}
            else if(ny<0.26f){int price=260*upgradeAbility;if(coins>=price&&upgradeAbility<20){coins-=price;upgradeAbility++;}}
            else if(ny<0.34f){int price=200*upgradeTires;if(coins>=price&&upgradeTires<20){coins-=price;upgradeTires++;}}
            else if(ny<0.42f){int price=250*upgradeEngine;if(coins>=price&&upgradeEngine<20){coins-=price;upgradeEngine++;}}
            else if(ny<0.50f){int price=220*upgradeSuspension;if(coins>=price&&upgradeSuspension<20){coins-=price;upgradeSuspension++;}}
            saveProgress();
        }
        else if(screen==Screen.PAUSED){if(ny<0.42f){if(nx<0.5f){screen=Screen.MENU;saveProgress();}else startRun();}else screen=Screen.PLAYING;}
        else if(screen==Screen.CRASHED){if(nx<0.34f){screen=Screen.MENU;saveProgress();}else if(nx<0.67f){rescueRun();}else startRun();}
        else if(screen==Screen.PLAYING){if(ny<0.30f){if(nx<0.32f)brake=true;else if(nx>0.65f)accelerate=true;else abilityPressed=true;}else if(nx>0.84f&&ny>0.78f)screen=Screen.PAUSED;else if(nx<0.15f&&ny>0.78f)replayMode=!replayMode;}
    }

    private void setTouchControl(int pointer,int x,int y){
        if(screen!=Screen.PLAYING){return;}
        float nx=x/(float)Gdx.graphics.getWidth();
        float ny=1f-y/(float)Gdx.graphics.getHeight();
        // Release the pointer's previous control before assigning the newly touched zone.
        releaseTouchControl(pointer);
        // Keep button hit areas slightly larger than the visible buttons for reliable touch input.
        if(ny>0.30f){return;}
        if(nx<0.34f){brakePointer=pointer;brake=true;}
        else if(nx<0.67f){abilityPointer=pointer;abilityPressed=true;}
        else {throttlePointer=pointer;accelerate=true;}
    }
    private void releaseTouchControl(int pointer){
        if(pointer==throttlePointer){throttlePointer=-1;accelerate=false;}
        if(pointer==brakePointer){brakePointer=-1;brake=false;}
        if(pointer==abilityPointer){abilityPointer=-1;abilityPressed=false;}
    }
    private void releaseTouchControls(){
        throttlePointer=-1;brakePointer=-1;abilityPointer=-1;
        accelerate=false;brake=false;abilityPressed=false;
    }
    private void pauseRun(){
        if(screen!=Screen.PLAYING)return;
        screen=Screen.PAUSED;
        releaseTouchControls();
        if(prefs!=null)prefs.flush();
    }

    private boolean isVehicleUnlocked(VehicleSpec spec){
        return spec!=null&&(spec.unlockedByDefault||prefs.getBoolean("vehicle_unlocked_"+spec.id,false));
    }
    private void startRun(){
        runtimeFailure="";safeRenderMode=false;safePhysicsMode=false;runtimeStage="start run";
        ensureDailyChallenge();
        if(!isVehicleUnlocked(selectedSpec)){screen=Screen.GARAGE;return;}
        screen=Screen.PLAYING;runTime=0;stuntScore=0;flips=0;lastFlipCount=0;airTime=0;combo=1;comboTimer=0;spawnX=1.8f;rescueUsed=false;lastRunBonus=0;
        abilityCharge=1;abilityCooldown=0;shield=true;magnet=false;doubleCoins=false;superGrip=false;boostTimer=0;crashTimer=0;
        fuel=100f;runCoins=0;trackSegments=0;lastX=1.8f;dailyDistanceCheckpoint=0;crashReason="WIPEOUT";lastRunDistance=0;lastRunCoins=0;lastRunStunt=0;
        landingTimer=0f;airImpactSpeed=0f;perfectLandings=0;landingFeedback="";
        physicsAccumulator=0f;bulletTime=1f;previousAngle=0f;angleAccum=0f;
        gravityFlipTimer=0f;superGripTimer=0f;driftTimer=0f;
        previousGhost.clear();
        ghostSpec=selectedSpec;
        if(mode==Mode.GHOST){
            String savedGhost=prefs.getString(ghostFramesKey(),"");
            if(!savedGhost.isEmpty())loadGhostFrames(savedGhost);
        }
        ghostFrames.clear();replayFrames.clear();timeSinceGhost=0f;
        releaseTouchControls();buildWorld();
    }
    private int currentDayKey(){
        Calendar calendar=Calendar.getInstance();
        return calendar.get(Calendar.YEAR)*1000+calendar.get(Calendar.DAY_OF_YEAR);
    }
    private int dailyGoal(){return dailyMissionIndex==0?1000:(dailyMissionIndex==1?60:5);}
    private int dailyReward(){return dailyMissionIndex==0?500:(dailyMissionIndex==1?400:750);}
    private String dailyMissionName(){
        switch(dailyMissionIndex){
            case 1:return "COLLECT 60 COINS";
            case 2:return "PERFORM 5 FLIPS";
            default:return "DRIVE 1,000 m";
        }
    }
    private void loadDailyChallenge(){
        int today=currentDayKey();
        dailyDayKey=prefs.getInteger("daily_day",0);
        if(dailyDayKey!=today){
            dailyDayKey=today;dailyMissionIndex=Math.floorMod(today,3);dailyProgress=0;dailyRewardClaimed=false;
            prefs.putInteger("daily_day",dailyDayKey);prefs.putInteger("daily_mission",dailyMissionIndex);
            prefs.putInteger("daily_progress",0);prefs.putBoolean("daily_claimed",false);prefs.flush();
        }else{
            dailyMissionIndex=Math.floorMod(prefs.getInteger("daily_mission",Math.floorMod(today,3)),3);
            dailyProgress=Math.max(0,prefs.getInteger("daily_progress",0));
            dailyRewardClaimed=prefs.getBoolean("daily_claimed",false);
        }
    }
    private void ensureDailyChallenge(){
        if(dailyDayKey!=currentDayKey()){
            loadDailyChallenge();
            dailyDistanceCheckpoint=vehicle==null?0:((int)Math.max(0f,getRunDistance())/10)*10;
        }
    }
    private void addDailyProgress(int amount){
        if(amount<=0)return;
        ensureDailyChallenge();
        if(dailyRewardClaimed)return;
        dailyProgress=Math.min(dailyGoal(),dailyProgress+amount);
        if(dailyProgress>=dailyGoal()){
            dailyRewardClaimed=true;coins+=dailyReward();
            if(audio!=null)audio.play("stunt_fanfare");
        }
        prefs.putInteger("daily_progress",dailyProgress);
        prefs.putBoolean("daily_claimed",dailyRewardClaimed);
        prefs.putInteger("coins",coins);
        if(dailyRewardClaimed)prefs.flush();
    }
    private String dailyChallengeStatus(){
        ensureDailyChallenge();
        return dailyRewardClaimed?"DAILY COMPLETE  |  +"+dailyReward()+" COINS":
            "DAILY: "+dailyMissionName()+"  "+dailyProgress+"/"+dailyGoal()+"  |  REWARD "+dailyReward();
    }
    private void loadGhostFrames(String encoded){
        try{
            String[] poses=encoded.split(";");
            for(String pose:poses){
                if(pose.isEmpty())continue;
                String[] values=pose.split(",");
                if(values.length!=3)continue;
                previousGhost.add(new Vector3(Float.parseFloat(values[0]),Float.parseFloat(values[1]),Float.parseFloat(values[2])));
            }
        }catch(RuntimeException error){
            previousGhost.clear();
            Gdx.app.error("Apex","Saved ghost data was invalid and has been ignored",error);
        }
    }
    private String ghostFramesKey(){return "ghost_frames_"+track.id+"_"+selectedSpec.id;}
    private String ghostTimeKey(){return "ghost_time_"+track.id+"_"+selectedSpec.id;}
    private void saveGhostRecord(){
        if(ghostFrames.isEmpty())return;
        StringBuilder encoded=new StringBuilder(ghostFrames.size()*28);
        for(Vector3 pose:ghostFrames){
            encoded.append(pose.x).append(',').append(pose.y).append(',').append(pose.z).append(';');
        }
        prefs.putString(ghostFramesKey(),encoded.toString());
        prefs.putFloat(ghostTimeKey(),runTime);
        prefs.flush();
    }
    private float getRunDistance(){
        return trackSegments*400f+Math.max(0f,vehicle==null?0f:vehicle.chassis.getPosition().x-1.8f);
    }
    private void loadVehicleProgress(){
        String key="car_"+selectedSpec.id+"_";
        upgradeEngine=prefs.getInteger(key+"engine",prefs.getInteger("upgrade_engine",1));
        upgradeSuspension=prefs.getInteger(key+"suspension",prefs.getInteger("upgrade_suspension",1));
        upgradeTires=prefs.getInteger(key+"tires",prefs.getInteger("upgrade_tires",1));
        upgradeAbility=prefs.getInteger(key+"ability",prefs.getInteger("upgrade_ability",1));
        upgradeCage=prefs.getInteger(key+"cage",prefs.getInteger("upgrade_cage",1));
        tuneStiffness=prefs.getFloat(key+"stiffness",1f);
        tuneHeight=prefs.getFloat(key+"ride_height",0f);
        tuneGrip=prefs.getFloat(key+"grip",1f);
    }
    private void saveVehicleProgress(){
        if(selectedSpec==null)return;
        String key="car_"+selectedSpec.id+"_";
        prefs.putInteger(key+"engine",upgradeEngine);prefs.putInteger(key+"suspension",upgradeSuspension);
        prefs.putInteger(key+"tires",upgradeTires);prefs.putInteger(key+"ability",upgradeAbility);
        prefs.putInteger(key+"cage",upgradeCage);prefs.putFloat(key+"stiffness",tuneStiffness);
        prefs.putFloat(key+"ride_height",tuneHeight);prefs.putFloat(key+"grip",tuneGrip);
    }
    private void saveProgress(){
        prefs.putInteger("coins",coins);prefs.putFloat("best_distance",bestDistance);
        prefs.putInteger("vehicle_index",vehicleIndex);prefs.putInteger("track_index",trackIndex);
        saveVehicleProgress();
        prefs.putInteger("upgrade_engine",upgradeEngine);prefs.putInteger("upgrade_suspension",upgradeSuspension);
        prefs.putInteger("upgrade_tires",upgradeTires);prefs.putInteger("upgrade_ability",upgradeAbility);
        prefs.putInteger("upgrade_cage",upgradeCage);prefs.flush();
    }
    private void selectVehicle(int index){
        saveVehicleProgress();
        vehicleIndex=(index+catalog.vehicles.size())%catalog.vehicles.size();
        selectedSpec=catalog.vehicles.get(vehicleIndex);
        loadVehicleProgress();
    }
    private float engineUpgradeMultiplier(){
        return 1f+0.075f*MathUtils.clamp(upgradeEngine-1,0,19);
    }
    private float suspensionUpgradeMultiplier(){
        return 1f+0.04f*MathUtils.clamp(upgradeSuspension-1,0,19);
    }
    private void crash(){crash("WIPEOUT");}
    private void crash(String reason){
        if(screen!=Screen.PLAYING)return;
        crashReason=reason;screen=Screen.CRASHED;crashTimer=0;releaseTouchControls();
        lastRunDistance=getRunDistance();lastRunStunt=stuntScore;
        int distanceBonus=Math.max(0,(int)(lastRunDistance*0.32f));
        int stuntBonus=Math.max(0,(int)(lastRunStunt/160f));
        boolean completed="STAGE COMPLETE".equals(reason)||"RACE WON".equals(reason)||"GHOST BEATEN".equals(reason)||
            "GHOST RECORD SET".equals(reason)||"ESCAPED THE CHASER".equals(reason)||"STUNT MASTER".equals(reason);
        int finishBonus=completed?250:0;
        lastRunCoins=runCoins+distanceBonus+stuntBonus+finishBonus;
        lastRunBonus=distanceBonus+stuntBonus+finishBonus;coins+=lastRunBonus;
        bestDistance=Math.max(bestDistance,lastRunDistance);
        saveProgress();
        if(mode==Mode.GHOST&&("GHOST RECORD SET".equals(reason)||"GHOST BEATEN".equals(reason)))saveGhostRecord();
        audio.play(completed?"stunt_fanfare":"crate_smash");shake=0.65f;
    }

    private boolean canRescue(){
        // Rescue is disabled in record/competitive modes so a rebuilt world cannot reset a rival or ghost run.
        if(rescueUsed||coins-lastRunBonus<RESCUE_COST||vehicle==null||mode==Mode.GHOST||mode==Mode.RIVAL)return false;
        float x=vehicle.chassis.getPosition().x;
        return x<398.2f&&!"STAGE COMPLETE".equals(crashReason)&&!"RACE WON".equals(crashReason)&&
            !"GHOST BEATEN".equals(crashReason)&&!"GHOST RECORD SET".equals(crashReason)&&
            !"ESCAPED THE CHASER".equals(crashReason)&&!"STUNT MASTER".equals(crashReason);
    }

    /** One paid, mid-run recovery. Rebuilds the physics world at the last wreck position. */
    private void rescueRun(){
        if(!canRescue())return;
        spawnX=findSafeRescueX(vehicle.chassis.getPosition().x);
        coins-=lastRunBonus;lastRunBonus=0;coins-=RESCUE_COST;rescueUsed=true;screen=Screen.PLAYING;
        releaseTouchControls();fuel=35f;abilityCharge=0.5f;abilityCooldown=0f;
        shield=true;magnet=false;doubleCoins=false;superGrip=false;superGripTimer=0f;
        airTime=0f;airImpactSpeed=0f;landingTimer=0f;landingFeedback="";combo=1f;comboTimer=0f;
        physicsAccumulator=0f;replayFrames.clear();lastX=spawnX;
        buildWorld();camera.position.set(spawnX,getTerrainHeight(spawnX)+4f,0f);camera.update();
        saveProgress();
    }

    @Override public void render(){
        try{runtimeStage="frame setup";renderFrame();}
        catch(RuntimeException error){
            if(screen==Screen.PLAYING&&!safeRenderMode&&
                (runtimeStage.equals("advanced world renderer")||runtimeStage.equals("dynamic lighting")||runtimeStage.equals("game HUD"))){
                recordSafeRenderFallback(error);
            }else{
                recordRuntimeFailure("render",error);
            }
        }
    }

    /**
     * Low-overhead fallback used when an optional shader, scenery, light or advanced HUD
     * fails on a device. It keeps Box2D simulation and touch controls running.
     */
    private void renderSafeGameplay(){
        final float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight(),s=Math.max(0.85f,h/720f);
        batch.setShader(null);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        drawParallaxBackground(true);
        Texture ground=groundTexture[Math.min(9,Math.max(0,track.id-1)/7)];
        for(List<Vector2> segment:terrainSegments){
            for(int i=0;i<segment.size()-1;i++){
                Vector2 a=segment.get(i),b=segment.get(i+1);
                float dx=b.x-a.x,dy=b.y-a.y;
                float angle=MathUtils.atan2(dy,dx)*MathUtils.radiansToDegrees;
                float len=(float)Math.sqrt(dx*dx+dy*dy);
                batch.draw(ground,a.x,a.y-0.55f,0f,0.55f,len,1.6f,1f,1f,angle,0,0,ground.getWidth(),ground.getHeight(),false,false);
            }
        }
        if(vehicle!=null){
            Texture body=vehicleTextures.get(Math.min(5,Math.max(0,(vehicle.spec.id-1)/5)));
            float bodyWidth=vehicle.spec.bodyWidth,bodyHeight=vehicle.spec.bodyHeight;
            Vector2 p=vehicle.chassis.getPosition();
            batch.draw(body,p.x-bodyWidth*0.5f,p.y-bodyHeight*0.5f,bodyWidth*0.5f,bodyHeight*0.5f,
                bodyWidth,bodyHeight,1f,1f,vehicle.chassis.getAngle()*MathUtils.radiansToDegrees,
                0,0,body.getWidth(),body.getHeight(),false,false);
            for(Body wheel:vehicle.wheels){
                Vector2 wp=wheel.getPosition();float r=vehicle.spec.wheelRadius;
                batch.draw(tire,wp.x-r,wp.y-r,r*2f,r*2f);
            }
        }
        batch.end();
        Matrix4 ui=new Matrix4().setToOrtho2D(0,0,w,h);
        batch.setProjectionMatrix(ui);batch.begin();
        font.getData().setScale(1.0f*s);font.setColor(Color.WHITE);
        font.draw(batch,vehicle.spec.name+"  |  "+Math.round(vehicle.chassis.getLinearVelocity().len()*7.2f)+" KM/H",w*0.04f,h*0.94f);
        font.getData().setScale(0.78f*s);font.setColor(new Color(0.55f,0.82f,0.96f,1f));
        font.draw(batch,"DIST "+(int)getRunDistance()+" m     COINS "+coins+"     FUEL "+(int)fuel+"%",w*0.04f,h*0.89f);
        font.setColor(Color.WHITE);
        font.draw(batch,"BRAKE",w*0.095f,58f*s);
        font.draw(batch,"ABILITY",w*0.455f,58f*s);
        font.draw(batch,"THROTTLE",w*0.82f,58f*s);
        font.draw(batch,"PAUSE",w*0.87f,h*0.94f);
        if(!runtimeFailure.isEmpty()){
            font.setColor(new Color(1f,0.72f,0.36f,1f));
            font.draw(batch,"SAFE GRAPHICS MODE",w*0.04f,h*0.84f);
        }
        batch.end();
    }
    private void renderFrame(){
        float frameDt=MathUtils.clamp(Gdx.graphics.getDeltaTime(),0f,0.10f);
        elapsed+=frameDt;
        runtimeStage="audio state";
        if(audio!=null){try{audio.setEnabled(screen==Screen.PLAYING);}catch(RuntimeException error){Gdx.app.error("ApexClimbPro","Audio state update skipped",error);}}
        if(screen==Screen.PLAYING){
            physicsAccumulator+=frameDt*Math.max(0.05f,bulletTime);
            int steps=0;
            while(physicsAccumulator>=STEP&&steps<5&&screen==Screen.PLAYING){
                float scale=Math.max(0.05f,bulletTime);
                runtimeStage="physics update";
                try{
                    if(safePhysicsMode)updateSafePhysics(STEP);
                    else updateGame(STEP,STEP/scale);
                }catch(RuntimeException error){
                    if(safePhysicsMode)throw error;
                    recordSafePhysicsFallback(error);
                    updateSafePhysics(STEP);
                }
                physicsAccumulator-=STEP;
                steps++;
            }
            if(steps==5)physicsAccumulator=Math.min(physicsAccumulator,STEP);
        }else if(screen==Screen.CRASHED){crashTimer+=frameDt;}
        Gdx.gl.glClearColor(0.025f,0.045f,0.085f,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        if(screen==Screen.MENU||screen==Screen.GARAGE){
            runtimeStage="menu rendering";renderBackdrop();renderMenu();
            if(!runtimeFailure.isEmpty())renderRuntimeFailure();
            runtimeStage="idle";return;
        }
        runtimeStage="camera update";
        updateCamera(frameDt);camera.update();batch.setProjectionMatrix(camera.combined);
        if(safeRenderMode){
            runtimeStage="safe gameplay renderer";renderSafeGameplay();
        }else{
            runtimeStage="advanced world renderer";renderWorld();
            runtimeStage="dynamic lighting";renderLighting(frameDt);
            runtimeStage="game HUD";renderHud();
            if(weather.getFlash()>0){Gdx.gl.glEnable(GL20.GL_BLEND);shapes.setProjectionMatrix(new Matrix4().setToOrtho2D(0,0,Gdx.graphics.getWidth(),Gdx.graphics.getHeight()));shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(1f,1f,1f,weather.getFlash()*2.4f);shapes.rect(0,0,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());shapes.end();Gdx.gl.glDisable(GL20.GL_BLEND);}
        }
        if(screen==Screen.PAUSED)renderOverlay("PAUSED","Tap to resume    |    Left: menu    |    Right: restart");
        if(screen==Screen.CRASHED)renderOverlay(crashReason,"Tap left for menu    |    Right: retry / center: rescue");
        runtimeStage="idle";
    }

    private void updateGame(float dt,float realDt){
        ensureDailyChallenge();
        runTime+=realDt;dayCycle+=realDt*0.025f;
        abilityCooldown=Math.max(0,abilityCooldown-dt);
        if(gravityFlipTimer>0f){gravityFlipTimer=Math.max(0f,gravityFlipTimer-dt);if(gravityFlipTimer==0f)world.setGravity(new Vector2(0f,track.gravity));}
        if(superGripTimer>0f){superGripTimer=Math.max(0f,superGripTimer-dt);if(superGripTimer==0f)superGrip=false;}
        if(driftTimer>0f)driftTimer=Math.max(0f,driftTimer-dt);
        if(abilityPressed&&abilityCharge>=1f&&abilityCooldown<=0){activateAbility();abilityPressed=false;}
        if(abilityCooldown<=0)abilityCharge=Math.min(1f,abilityCharge+dt*0.09f);
        float motor=accelerate?1f:0f;
        Vector2 velocity=vehicle.chassis.getLinearVelocity();
        Vector2 forward=new Vector2(MathUtils.cos(vehicle.chassis.getAngle()),MathUtils.sin(vehicle.chassis.getAngle()));
        float forwardSpeed=velocity.dot(forward);
        int groundedWheels=0;
        float wheelSlip=0f;
        for(Body wheel:vehicle.wheels){
            // Only tyres touching the track can provide useful traction feedback.
            if(wheelGroundContacts.getOrDefault(wheel,0)>0){
                groundedWheels++;
                float wheelSurfaceSpeed=Math.abs(wheel.getAngularVelocity())*vehicle.spec.wheelRadius;
                wheelSlip+=Math.abs(wheelSurfaceSpeed-Math.abs(forwardSpeed));
            }
        }
        float groundedRatio=groundedWheels/(float)Math.max(1,vehicle.wheels.size());
        float averageSlip=wheelSlip/Math.max(1,groundedWheels);
        // Wheel motors lose authority when the tyres spin faster than the chassis can move.
        float tractionControl=MathUtils.clamp(1f-averageSlip/Math.max(3f,vehicle.spec.topSpeed*0.42f),0.28f,1f);
        float enginePower=engineUpgradeMultiplier();
        float torque=vehicle.spec.engineTorque*enginePower*3.0f*(1f+boostTimer*0.8f);
        // Box2D WheelJoint's negative motor speed drives this right-facing vehicle forward.
        for(Joint j:vehicle.joints)if(j instanceof WheelJoint){
            WheelJoint w=(WheelJoint)j;
            w.setMotorSpeed(motor>0?-vehicle.spec.topSpeed/Math.max(0.1f,vehicle.spec.wheelRadius):0f);
            w.setMaxMotorTorque(torque*(0.35f+0.65f*groundedRatio)*tractionControl);
        }
        // Grounded-wheel traction prevents airborne wheelspin from propelling the chassis.
        if(accelerate && forwardSpeed<vehicle.spec.topSpeed*1.30f && groundedWheels>0){
            float speedFactor=MathUtils.clamp(1f-forwardSpeed/(vehicle.spec.topSpeed*1.30f),0.12f,1f);
            float surfaceGrip=MathUtils.clamp(track.friction*vehicle.spec.grip*tuneGrip*hazardGripMultiplier*(superGrip?1.35f:1f),0.20f,1.50f);
            float traction=vehicle.spec.engineTorque*1.55f*enginePower*groundedRatio*tractionControl*speedFactor*surfaceGrip;
            vehicle.chassis.applyForceToCenter(forward.cpy().scl(traction),true);
        }
        // Brake force opposes the actual velocity, including downhill and reverse motion.
        if(brake && airTime<=0.12f && velocity.len2()>0.04f){
            Vector2 brakeForce=velocity.cpy().nor().scl(-Math.min(90f,velocity.len()*18f));
            vehicle.chassis.applyForceToCenter(brakeForce,true);
        }
        // The two pedals also control pitch while the vehicle is airborne, enabling flips and landings.
        if(airTime>0.12f){
            float pitchInput=(accelerate?1f:0f)-(brake?1f:0f);
            if(pitchInput!=0f)vehicle.chassis.applyTorque(pitchInput*vehicle.spec.massScale*8.5f,true);
        }
        if(rival!=null){
            float gap=vehicle.chassis.getPosition().x-rival.chassis.getPosition().x;
            float pace=MathUtils.clamp(0.96f+gap*0.028f,0.76f,1.28f);
            for(Joint j:rival.joints)if(j instanceof WheelJoint){
                WheelJoint w=(WheelJoint)j;
                w.setMotorSpeed(-rival.spec.topSpeed/Math.max(0.1f,rival.spec.wheelRadius)*pace);
                w.setMaxMotorTorque(rival.spec.engineTorque*(gap>8f?3.8f:2.7f));
            }
            if(rival.chassis.getLinearVelocity().x<rival.spec.topSpeed*0.7f){
                rival.chassis.applyForceToCenter(new Vector2(rival.spec.engineTorque*1.1f,0.1f),true);
            }
        }
        fuel=Math.max(0f,fuel-dt*(accelerate?0.62f:0.10f));
        if(fuel<=0f){crash("OUT OF FUEL");return;}
        boostTimer=Math.max(0,boostTimer-dt);weather.update(realDt,new Vector2(camera.position.x,camera.position.y));
        float speed=vehicle.chassis.getLinearVelocity().len();
        if(!isVehicleGrounded()){
            airTime+=dt;
            float downwardSpeed=-vehicle.chassis.getLinearVelocity().y;
            if(downwardSpeed>0f)airImpactSpeed=Math.max(airImpactSpeed,downwardSpeed);
        }else if(airTime>0.8f){
            int gained=(int)(airTime/0.75f);
            stuntScore+=gained*125*combo;
            combo=Math.min(5f,combo+0.5f);
            comboTimer=2.8f;
            float terrainAngle=getTerrainAngle(vehicle.chassis.getPosition().x);
            float angleError=Math.abs(MathUtils.atan2(
                MathUtils.sin(vehicle.chassis.getAngle()-terrainAngle),
                MathUtils.cos(vehicle.chassis.getAngle()-terrainAngle)));
            int contacts=0;
            for(Body wheel:vehicle.wheels)if(wheelGroundContacts.getOrDefault(wheel,0)>0)contacts++;
            int requiredContacts=Math.min(2,vehicle.wheels.size());
            if(contacts>=requiredContacts&&angleError<=0.22f&&airImpactSpeed<=5.5f){
                int bonus=(int)(300f*combo);
                stuntScore+=bonus;perfectLandings++;
                landingFeedback="PERFECT LANDING +"+bonus;
            }else if(contacts>=requiredContacts&&angleError<=0.48f&&airImpactSpeed<=8.5f){
                int bonus=(int)(150f*combo);
                stuntScore+=bonus;
                landingFeedback="CLEAN LANDING +"+bonus;
            }else{
                landingFeedback="HARD LANDING";
            }
            landingTimer=1.55f;airImpactSpeed=0f;
            audio.play("stunt_fanfare");airTime=0f;
        }else{
            airTime=0f;airImpactSpeed=0f;
        }
        landingTimer=Math.max(0f,landingTimer-realDt);
        float angle=vehicle.chassis.getAngle();float delta=MathUtils.atan2(MathUtils.sin(angle-previousAngle),MathUtils.cos(angle-previousAngle));angleAccum+=delta;previousAngle=angle;if(Math.abs(angleAccum)>MathUtils.PI*2f){flips++;angleAccum=0;combo=Math.min(6f,combo+0.8f);stuntScore+=400*combo;audio.play("stunt_fanfare");if(dailyMissionIndex==2)addDailyProgress(1);}
        comboTimer=Math.max(0,comboTimer-realDt);if(comboTimer==0)combo=1;
        if(mode==Mode.HAZARD&&hazardBody!=null){
            float gap=vehicle.chassis.getPosition().x-hazardBody.getPosition().x;
            float desiredSpeed=Math.max(0f,vehicle.chassis.getLinearVelocity().x+1.2f);
            Vector2 chaseForce=new Vector2(MathUtils.clamp((desiredSpeed-hazardBody.getLinearVelocity().x)*6f,0f,42f),0.8f);
            hazardBody.applyForceToCenter(chaseForce,true);
            if(gap<2.45f){crash("CAUGHT BY THE CHASER");return;}
        }
        if(mode==Mode.GHOST){timeSinceGhost+=realDt;if(timeSinceGhost>0.08f){ghostFrames.add(new Vector3(vehicle.chassis.getPosition().x,vehicle.chassis.getPosition().y,vehicle.chassis.getAngle()));timeSinceGhost=0;}}
        replayFrames.addLast(new Vector2(vehicle.chassis.getPosition().x,vehicle.chassis.getPosition().y));while(replayFrames.size()>300)replayFrames.removeFirst();
        applyTrackHazardEffects();
        for(Body wheel:vehicle.wheels)for(Fixture fixture:wheel.getFixtureList())
            fixture.setFriction(track.friction*vehicle.spec.grip*tuneGrip*hazardGripMultiplier*(driftTimer>0f?0.52f:1f)*(1f+0.045f*(upgradeTires-1))*(superGrip?1.35f:1f));if(magnet){for(Body coin:coinBodies)if(coin.isActive()&&coin.getPosition().dst(vehicle.chassis.getPosition())<7f){Vector2 cp=coin.getPosition();Vector2 target=vehicle.chassis.getPosition();coin.setTransform(cp.lerp(target,Math.min(1f,dt*2.8f)),0f);}}world.step(dt,8,3);for(Body b:pendingDeactivate)if(b.isActive())b.setActive(false);pendingDeactivate.clear();
        float x=vehicle.chassis.getPosition().x;
        int distanceCheckpoint=Math.max(0,((int)getRunDistance()/10)*10);
        if(dailyMissionIndex==0&&distanceCheckpoint>dailyDistanceCheckpoint){
            int gained=distanceCheckpoint-dailyDistanceCheckpoint;dailyDistanceCheckpoint=distanceCheckpoint;addDailyProgress(gained);
        }
        if(x-lastX>100f){coins+=10;runCoins+=10;saveProgress();lastX=x;}
        speed=vehicle.chassis.getLinearVelocity().len();bulletTime=(speed>9f&&airTime>1.2f)||flips>lastFlipCount?0.35f:1f;lastFlipCount=flips;
        if(vehicle.chassis.getPosition().y<-7f){crash("VEHICLE LOST");return;}
        if(mode==Mode.RIVAL&&rival!=null&&rival.chassis.getPosition().x>=400f&&vehicle.chassis.getPosition().x<400f){
            crash("RACE LOST");return;
        }
        if(vehicle.chassis.getPosition().x>400f){
            if(mode==Mode.ENDLESS){
                trackSegments++;trackIndex=(trackIndex+1)%catalog.tracks.size();track=catalog.tracks.get(trackIndex);
                saveProgress();lastX=1.8f;spawnX=1.8f;buildWorld();
            }else if(mode==Mode.RIVAL){
                crash(vehicle.chassis.getPosition().x>rival.chassis.getPosition().x+1.5f?"RACE WON":"RACE LOST");
            }else if(mode==Mode.GHOST){
                float ghostTime=prefs.getFloat(ghostTimeKey(),previousGhost.size()/12.5f);
                if(previousGhost.isEmpty())crash("GHOST RECORD SET");
                else crash(runTime<ghostTime?"GHOST BEATEN":"GHOST LOST");
            }else if(mode==Mode.HAZARD){
                crash("ESCAPED THE CHASER");
            }else if(mode==Mode.STUNT){
                crash(stuntScore>=1200f?"STUNT MASTER":"STUNT MISSED");
            }else crash("STAGE COMPLETE");
        }
        audio.update(speed,vehicle.spec.topSpeed);if(shake>0)shake=Math.max(0,shake-realDt);
    }
    private void addWheelGroundContact(Body wheel){
        wheelGroundContacts.put(wheel,wheelGroundContacts.getOrDefault(wheel,0)+1);
    }
    private void removeWheelGroundContact(Body wheel){
        int count=wheelGroundContacts.getOrDefault(wheel,0);
        if(count<=1)wheelGroundContacts.remove(wheel);else wheelGroundContacts.put(wheel,count-1);
    }
    private boolean isVehicleGrounded(){
        if(vehicle==null)return false;
        for(Body wheel:vehicle.wheels)if(wheelGroundContacts.getOrDefault(wheel,0)>0)return true;
        return false;
    }
    private void applyTrackHazardEffects(){
        hazardGripMultiplier=1f;
        if(vehicle==null)return;
        Vector2 car=vehicle.chassis.getPosition();
        float velocityX=vehicle.chassis.getLinearVelocity().x;
        for(Body hazard:props){
            Object data=hazard.getUserData();
            if(!(data instanceof String)||!((String)data).startsWith("hazard:")||!hazard.isActive())continue;
            String name=((String)data).substring(7).toLowerCase();
            float dx=hazard.getPosition().x-car.x;
            boolean falling=name.contains("fall")||name.contains("meteor")||name.contains("rolling snow");
            if(falling&&dx>0.5f&&dx<22f&&hazard.getType()==BodyDef.BodyType.StaticBody){
                // Trigger overhead debris only when the player approaches; it then becomes a real Box2D obstacle.
                hazard.setType(BodyDef.BodyType.DynamicBody);
                hazard.setAwake(true);
                float rollSpeed=name.contains("rolling snow")?1.15f:(name.contains("meteor")?0.45f:0.15f);
                hazard.setLinearVelocity(-rollSpeed,-0.35f);
                hazard.setAngularVelocity(name.contains("rolling snow")?-1.8f:-0.35f);
            }
            if(Math.abs(dx)>6f)continue;
            if(name.contains("ice")||name.contains("snow")){
                if(Math.abs(dx)<4.0f)hazardGripMultiplier=Math.min(hazardGripMultiplier,0.42f);
            }
            // Apply separate surface effects: "ice gaps" must be slippery AND physically open.
            if((name.contains("sand")||name.contains("mud")||name.contains("pit"))&&Math.abs(dx)<2.4f&&velocityX>0.5f){
                hazardGripMultiplier=Math.min(hazardGripMultiplier,0.62f);
                vehicle.chassis.applyForceToCenter(new Vector2(-Math.min(92f,velocityX*17f),0f),true);
            }
            if(name.contains("wind")||name.contains("current")||name.contains("shear")||name.contains("jet")){
                float direction=MathUtils.sin(runTime*1.7f+hazard.getPosition().x*0.11f);
                float strength=name.contains("current")||name.contains("jet")?28f:18f;
                vehicle.chassis.applyForceToCenter(new Vector2(direction*strength,0f),true);
            }else if((name.contains("vent")||name.contains("geyser")||name.contains("spore")||name.contains("steam"))&&
                     Math.abs(dx)<2.0f&&isVehicleGrounded()){
                float pulse=MathUtils.sin(runTime*4.0f+hazard.getPosition().x*0.17f);
                if(pulse>0.72f)vehicle.chassis.applyForceToCenter(new Vector2(0f,88f*pulse),true);
            }else if((name.contains("vine")||name.contains("snare"))&&Math.abs(dx)<1.15f&&velocityX>0.5f){
                vehicle.chassis.applyForceToCenter(new Vector2(-Math.min(155f,velocityX*28f),0f),true);
            }
        }
    }

    private void activateAbility(){
        abilityCooldown=vehicle.spec.abilityCooldown/(1f+0.08f*upgradeAbility);
        abilityCharge=0f;
        String ability=vehicle.spec.ability.toLowerCase();
        Vector2 center=vehicle.chassis.getWorldCenter();

        if(ability.contains("gravity")){
            gravityFlipTimer=1.8f;
            world.setGravity(new Vector2(0f,-track.gravity*0.72f));
            boostTimer=0.7f;
        }else if(ability.contains("shockwave")||ability.contains("horn")){
            for(Body prop:props){
                Object kind=prop.getUserData();
                float distance2=prop.getPosition().dst2(center);
                if(distance2>25f||!prop.isActive())continue;
                if("crate".equals(kind)||"glass".equals(kind)||"boulder".equals(kind)){
                    Vector2 direction=prop.getWorldCenter().cpy().sub(center);
                    if(direction.len2()>0.001f)prop.applyLinearImpulse(direction.nor().scl(3.6f),prop.getWorldCenter(),true);
                    if(distance2<5.0f&&("crate".equals(kind)||"glass".equals(kind))){
                        prop.setUserData("broken");pendingDeactivate.add(prop);
                    }
                }
            }
            vehicle.chassis.applyLinearImpulse(new Vector2(3.0f,0.65f),center,true);
            audio.play("crate_smash");
        }else if(ability.contains("drift")){
            driftTimer=2.25f;boostTimer=0.55f;
            vehicle.chassis.applyTorque(-vehicle.spec.engineTorque*1.15f,true);
        }else if(ability.contains("wheelie")){
            vehicle.chassis.applyTorque(vehicle.spec.engineTorque*1.85f,true);
            boostTimer=1.1f;
        }else if(ability.contains("bed slam")){
            vehicle.chassis.applyLinearImpulse(new Vector2(1.2f,-3.4f),center,true);
            vehicle.chassis.applyTorque(-vehicle.spec.engineTorque*0.65f,true);
        }else if(ability.contains("load shift")){
            vehicle.chassis.applyTorque(vehicle.spec.engineTorque*1.35f,true);
            boostTimer=0.7f;
        }else if(ability.contains("cargo pop")){
            vehicle.chassis.applyLinearImpulse(new Vector2(1.4f,vehicle.spec.engineTorque*0.12f),center,true);
        }else if(ability.contains("grip")||ability.contains("anchor")||ability.contains("claw")||ability.contains("powder")){
            superGrip=true;superGripTimer=2.8f;boostTimer=1.0f;
        }else if(ability.contains("jump")||ability.contains("hop")||ability.contains("leap")||ability.contains("kick")){
            vehicle.chassis.applyLinearImpulse(new Vector2(1.2f,vehicle.spec.engineTorque*0.18f),center,true);
        }else if(ability.contains("cannon")||ability.contains("recoil")){
            vehicle.chassis.applyLinearImpulse(new Vector2(-vehicle.spec.engineTorque*0.08f,2.7f),center,true);
        }else if(ability.contains("blast")){
            vehicle.chassis.applyLinearImpulse(new Vector2(vehicle.spec.engineTorque*0.18f,2.2f),center,true);
        }else{
            boostTimer=2.6f;
            vehicle.chassis.applyLinearImpulse(new Vector2(vehicle.spec.engineTorque*0.10f,0.45f),center,true);
        }
        if(!ability.contains("shockwave")&&!ability.contains("horn"))audio.play("turbo_hiss");
    }

    private void updateCamera(float dt){if(vehicle==null)return;float speed=vehicle.chassis.getLinearVelocity().len();Vector2 p=vehicle.chassis.getPosition();float targetX=p.x+2.8f+vehicle.chassis.getLinearVelocity().x*0.32f;float targetY=p.y+2.6f;camera.position.x=MathUtils.lerp(camera.position.x,targetX,Math.min(1,dt*4.5f));camera.position.y=MathUtils.lerp(camera.position.y,targetY,Math.min(1,dt*3.2f));camera.zoom=MathUtils.lerp(camera.zoom,0.84f+Math.min(0.12f,speed*0.006f),dt*1.8f);float cameraRoll=-vehicle.chassis.getAngle()*0.045f;camera.up.set(-MathUtils.sin(cameraRoll),MathUtils.cos(cameraRoll),0f);if(shake>0){camera.position.x+=MathUtils.random(-shake,shake);camera.position.y+=MathUtils.random(-shake,shake);}}

    private void drawParallaxBackground(boolean followCamera){
        float viewWidth=camera.viewportWidth*camera.zoom;
        float viewHeight=camera.viewportHeight*camera.zoom;
        float bgWidth=Math.max(viewWidth,viewHeight*2f)*1.10f;
        float bgHeight=bgWidth*0.5f;
        for(int i=0;i<6;i++){
            float parallax=followCamera?(0.018f+i*0.026f):0f;
            float x=camera.position.x*parallax-bgWidth*0.5f;
            float y=camera.position.y*(followCamera?(0.025f+i*0.008f):0f)-bgHeight*0.5f+i*0.035f;
            float alpha=i==0?0.88f:0.96f;
            batch.setColor(1f,1f,1f,alpha);
            batch.draw(backgrounds[i],x,y,bgWidth,bgHeight);
        }
        batch.setColor(Color.WHITE);
    }
    private void renderBackdrop(){
        Gdx.gl.glClearColor(0.015f,0.025f,0.045f,1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        batch.setProjectionMatrix(camera.combined);batch.setShader(null);batch.begin();
        drawParallaxBackground(false);
        batch.end();
    }
    private void renderMenu(){
        final float w=Gdx.graphics.getWidth(), h=Gdx.graphics.getHeight();
        final float s=Math.max(0.85f,h/720f);
        Matrix4 ui=new Matrix4().setToOrtho2D(0,0,w,h);
        shapes.setProjectionMatrix(ui); shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.015f,0.035f,0.065f,0.94f); shapes.rect(0,0,w,h);
        shapes.setColor(0.025f,0.075f,0.13f,0.96f); shapes.rect(w*0.045f,h*0.065f,w*0.91f,h*0.87f);
        shapes.setColor(0.08f,0.62f,0.92f,1f); shapes.rect(w*0.045f,h*0.835f,w*0.91f,Math.max(3f,3f*s));
        shapes.setColor(0.07f,0.20f,0.31f,0.95f); shapes.rect(w*0.055f,h*0.635f,w*0.89f,h*0.105f);
        for(int i=0;i<5;i++){float x=w*(0.065f+i*0.177f);if(i==mode.ordinal())shapes.setColor(0.05f,0.30f,0.48f,1f);else shapes.setColor(0.025f,0.11f,0.18f,1f);shapes.rect(x,h*0.655f,w*0.155f,h*0.065f);}
        shapes.setColor(0.05f,0.48f,0.76f,1f); shapes.rect(w*0.065f,h*0.455f,w*0.34f,h*0.105f);
        shapes.setColor(0.025f,0.10f,0.16f,1f); shapes.rect(w*0.065f,h*0.23f,w*0.40f,h*0.15f); shapes.rect(w*0.53f,h*0.23f,w*0.40f,h*0.15f);
        shapes.end();
        batch.setShader(null); batch.setProjectionMatrix(ui); batch.begin();
        font.getData().setScale(2.15f*s); font.setColor(Color.WHITE); font.draw(batch,"APEX CLIMB PRO",w*0.075f,h*0.885f);
        font.getData().setScale(1.0f*s); font.setColor(new Color(0.42f,0.82f,1f,1f)); font.draw(batch,"PHYSICS   |   STUNTS   |   OFF-ROAD",w*0.078f,h*0.815f);
        String[] modes={"ENDLESS","GHOST TRIAL","AI RIVAL","HAZARD","STUNT"}; font.getData().setScale(0.88f*s);
        for(int i=0;i<modes.length;i++){font.setColor(i==mode.ordinal()?Color.WHITE:new Color(0.72f,0.84f,0.94f,1f));font.draw(batch,modes[i],w*(0.078f+i*0.177f),h*0.695f);}
        font.getData().setScale(1.38f*s); font.setColor(Color.WHITE); font.draw(batch,"START RUN",w*0.085f,h*0.505f);
        font.getData().setScale(0.96f*s); font.setColor(new Color(0.77f,0.87f,0.96f,1f)); font.draw(batch,"30 VEHICLES   |   70 TRACKS   |   PHYSICS STUNTS",w*0.075f,h*0.42f);
         font.getData().setScale(0.82f*s);font.setColor(new Color(0.62f,0.84f,0.98f,1f));font.draw(batch,getModeObjective(),w*0.075f,h*0.385f);
        font.getData().setScale(1.12f*s); font.setColor(new Color(0.42f,0.82f,1f,1f)); font.draw(batch,"GARAGE",w*0.085f,h*0.335f); font.draw(batch,"CHANGE TRACK",w*0.55f,h*0.335f);
        font.getData().setScale(0.96f*s); font.setColor(Color.WHITE); font.draw(batch,"Select and tune your ride",w*0.085f,h*0.275f); font.draw(batch,"Current: "+track.name,w*0.55f,h*0.275f);
        font.getData().setScale(0.78f*s);font.setColor(new Color(1f,0.78f,0.38f,1f));font.draw(batch,dailyChallengeStatus(),w*0.075f,h*0.165f);
        font.getData().setScale(0.78f*s); font.setColor(new Color(0.60f,0.72f,0.83f,1f)); font.draw(batch,"Tap a mode above   |   Start in the center   |   Garage / track below",w*0.075f,h*0.115f);
        if(!runtimeFailure.isEmpty()){
            font.getData().setScale(0.60f*s);font.setColor(new Color(1f,0.48f,0.38f,1f));
            font.draw(batch,"DIAGNOSTIC DETAILS SHOWN BELOW",w*0.075f,h*0.075f);
        }
        renderVehiclePreview(batch,w*0.80f,h*0.77f,w*0.27f,h*0.15f);
        batch.end(); if(screen==Screen.GARAGE)renderGarage();
    }

    private void renderGarage(){
        final float w=Gdx.graphics.getWidth(), h=Gdx.graphics.getHeight(); final float s=Math.max(0.85f,h/720f);
        Matrix4 ui=new Matrix4().setToOrtho2D(0,0,w,h);
        shapes.setProjectionMatrix(ui); shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.012f,0.028f,0.052f,0.97f); shapes.rect(0,0,w,h);
        shapes.setColor(0.025f,0.075f,0.13f,1f); shapes.rect(w*0.045f,h*0.055f,w*0.91f,h*0.89f);
        shapes.setColor(0.08f,0.62f,0.92f,1f); shapes.rect(w*0.045f,h*0.88f,w*0.91f,Math.max(3f,3f*s));
        shapes.setColor(0.04f,0.18f,0.28f,1f); shapes.rect(w*0.07f,h*0.52f,w*0.86f,h*0.13f);
        shapes.setColor(isVehicleUnlocked(selectedSpec)?new Color(0.08f,0.30f,0.25f,1f):new Color(0.05f,0.34f,0.52f,1f));
        shapes.rect(w*0.30f,h*0.68f,w*0.40f,h*0.075f);
        for(int i=0;i<5;i++){shapes.setColor(0.025f,0.11f,0.18f,1f);shapes.rect(w*0.07f,h*(0.41f-i*0.073f),w*0.86f,h*0.055f);} shapes.end();
        batch.setShader(null); batch.setProjectionMatrix(ui); batch.begin();
        font.getData().setScale(2.0f*s); font.setColor(Color.WHITE); font.draw(batch,"PRO GARAGE",w*0.075f,h*0.91f);
        font.getData().setScale(1.18f*s); font.setColor(new Color(0.48f,0.85f,1f,1f)); font.draw(batch,selectedSpec.name+"   |   "+selectedSpec.vehicleClass,w*0.08f,h*0.79f);
        font.getData().setScale(0.88f*s);
        font.setColor(isVehicleUnlocked(selectedSpec)?new Color(0.42f,0.95f,0.72f,1f):Color.WHITE);
        font.draw(batch,isVehicleUnlocked(selectedSpec)?"UNLOCKED - READY TO DRIVE":"UNLOCK FOR "+selectedSpec.unlockPrice+" COINS",w*0.33f,h*0.73f);
        font.getData().setScale(0.9f*s); font.setColor(Color.WHITE);
        font.draw(batch,"TUNING",w*0.085f,h*0.60f); font.draw(batch,"SUSPENSION",w*0.085f,h*0.455f); font.draw(batch,"ENGINE",w*0.085f,h*0.382f); font.draw(batch,"TIRES",w*0.085f,h*0.309f); font.draw(batch,"SPECIAL",w*0.085f,h*0.236f); font.draw(batch,"ROLL CAGE",w*0.085f,h*0.163f);
        font.setColor(new Color(0.70f,0.83f,0.94f,1f));
         if(isVehicleUnlocked(selectedSpec)){
             font.draw(batch,"Stiffness "+String.format("%.2f",tuneStiffness)+"   Ride "+String.format("%.2f",tuneHeight)+"   Grip "+String.format("%.2f",tuneGrip),w*0.36f,h*0.60f);
             font.draw(batch,"LV "+upgradeSuspension+"  |  RATE x"+String.format("%.2f",suspensionUpgradeMultiplier())+"  |  UPGRADE "+(220*upgradeSuspension),w*0.36f,h*0.455f);
             font.draw(batch,"LV "+upgradeEngine+"  |  POWER x"+String.format("%.2f",engineUpgradeMultiplier())+"  |  UPGRADE "+(250*upgradeEngine),w*0.36f,h*0.382f);
             font.draw(batch,"LV "+upgradeTires+"  |  UPGRADE "+(200*upgradeTires),w*0.36f,h*0.309f);
             font.draw(batch,"LV "+upgradeAbility+"  |  "+selectedSpec.ability+"  "+(260*upgradeAbility),w*0.36f,h*0.236f);
             font.draw(batch,"LV "+upgradeCage+"  |  UPGRADE "+(280*upgradeCage),w*0.36f,h*0.163f);
         }else{
             font.setColor(new Color(1f,0.76f,0.38f,1f));
             font.draw(batch,"THIS VEHICLE IS LOCKED",w*0.36f,h*0.455f);
             font.draw(batch,"Tap the BUY bar above to unlock it",w*0.36f,h*0.382f);
             font.draw(batch,"Ability: "+selectedSpec.ability,w*0.36f,h*0.309f);
         }
         font.getData().setScale(0.96f*s); font.setColor(new Color(0.45f,0.84f,1f,1f)); font.draw(batch,"COINS  "+coins,w*0.74f,h*0.79f);
        font.getData().setScale(0.8f*s); font.setColor(Color.WHITE); font.draw(batch," PREVIOUS",w*0.075f,h*0.095f); font.draw(batch,"NEXT ",w*0.79f,h*0.095f); font.draw(batch,"TAP BOTTOM-CENTER TO RETURN",w*0.38f,h*0.095f);
        renderVehiclePreview(batch,w*0.76f,h*0.585f,w*0.30f,h*0.12f);
        font.getData().setScale(0.72f*s);font.setColor(new Color(0.68f,0.82f,0.92f,1f));
        font.draw(batch,"POWER "+(int)selectedSpec.engineTorque+"   SPEED "+String.format("%.1f",selectedSpec.topSpeed)+"   GRIP "+String.format("%.2f",selectedSpec.grip),w*0.57f,h*0.535f);
        batch.end();
    }

    private void renderVehiclePreview(SpriteBatch target,float centerX,float centerY,float maxWidth,float maxHeight){
        if(selectedSpec==null||vehicleTextures.isEmpty())return;
        Texture body=vehicleTextures.get(Math.min(5,Math.max(0,(selectedSpec.id-1)/5)));
        float bodyWidth=maxWidth*(0.55f+0.22f*(selectedSpec.bodyWidth/2.1f));
        float bodyHeight=Math.max(8f,maxHeight*0.42f*(selectedSpec.bodyHeight/0.90f));
        float wheelSize=Math.min(maxHeight*0.35f,maxWidth*0.15f);
        float left=centerX-bodyWidth*0.5f;
        float bottom=centerY-bodyHeight*0.35f;
        float wheelY=bottom-wheelSize*0.58f;
        Color paint;
        try{paint=Color.valueOf(selectedSpec.paint.replace("#",""));}
        catch(Exception ignored){paint=Color.WHITE;}
        target.setColor(new Color(0.04f,0.07f,0.11f,0.38f));
        target.draw(glow,left-5f,wheelY-3f,bodyWidth+10f,wheelSize+bodyHeight+9f);
        target.setColor(new Color(0.10f,0.12f,0.16f,1f));
        target.draw(tire,left+bodyWidth*0.12f-wheelSize*0.5f,wheelY,wheelSize,wheelSize);
        target.draw(tire,left+bodyWidth*0.78f-wheelSize*0.5f,wheelY,wheelSize,wheelSize);
        target.setColor(paint);
        target.draw(body,left,bottom,bodyWidth,bodyHeight);
        target.setColor(Color.WHITE);
    }

    private void renderWorld(){
        int biomeIndex=Math.min(9,Math.max(0,track.id-1)/7);
        batch.setProjectionMatrix(camera.combined);if(vignetteShader!=null&&vignetteShader.isCompiled()){batch.setShader(vignetteShader);vignetteShader.bind();vignetteShader.setUniformf("u_resolution",Gdx.graphics.getWidth(),Gdx.graphics.getHeight());vignetteShader.setUniformf("u_speed",vehicle.chassis.getLinearVelocity().len()*PPM);vignetteShader.setUniformf("u_time",elapsed);vignetteShader.setUniformf("u_biomeTint",0.82f+biomeIndex*0.02f,0.92f,1.0f-biomeIndex*0.025f);}
        batch.begin();drawParallaxBackground(true);batch.end();
        renderScenery(biomeIndex);
        batch.begin();
        Texture ground=groundTexture[biomeIndex];Texture edge=edgeTexture[biomeIndex];float halfView=camera.viewportWidth*camera.zoom*0.5f;float viewLeft=camera.position.x-halfView-2.5f;float viewRight=camera.position.x+halfView+3.5f;
        for(List<Vector2> segment:terrainSegments)for(int i=0;i<segment.size()-1;i++){
            Vector2 a=segment.get(i),b=segment.get(i+1);if(b.x<viewLeft||a.x>viewRight)continue;
            float dx=b.x-a.x,dy=b.y-a.y;float angle=MathUtils.atan2(dy,dx)*MathUtils.radiansToDegrees;float len=(float)Math.sqrt(dx*dx+dy*dy);
            batch.draw(ground,a.x,a.y-0.55f,0,0.55f,len,1.6f,1,1,angle,0,0,ground.getWidth(),ground.getHeight(),false,false);
            batch.draw(edge,a.x,a.y-0.02f,0,0.05f,len,0.26f,1,1,angle,0,0,edge.getWidth(),edge.getHeight(),false,false);
        }
        for(Body p:props){if("broken".equals(p.getUserData())||"collectedPower".equals(p.getUserData())||"collectedFuel".equals(p.getUserData())||"collectedBoost".equals(p.getUserData())||!p.isActive())continue;if(p.getPosition().x<viewLeft||p.getPosition().x>viewRight)continue;Object kind=p.getUserData();if("glass".equals(kind)){batch.setColor(0.72f,0.94f,1f,0.82f);batch.draw(glassTexture,p.getPosition().x-0.34f,p.getPosition().y-0.62f,0.68f,1.24f);}else if("boulder".equals(kind)||"chaseHazard".equals(kind)){batch.setColor(Color.WHITE);batch.draw(boulderTexture,p.getPosition().x-0.72f,p.getPosition().y-0.72f,1.44f,1.44f);}else if("boost".equals(kind)){batch.setColor(0.3f,0.8f,1f,0.8f);batch.draw(boostGlow,p.getPosition().x-0.8f,p.getPosition().y-0.24f,1.6f,0.48f);}else if(kind instanceof String&&((String)kind).startsWith("hazard:")){renderTrackHazard(batch,p,((String)kind).substring(7));}else if("fuel".equals(kind)){batch.setColor(0.24f,1f,0.48f,0.92f);batch.draw(boostGlow,p.getPosition().x-0.40f,p.getPosition().y-0.40f,0.80f,0.80f);batch.draw(crateTexture,p.getPosition().x-0.22f,p.getPosition().y-0.30f,0.44f,0.60f);}else if(kind instanceof String && ((String)kind).startsWith("power_")){batch.setColor(Color.WHITE);batch.draw(coinGlow,p.getPosition().x-0.42f,p.getPosition().y-0.42f,0.84f,0.84f);batch.draw(coinTexture,p.getPosition().x-0.20f,p.getPosition().y-0.20f,0.40f,0.40f);}else{batch.setColor(Color.WHITE);batch.draw(crateTexture,p.getPosition().x-0.52f,p.getPosition().y-0.52f,1.04f,1.04f);}}
        for(Body coin:coinBodies)if(coin.isActive()&&coin.getPosition().x>viewLeft&&coin.getPosition().x<viewRight){batch.setColor(Color.WHITE);batch.draw(coinGlow,coin.getPosition().x-0.44f,coin.getPosition().y-0.44f,0.88f,0.88f);batch.draw(coinTexture,coin.getPosition().x-0.18f,coin.getPosition().y-0.18f,0.36f,0.36f);}
        renderVehicle(batch,vehicle);if(rival!=null)renderVehicle(batch,rival);
        if(mode==Mode.GHOST&&!previousGhost.isEmpty()){
            int ghostIndex=Math.min(previousGhost.size()-1,(int)(runTime*12.5f));
            VehicleSpec replaySpec=ghostSpec==null?vehicle.spec:ghostSpec;
            Texture replaySkin=vehicleTextures.get(Math.min(5,Math.max(0,(replaySpec.id-1)/5)));
            renderGhost(batch,previousGhost.get(ghostIndex),replaySpec,replaySkin);
        }
        batch.setColor(Color.WHITE);
        weather.render(batch,new Vector2(camera.position.x,camera.position.y));if(replayMode){batch.setColor(0.2f,0.8f,1f,0.30f);for(Vector2 rp:replayFrames)batch.draw(glow,rp.x-0.12f,rp.y-0.12f,0.24f,0.24f);batch.setColor(Color.WHITE);}
        if(boostTimer>0){batch.setShader(bloomShader);if(bloomShader!=null&&bloomShader.isCompiled()){bloomShader.bind();bloomShader.setUniformf("u_time",elapsed);bloomShader.setUniformf("u_glowStrength",1.5f);}batch.setColor(1,0.65f,0.2f,0.86f);Vector2 p=vehicle.chassis.getPosition();batch.draw(boostGlow,p.x-1.4f,p.y-0.8f,2.8f,1.6f);batch.draw(exhaustTexture,p.x-1.5f,p.y-0.2f,0.9f,0.35f);batch.setColor(Color.WHITE);}
        batch.end();batch.setShader(null);
        shapes.setProjectionMatrix(camera.combined);shapes.begin(ShapeRenderer.ShapeType.Line);
         shapes.setColor(new Color(0.7f,0.82f,0.95f,0.8f));
         for(List<Vector2> segment:terrainSegments)for(int i=0;i<segment.size()-1;i++){
             Vector2 a=segment.get(i),b=segment.get(i+1);if(b.x>=viewLeft&&a.x<=viewRight)shapes.line(a.x,a.y,b.x,b.y);
         }
         if(camera.position.x+camera.viewportWidth*camera.zoom*0.65f>388f){
             float finishY=getTerrainHeight(400f);
             shapes.setColor(new Color(0.10f,0.88f,1f,0.92f));
             shapes.line(400f,finishY,400f,finishY+5.5f);
             shapes.line(397.8f,finishY+5.2f,402.2f,finishY+5.2f);
             shapes.line(397.8f,finishY+4.2f,402.2f,finishY+4.2f);
         }
         shapes.end();
    }
    private void renderScenery(int biomeIndex){
        float viewWidth=camera.viewportWidth*camera.zoom;
        int first=MathUtils.floor((camera.position.x-viewWidth*0.70f)/12f);
        int last=MathUtils.ceil((camera.position.x+viewWidth*0.70f)/12f);
        shapes.setProjectionMatrix(camera.combined);shapes.begin(ShapeRenderer.ShapeType.Filled);
        for(int i=first;i<=last;i++){
            float seed=i*17.31f+track.seed*0.0031f;
            float random=Math.abs(MathUtils.sin(seed)*43758.5453f)%1f;
            float x=i*12f+random*5f;
            float ground=getTerrainHeight(x)+0.85f;
            float height=3.2f+random*2.8f;
            if(biomeIndex==0||biomeIndex==2){
                float trunk=0.22f+random*0.16f;
                shapes.setColor(0.15f,0.10f,0.08f,0.95f);shapes.rect(x-trunk*0.5f,ground,trunk,height*0.48f);
                shapes.setColor(0.055f,0.22f,0.18f,0.98f);
                shapes.triangle(x,ground+height,x-height*0.42f,ground+height*0.30f,x+height*0.42f,ground+height*0.30f);
                shapes.triangle(x,ground+height*0.78f,x-height*0.36f,ground+height*0.12f,x+height*0.36f,ground+height*0.12f);
                shapes.setColor(0.78f,0.88f,0.92f,0.9f);
                shapes.triangle(x,ground+height,x-height*0.13f,ground+height*0.67f,x+height*0.13f,ground+height*0.67f);
            }else if(biomeIndex==1){
                shapes.setColor(0.42f,0.18f,0.12f,0.92f);
                shapes.triangle(x,ground+height*1.2f,x-height*0.48f,ground,x+height*0.55f,ground);
                shapes.setColor(0.72f,0.34f,0.18f,0.82f);
                shapes.rect(x+1.0f,ground,0.20f,height*0.52f);shapes.rect(x+0.55f,ground+height*0.24f,0.65f,0.18f);
            }else if(biomeIndex==3){
                float bw=1.5f+random*1.8f;
                shapes.setColor(0.035f,0.08f,0.16f,0.98f);shapes.rect(x-bw*0.5f,ground,bw,height*1.10f);
                shapes.setColor(0.04f,0.38f,0.58f,0.95f);shapes.rect(x-bw*0.5f,ground+height*0.98f,bw,0.09f);
                shapes.setColor(0.10f,0.78f,0.92f,0.90f);
                for(int row=0;row<4;row++)for(int col=0;col<2;col++)shapes.rect(x-bw*0.30f+col*bw*0.42f,ground+0.45f+row*0.64f,0.16f,0.24f);
                shapes.setColor(0.95f,0.18f,0.58f,0.95f);shapes.rect(x-0.035f,ground+height*1.10f,0.07f,0.75f);
            }else if(biomeIndex==4){
                shapes.setColor(0.09f,0.075f,0.085f,1f);
                shapes.triangle(x,ground+height*1.2f,x-height*0.58f,ground,x+height*0.58f,ground);
                shapes.setColor(1f,0.24f,0.045f,0.95f);shapes.rect(x-0.06f,ground+height*0.40f,0.12f,height*0.36f);
            }else if(biomeIndex==5){
                shapes.setColor(0.075f,0.15f,0.10f,0.98f);shapes.rect(x-0.17f,ground,0.34f,height);
                shapes.setColor(0.08f,0.42f,0.26f,0.94f);
                shapes.circle(x,ground+height*0.82f,height*0.30f,18);
                shapes.circle(x-height*0.18f,ground+height*0.64f,height*0.22f,16);
                shapes.setColor(0.20f,0.90f,0.55f,0.82f);shapes.circle(x+height*0.11f,ground+height*0.90f,0.13f,12);
            }else if(biomeIndex==6){
                shapes.setColor(0.92f,0.30f,0.34f,0.92f);shapes.rect(x-0.11f,ground,0.22f,height*0.62f);
                shapes.rect(x-0.58f,ground+height*0.30f,0.64f,0.16f);shapes.rect(x+0.02f,ground+height*0.46f,0.58f,0.14f);
                shapes.setColor(0.22f,0.88f,0.94f,0.72f);shapes.circle(x+0.8f,ground+height*0.8f,0.14f,12);shapes.circle(x+1.1f,ground+height*0.96f,0.08f,10);
            }else if(biomeIndex==7){
                shapes.setColor(0.40f,0.16f,0.11f,0.98f);
                shapes.triangle(x,ground+height,x-0.85f,ground,x+0.95f,ground);
                shapes.setColor(0.96f,0.40f,0.18f,0.95f);shapes.rect(x+0.95f,ground,0.09f,height*0.75f);shapes.circle(x+1.0f,ground+height*0.76f,0.18f,12);
            }else if(biomeIndex==8){
                shapes.setColor(0.72f,0.84f,0.98f,0.60f);
                shapes.circle(x,ground+height*0.82f,0.82f,16);shapes.circle(x+0.8f,ground+height*0.86f,0.62f,14);
                shapes.setColor(0.25f,0.40f,0.58f,0.72f);
                shapes.triangle(x+0.35f,ground+height*0.55f,x-0.55f,ground+height*0.82f,x+1.2f,ground+height*0.82f);
            }else{
                shapes.setColor(0.12f,0.15f,0.20f,0.98f);shapes.rect(x-0.12f,ground,0.24f,height);
                shapes.rect(x-0.75f,ground+height*0.57f,0.88f,0.13f);shapes.rect(x+0.04f,ground+height*0.76f,0.72f,0.12f);
                shapes.setColor(0.24f,0.32f,0.42f,0.9f);shapes.rect(x+1.2f,ground,0.8f,height*0.62f);
                shapes.circle(x+1.6f,ground+height*0.62f,0.4f,14);
            }
        }
        shapes.end();
    }

    private void renderTrackHazard(SpriteBatch target,Body body,String rawName){
        String name=rawName.toLowerCase();
        float x=body.getPosition().x,y=body.getPosition().y;
        if(name.contains("gate")||name.contains("laser")||name.contains("spectral")||name.contains("pressure")){
            target.setColor(0.36f,0.82f,1f,0.92f);
            target.draw(glassTexture,x-0.43f,y-0.55f,0.86f,1.10f);
            target.setColor(Color.WHITE);target.draw(boostGlow,x-0.62f,y-0.18f,1.24f,0.36f);
        }else if(name.contains("pit")||name.contains("gap")||name.contains("crevasse")||name.contains("broken bridge")){
            float gapWidth=name.contains("broken bridge")?7.2f:(name.contains("crevasse")?5.6f:4.0f);
            target.setColor(0.035f,0.045f,0.085f,0.96f);target.draw(smoke,x-gapWidth*0.5f,y-0.30f,gapWidth,0.62f);
            target.setColor(name.contains("ice")?new Color(0.30f,0.82f,1f,0.9f):new Color(1f,0.45f,0.18f,0.85f));
            target.draw(spark,x-gapWidth*0.36f,y-0.05f,gapWidth*0.72f,0.18f);
        }else if(name.contains("vent")||name.contains("geyser")||name.contains("lava")||name.contains("fire")||name.contains("spore")||name.contains("steam")){
            target.setColor(1f,0.28f,0.06f,0.78f);target.draw(boostGlow,x-0.78f,y-0.38f,1.56f,1.05f);
            target.setColor(0.72f,0.76f,0.82f,0.64f);target.draw(smoke,x-0.50f,y+0.12f,1.00f,1.20f);
        }else if(name.contains("wind")||name.contains("current")||name.contains("jet")||name.contains("shear")){
            target.setColor(0.30f,0.82f,1f,0.58f);target.draw(smoke,x-1.45f,y-0.18f,2.90f,0.90f);
            target.setColor(0.56f,0.94f,1f,0.7f);target.draw(spark,x-0.95f,y+0.30f,1.90f,0.10f);
        }else if(name.contains("spike")||name.contains("cactus")||name.contains("coral")){
            target.setColor(name.contains("coral")?new Color(1f,0.38f,0.52f,1f):new Color(0.92f,0.62f,0.28f,1f));
            target.draw(boulderTexture,x-0.62f,y-0.62f,1.24f,1.24f);
            target.setColor(Color.WHITE);target.draw(glassTexture,x-0.42f,y-0.60f,0.28f,0.84f);
            target.draw(glassTexture,x+0.12f,y-0.54f,0.28f,0.78f);
        }else if(name.contains("rock")||name.contains("fall")||name.contains("meteor")||name.contains("drone")||name.contains("island")||name.contains("boulder")||name.contains("snow")){
            target.setColor(1f,0.78f,0.62f,1f);target.draw(boulderTexture,x-0.68f,y-0.68f,1.36f,1.36f);
        }else if(name.contains("vine")||name.contains("root")||name.contains("log")||name.contains("bridge")){
            target.setColor(0.22f,0.58f,0.28f,1f);target.draw(crateTexture,x-0.70f,y-0.45f,1.40f,0.90f);
            target.setColor(Color.WHITE);target.draw(spring,x-0.16f,y-0.42f,0.32f,0.72f);
        }else{
            target.setColor(0.94f,0.42f,0.24f,1f);target.draw(crateTexture,x-0.52f,y-0.52f,1.04f,1.04f);
        }
        target.setColor(Color.WHITE);
    }

    private void renderVehicle(SpriteBatch b,Vehicle v){
        if(v==null)return;
        Vector2 p=v.chassis.getPosition();
        float angle=v.chassis.getAngle()*MathUtils.radiansToDegrees;
        float w=v.spec.bodyWidth*1.30f,h=v.spec.bodyHeight*1.24f;
        b.setColor(v.paintColor);
        b.draw(v.skin,p.x-w/2,p.y-h/2,w/2,h/2,w,h,1,1,angle,0,0,v.skin.getWidth(),v.skin.getHeight(),false,false);
        for(Body wheel:v.wheels){
            Vector2 wp=wheel.getPosition();float r=v.spec.wheelRadius*1.12f;
            b.draw(tire,wp.x-r,wp.y-r,r,r,r*2f,r*2f,1f,1f,wheel.getAngle()*MathUtils.radiansToDegrees,0,0,tire.getWidth(),tire.getHeight(),false,false);
        }
        b.setColor(Color.WHITE);
        Vector2 torso=v.torso.getPosition();
        b.draw(driverSuit,torso.x-0.20f,torso.y-0.31f,0.20f,0.31f,0.40f,0.62f,1f,1f,v.torso.getAngle()*MathUtils.radiansToDegrees,0,0,driverSuit.getWidth(),driverSuit.getHeight(),false,false);
        Vector2 head=v.head.getPosition();
        b.draw(helmet,head.x-0.25f,head.y-0.19f,0.25f,0.19f,0.50f,0.38f,1f,1f,v.head.getAngle()*MathUtils.radiansToDegrees,0,0,helmet.getWidth(),helmet.getHeight(),false,false);
        b.setColor(0.16f,0.20f,0.28f,0.95f);
        for(Body wheel:v.wheels){Vector2 wp=wheel.getPosition();b.draw(spring,wp.x-0.07f,wp.y+0.25f,0.14f,0.42f);}
        b.setColor(Color.WHITE);
    }
    private void renderGhost(SpriteBatch b,Vector3 pose,VehicleSpec spec,Texture skin){
        float w=spec.bodyWidth*1.18f,h=spec.bodyHeight*1.15f;
        b.setColor(0.18f,0.88f,1f,0.38f);
        b.draw(skin,pose.x-w/2f,pose.y-h/2f,w/2f,h/2f,w,h,1f,1f,pose.z*MathUtils.radiansToDegrees,0,0,skin.getWidth(),skin.getHeight(),false,false);
        float wheelSpacing=spec.bodyWidth*(spec.wheelCount>=6?0.28f:(spec.wheelCount>=4?0.36f:0.65f));
        float wheelY=pose.y-spec.bodyHeight*0.5f-spec.wheelRadius*0.70f;
        b.setColor(0.12f,0.78f,1f,0.44f);
        int count=Math.max(2,Math.min(6,spec.wheelCount));
        for(int i=0;i<count;i++){
            float wx=pose.x+(i-(count-1)*0.5f)*wheelSpacing;
            b.draw(tire,wx-spec.wheelRadius,wheelY-spec.wheelRadius,spec.wheelRadius*2f,spec.wheelRadius*2f);
        }
        b.setColor(Color.WHITE);
    }

    private void renderLighting(float dt){
        if(rayHandler==null)return;
        Vector2 p=vehicle.chassis.getPosition();
        headlight.setPosition(p.x,p.y+0.1f);
        headlight.setDirection(vehicle.chassis.getAngle()*MathUtils.radiansToDegrees);
        underglow.setPosition(p.x,p.y-0.42f);
        brakeLight.setPosition(p.x-0.65f,p.y-0.05f);
        brakeLight.setActive(brake);
        float cycle=0.88f+0.12f*(0.5f+0.5f*MathUtils.sin(dayCycle));
        String preset=track.lighting.toLowerCase();
        float red=0.15f,green=0.18f,blue=0.24f;
        if(preset.contains("day")){red=0.22f;green=0.25f;blue=0.30f;}
        else if(preset.contains("sunset")||preset.contains("ember")){red=0.28f;green=0.13f;blue=0.08f;}
        else if(preset.contains("blue-hour")){red=0.08f;green=0.13f;blue=0.25f;}
        else if(preset.contains("neon")){red=0.13f;green=0.08f;blue=0.24f;}
        else if(preset.contains("biolume")){red=0.05f;green=0.19f;blue=0.15f;}
        else if(preset.contains("underwater")){red=0.04f;green=0.16f;blue=0.25f;}
        else if(preset.contains("mars")){red=0.22f;green=0.10f;blue=0.06f;}
        else if(preset.contains("aurora")){red=0.07f;green=0.19f;blue=0.23f;}
        else if(preset.contains("moon")){red=0.07f;green=0.09f;blue=0.18f;}
        rayHandler.setAmbientLight(red*cycle,green*cycle,blue*cycle,1f);
        rayHandler.setCombinedMatrix(camera);
        rayHandler.updateAndRender();
    }

    private void renderHud(){
        final float w=Gdx.graphics.getWidth(), h=Gdx.graphics.getHeight(); final float s=Math.max(0.85f,h/720f);
        Matrix4 ui=new Matrix4().setToOrtho2D(0,0,w,h);
        float speed=vehicle.chassis.getLinearVelocity().len()*7.2f;
        float fuelWidth=w*0.22f;
        shapes.setProjectionMatrix(ui);shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.008f,0.02f,0.04f,0.80f);shapes.rect(0,h-88f*s,w,88f*s);
        shapes.setColor(0.008f,0.02f,0.04f,0.72f);shapes.rect(0,0,w,100f*s);
        float stageProgress=MathUtils.clamp((vehicle.chassis.getPosition().x-1.8f)/398.2f,0f,1f);
        shapes.setColor(0.015f,0.045f,0.075f,0.98f);shapes.rect(0,h-4f*s,w,4f*s);
        shapes.setColor(new Color(0.08f,0.62f,0.92f,0.98f));shapes.rect(0,h-4f*s,w*stageProgress,4f*s);
        float controlY=51f*s,controlRadius=31f*s;
        shapes.setColor(brake?new Color(0.72f,0.22f,0.18f,0.98f):new Color(0.055f,0.20f,0.29f,0.96f));
        shapes.circle(w*0.135f,controlY,controlRadius,48);
        shapes.setColor(abilityPressed?new Color(0.10f,0.52f,0.78f,0.98f):new Color(0.055f,0.20f,0.29f,0.96f));
        shapes.circle(w*0.50f,controlY,controlRadius,48);
        shapes.setColor(accelerate?new Color(0.12f,0.58f,0.34f,0.98f):new Color(0.055f,0.20f,0.29f,0.96f));
        shapes.circle(w*0.865f,controlY,controlRadius,48);
        shapes.set(ShapeRenderer.ShapeType.Line);
        shapes.setColor(new Color(0.20f,0.72f,0.94f,0.9f));
        shapes.circle(w*0.135f,controlY,controlRadius,48);
        shapes.circle(w*0.50f,controlY,controlRadius,48);
        shapes.circle(w*0.865f,controlY,controlRadius,48);
        shapes.set(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.12f,0.18f,0.24f,0.95f);shapes.rect(w*0.39f,82f*s,fuelWidth,6f*s);
        shapes.setColor(fuel>35f?new Color(0.22f,0.88f,0.46f,1f):new Color(1f,0.28f,0.18f,1f));
        shapes.rect(w*0.39f,82f*s,fuelWidth*(fuel/100f),6f*s);
        shapes.setColor(0.12f,0.18f,0.24f,0.95f);shapes.rect(w*0.39f,60f*s,fuelWidth,5f*s);
        shapes.setColor(new Color(0.08f,0.62f,0.98f,1f));shapes.rect(w*0.39f,60f*s,fuelWidth*MathUtils.clamp(abilityCharge,0f,1f),5f*s);
        if(mode==Mode.STUNT){
            shapes.setColor(0.12f,0.18f,0.24f,0.95f);shapes.rect(w*0.39f,70f*s,fuelWidth,5f*s);
            shapes.setColor(new Color(1f,0.66f,0.18f,1f));shapes.rect(w*0.39f,70f*s,fuelWidth*MathUtils.clamp(stuntScore/1200f,0f,1f),5f*s);
        }
        shapes.end();

        batch.setShader(null);batch.setProjectionMatrix(ui);batch.begin();
        font.getData().setScale(1.12f*s);font.setColor(Color.WHITE);
        font.draw(batch,vehicle.spec.name,w*0.035f,h-30f*s);
        font.draw(batch,String.format("%03.0f KM/H",speed),w*0.28f,h-30f*s);
        font.draw(batch,"TILT "+(int)(vehicle.chassis.getAngle()*MathUtils.radiansToDegrees)+" DEG",w*0.49f,h-30f*s);
        font.draw(batch,"ABILITY "+(int)(abilityCharge*100)+"%",w*0.68f,h-30f*s);
        font.draw(batch,"PAUSE",w*0.87f,h-30f*s);
        font.getData().setScale(0.88f*s);font.setColor(new Color(0.58f,0.82f,0.96f,1f));
        font.draw(batch,"DIST "+(int)getRunDistance()+" m",w*0.035f,h-62f*s);
         font.draw(batch,getModeName(),w*0.49f,h-62f*s);
        font.draw(batch,"COINS "+coins,w*0.28f,h-62f*s);
        font.draw(batch,getModeStat(),w*0.68f,h-62f*s);
        if(combo>1)font.draw(batch,"COMBO x"+(int)combo,w*0.86f,h-62f*s);
        if(landingTimer>0f){
            font.getData().setScale(1.28f*s);
            if(landingFeedback.startsWith("PERFECT"))font.setColor(new Color(0.34f,1f,0.72f,1f));
            else if(landingFeedback.startsWith("CLEAN"))font.setColor(new Color(0.36f,0.82f,1f,1f));
            else font.setColor(new Color(1f,0.62f,0.30f,1f));
            font.draw(batch,landingFeedback,w*0.34f,h*0.39f);
        }
        font.getData().setScale(0.72f*s);font.setColor(new Color(0.70f,0.88f,0.96f,1f));
        font.draw(batch,"FUEL "+(int)fuel+"%",w*0.39f,98f*s);
        font.getData().setScale(1.02f*s);font.setColor(Color.WHITE);
        font.draw(batch,"BRAKE",w*0.105f,54f*s);font.draw(batch,"ABILITY",w*0.475f,54f*s);font.draw(batch,"THROTTLE",w*0.825f,54f*s);
        batch.end();
    }
    private void renderOverlay(String title,String subtitle){
        final float w=Gdx.graphics.getWidth(), h=Gdx.graphics.getHeight(); final float s=Math.max(0.85f,h/720f);
        Matrix4 ui=new Matrix4().setToOrtho2D(0,0,w,h);
        shapes.setProjectionMatrix(ui);shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0f,0.01f,0.025f,0.84f);shapes.rect(0,0,w,h);
        shapes.setColor(0.025f,0.075f,0.13f,0.99f);shapes.rect(w*0.13f,h*0.20f,w*0.74f,h*0.60f);
        shapes.setColor(0.08f,0.62f,0.92f,1f);shapes.rect(w*0.13f,h*0.78f,w*0.74f,4f*s);
        shapes.end();
        batch.setShader(null);batch.setProjectionMatrix(ui);batch.begin();
        font.getData().setScale(2.0f*s);font.setColor(Color.WHITE);font.draw(batch,title,w*0.22f,h*0.70f);
        font.getData().setScale(0.92f*s);font.setColor(new Color(0.75f,0.86f,0.95f,1f));
        if(screen==Screen.CRASHED){
            font.draw(batch,"DISTANCE  "+(int)lastRunDistance+" m",w*0.23f,h*0.59f);
            font.draw(batch,"COINS EARNED  "+lastRunCoins,w*0.23f,h*0.52f);
            font.draw(batch,"BEST DISTANCE  "+(int)bestDistance+" m",w*0.23f,h*0.45f);
            font.draw(batch,"STUNT SCORE  "+(int)lastRunStunt+"   |   FLIPS  "+flips,w*0.23f,h*0.38f);
            font.draw(batch,"PERFECT LANDINGS  "+perfectLandings,w*0.23f,h*0.33f);
            font.getData().setScale(1.0f*s);font.setColor(new Color(0.42f,0.82f,1f,1f));
            font.draw(batch,"MENU",w*0.19f,h*0.27f);
            font.setColor(canRescue()?new Color(0.42f,1f,0.70f,1f):new Color(0.48f,0.56f,0.64f,1f));
            font.draw(batch,rescueUsed?"RESCUE USED":(canRescue()?"RESCUE - 350":"RESCUE LOCKED"),w*0.43f,h*0.27f);
            font.setColor(new Color(0.42f,0.82f,1f,1f));font.draw(batch,"RACE AGAIN",w*0.72f,h*0.27f);
            font.getData().setScale(0.72f*s);font.setColor(new Color(0.60f,0.72f,0.83f,1f));
            font.draw(batch,"LEFT: MENU     CENTER: ONE-TIME RECOVERY     RIGHT: RETRY",w*0.17f,h*0.225f);
        }else{
            font.draw(batch,subtitle,w*0.22f,h*0.48f);
            font.getData().setScale(1.0f*s);font.setColor(new Color(0.42f,0.82f,1f,1f));
            font.draw(batch,"TAP LEFT FOR MENU",w*0.22f,h*0.34f);font.draw(batch,"TAP RIGHT TO RESTART",w*0.55f,h*0.34f);
        }
        batch.end();
    }

    @Override public void resize(int width,int height){camera.viewportWidth=width/PPM;camera.viewportHeight=height/PPM;camera.update();}
    @Override public void pause(){pauseRun();}
    @Override public void resume(){}
    @Override public void dispose(){if(world!=null)world.dispose();if(rayHandler!=null)rayHandler.dispose();if(batch!=null)batch.dispose();if(shapes!=null)shapes.dispose();if(font!=null)font.dispose();if(audio!=null)audio.dispose();if(bloomShader!=null)bloomShader.dispose();if(vignetteShader!=null)vignetteShader.dispose();for(Texture t:vehicleTextures)t.dispose();for(Texture t:backgrounds)if(t!=null)t.dispose();if(groundTexture!=null)for(Texture t:groundTexture)t.dispose();if(edgeTexture!=null)for(Texture t:edgeTexture)t.dispose();for(Texture t:new Texture[]{tire,spring,helmet,driverSuit,glow,coinGlow,boostGlow,smoke,spark,crateTexture,glassTexture,boulderTexture,coinTexture,exhaustTexture})if(t!=null)t.dispose();}
}
