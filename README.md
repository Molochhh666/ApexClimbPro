# Apex Climb Pro

A landscape Android physics-driving game built with LibGDX 1.12.1, Box2D and Box2DLights. The project targets Android phones and packages ARM64, ARMv7 and x86_64 native libraries.

## Current game systems

- **30 vehicles** across six vehicle classes. Three are available at the start; the rest can be unlocked with earned coins.
- **70 track records across 10 biomes**, with seven elevation profiles, biome lighting, weather, per-track obstacle density, coin density, hazard lists, boost pads and hinged bridges.
- Box2D chassis and wheel-joint suspension with fixed 60 Hz simulation, airborne pitch control, traction control, braking, slope-aware clean/perfect landings, stunt/flip scoring and combo rewards. Engine and suspension upgrades use capped, diminishing multipliers so late-game levels do not destabilize the physics.
- Five play modes: Endless Adventure, Ghost Trial, AI Rival Race, Hazard Escape and Stunt Arena. Each mode has a distinct completion or failure condition.
- Fuel consumption and pickups, collectible coins and power-ups, bonus coin arcs over physical gaps, destructible crates/glass, rocks, approach-triggered falling debris, real terrain cut-outs for gaps/crevasses/broken bridges, and biome hazards that affect grip, momentum or vehicle motion.
- Garage progression with vehicle unlocks, per-vehicle engine/suspension/tyre/ability/roll-cage upgrades and per-car tuning. Upgrades have bounded performance multipliers and display their effect in the garage. Garage progress, currency and best distance are stored on device. A one-time 350-coin mid-run rescue can continue a non-completed run from a safe point beyond nearby hazards.
- Ghost Trial stores a best run locally for later comparisons. A rotating offline daily contract tracks distance, collected coins or flips and awards a one-time coin bonus when completed. Vehicle preview, telemetry HUD, engine audio, weather particles, parallax backgrounds and biome scenery are included.

## Touch controls

During a run, hold the lower-left area to brake, lower-middle to activate the vehicle ability, and lower-right to accelerate. The brake and throttle can be held together for airborne pitch control. Tap the upper-right area to pause.

On the main menu, tap the top row to choose a mode, the centre area to start, lower-left for the garage and lower-right to cycle tracks. In the garage, use the left and right edges to browse vehicles, the unlock band to purchase a locked vehicle, and the upgrade rows to spend coins.

## Build and validation

Requirements: JDK 17, Android SDK platform 34 and Gradle 8.7.

```bash
python3 scripts/validate_assets.py
gradle assembleDebug
python3 scripts/validate_assets.py --apk app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions validates track/vehicle data and hazard interaction coverage, builds the installable debug APK, and verifies that game data, runtime art/audio/shaders and ARM64/ARMv7/x86_64 LibGDX + Box2D native libraries are inside the APK. Its emulator smoke test launches a run, holds the throttle and brake controls, checks for runtime crashes, and uploads a gameplay screenshot and runtime log.

## Development status

This is an actively developed game build, not a finished commercial release. The Android build can be compiled and package-checked in CI, but real-device gameplay, touch usability, physics balancing, long-session stability, thermal/performance profiling and full content QA still need hands-on testing. It should not be described as a proven 2x Hill Climb Racing competitor until those gameplay and quality comparisons have actually been completed.
