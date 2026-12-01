# Apex Climb Pro — LibGDX Android Project

A landscape Android arcade-driving project built on LibGDX 1.12.1, Box2D and Box2DLights. The game uses OpenGL ES 2.0, Box2D rigid bodies and WheelJoints, a Box2DLights shadow-casting headlight, GPU sprite batching, custom GLSL fragment shaders, procedural PNG art, and synthesized WAV audio.

## Build an Android debug APK

The repository is configured for Android API 34, minimum API 24, JDK 17, and Gradle 8.7. On a machine with Android SDK platform 34 and build-tools installed:

```bash
gradle assembleDebug
```

The APK output is `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions runs the same task on pushes to `main` / `master`, pull requests, and manual dispatch; download the `ApexClimbPro-app-debug` artifact from the workflow run.

## Native libraries

`app/build.gradle` defines the `natives` configuration for LibGDX and Box2D ARMv7/ARM64 classifier JARs. `copyAndroidNatives` extracts `lib/armeabi-v7a/*.so` and `lib/arm64-v8a/*.so` into `app/src/main/jniLibs`; `preBuild` depends on this task, and ABI filters restrict packaging to those two Android ABIs.

## Controls

- Touch: left lower region brakes, right lower region accelerates, center lower region activates the vehicle ability.
- Keyboard (when run on a desktop backend): A/D or left/right arrows drive; Space activates ability; Escape pauses; R toggles replay trace.
- Main menu: choose one of five modes from the upper row, tap the middle area to start, tap lower-left for garage, and tap lower-right to rotate the 70-track catalog.
- Garage: tap the left/right sides to browse the 30 unlocked vehicles; tap the middle upgrade bands to purchase engine, suspension, and tire levels.

## Included systems and content

- 30 unlocked data-driven vehicle specifications across six vehicle classes; infinite fuel is the default rule.
- 70 procedural track records over ten biomes, each with a seed, elevation profile, gravity, surface friction, lighting, weather, prop density and hazard list.
- Box2D chassis and wheel bodies connected with WheelJoints, suspension parameters, a driver torso/head ragdoll, terrain chain, crates, glass-like props, hinged bridge planks, coins and boost sensors.
- Five mode selections: Endless Adventure, Ghost Time Trial, AI Rival Race, Hazard Escape and Stunt Arena.
- Garage upgrades, vehicle browsing, coins, signature abilities, telemetry HUD, basic stunt/flip scoring, day/night ambient lighting, weather particle layers, replay trace buffer and generated sound effects.
- Box2DLights cone headlamp, point underglow/brake lights, two custom GLSL fragment shaders, and six-layer parallax backgrounds for each biome.

## Technical validation notes

The ZIP is generated and source/data assets are included. This environment did not have Gradle or an Android SDK installed, so no local APK was produced and the workflow has not been executed here. GitHub Actions is the intended reproducible Android build path. Device-level physics tuning, performance profiling, and Play Store release signing still require Android-device testing and release configuration.

## Scope caveats

This is a substantial playable prototype foundation, not a finished commercial release. Several requested systems are implemented in simplified form: the replay toggle renders a recent-position trace rather than a fully re-simulated cinematic replay; the ghost is a prior-run visual track rather than a persisted leaderboard ghost; the AI opponent uses a simple throttle controller; vehicle paint is data-driven tinting, while multiple rim styles and a full customization UI are not yet implemented. Advanced biome-specific hazards, destructible bridge breakage, and exhaustive ability-specific animations also need further gameplay work. The project contains no debug APK because this environment lacks Gradle, Android SDK components and network access.
