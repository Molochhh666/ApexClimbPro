#!/usr/bin/env python3
"""Validate ApexClimbPro's game data, runtime assets, and packaged APK."""
from __future__ import annotations

import argparse
import json
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app" / "src" / "main" / "assets"
GAME_SOURCE = ROOT / "app" / "src" / "main" / "java" / "com" / "apexclimbpro" / "game" / "ApexClimbGame.java"
SUPPORTED_PROFILES = {"rolling", "climbing", "stepped", "big-air", "technical", "downhill", "mixed"}
# Every declared biome hazard must map to an interaction branch in ApexClimbGame.
HAZARD_INTERACTION_MARKERS = (
    "spike", "rock", "boulder", "drone", "gate", "laser", "cactus", "coral",
    "cannon", "pine", "log", "root bridge", "wreck", "crater", "fall",
    "meteor", "rolling snow", "ice", "snow", "sand", "mud", "pit", "gap",
    "crevasse", "broken bridge", "wind", "current", "shear", "jet", "vent",
    "geyser", "spore", "steam", "vine", "snare",
)



def fail(message: str) -> None:
    print(f"[FAIL] {message}", file=sys.stderr)
    raise SystemExit(1)


def require_file(relative: str) -> None:
    if not (ASSETS / relative).is_file():
        fail(f"Missing runtime asset: {relative}")


def validate_project() -> tuple[int, int, int]:
    try:
        tracks = json.loads((ASSETS / "data" / "tracks.json").read_text(encoding="utf-8"))["tracks"]
        vehicles = json.loads((ASSETS / "data" / "vehicles.json").read_text(encoding="utf-8"))["vehicles"]
    except (OSError, KeyError, json.JSONDecodeError) as exc:
        fail(f"Could not read game data JSON: {exc}")

    if len(tracks) != 70 or len({t.get("id") for t in tracks}) != 70:
        fail("Expected 70 uniquely identified track records")
    if len(vehicles) != 30 or len({v.get("id") for v in vehicles}) != 30:
        fail("Expected 30 uniquely identified vehicle records")

    biomes = {track.get("biome") for track in tracks}
    if len(biomes) != 10:
        fail(f"Expected 10 biomes, found {len(biomes)}")

    all_hazards = {str(name).strip().lower() for track in tracks for name in track.get("hazards", [])}
    try:
        game_source = GAME_SOURCE.read_text(encoding="utf-8").lower()
        terrain_start = game_source.index("private void createterrain()")
        terrain_end = game_source.index("private vehicle createvehicle", terrain_start)
        effects_start = game_source.index("private void applytrackhazardeffects()")
        effects_end = game_source.index("private void activateability()", effects_start)
        interaction_source = game_source[terrain_start:terrain_end] + game_source[effects_start:effects_end]
    except (OSError, ValueError) as exc:
        fail(f"Could not inspect game hazard interaction code: {exc}")

    unsupported_hazards = []
    for name in sorted(all_hazards):
        matching_markers = [marker for marker in HAZARD_INTERACTION_MARKERS if marker in name]
        if not matching_markers or not any(marker in interaction_source for marker in matching_markers):
            unsupported_hazards.append(name)
    if unsupported_hazards:
        fail("Hazards without a matching terrain/physics interaction in ApexClimbGame.java: "
             + ", ".join(unsupported_hazards))

    for track in tracks:
        if track.get("elevationProfile") not in SUPPORTED_PROFILES:
            fail(f"Track {track.get('id')} has unsupported elevation profile")
        for field in ("gravity", "surfaceFriction", "lightingPreset", "weather",
                      "destructiblePropDensity", "coinDensity", "boostPadCount",
                      "bridgeCount", "hazards"):
            if field not in track:
                fail(f"Track {track.get('id')} is missing {field}")
        if not isinstance(track["hazards"], list) or not track["hazards"]:
            fail(f"Track {track.get('id')} must define at least one hazard")

    unlocked = 0
    for vehicle in vehicles:
        for field in ("name", "class", "wheelCount", "bodyWidth", "bodyHeight",
                      "wheelRadius", "engineTorque", "topSpeed", "grip", "ability",
                      "abilityCooldown", "paint", "unlocked", "unlockPrice", "fuel"):
            if field not in vehicle:
                fail(f"Vehicle {vehicle.get('id')} is missing {field}")
        if vehicle["fuel"] != "standard":
            fail(f"Vehicle {vehicle['id']} fuel setting must match the in-game fuel system")
        if any(float(vehicle[field]) <= 0 for field in ("bodyWidth", "bodyHeight", "wheelRadius", "engineTorque", "topSpeed", "grip", "massScale")):
            fail(f"Vehicle {vehicle['id']} has a non-positive physics dimension or performance value")
        if not 2 <= int(vehicle["wheelCount"]) <= 6:
            fail(f"Vehicle {vehicle['id']} wheelCount must be between 2 and 6")
        if vehicle["unlocked"]:
            unlocked += 1
        elif vehicle["unlockPrice"] <= 0:
            fail(f"Locked vehicle {vehicle['id']} needs a positive unlock price")
    if unlocked < 1 or unlocked >= len(vehicles):
        fail("Vehicle progression must include both unlocked and unlockable cars")

    required = [
        "images/vehicles/tire_tread.png",
        "images/vehicles/shock_spring.png",
        "images/vehicles/driver_helmet.png",
        "images/vehicles/driver_suit.png",
        "images/vehicles/exhaust_flame.png",
        "images/effects/glow.png",
        "images/effects/coin_glow.png",
        "images/effects/boost_glow.png",
        "images/effects/smoke.png",
        "images/effects/spark.png",
        "images/effects/crate_wood.png",
        "images/effects/glass_barrier.png",
        "images/effects/boulder.png",
        "images/effects/coin.png",
        "audio/ambient_alpine.wav",
        "audio/ambient_cyber.wav",
        "audio/engine_offroad.wav",
        "audio/engine_heavy.wav",
        "audio/engine_sport.wav",
        "audio/boost_launch.wav",
        "audio/coin_chime.wav",
        "audio/crate_smash.wav",
        "audio/stunt_fanfare.wav",
        "audio/suspension_thud.wav",
        "audio/turbo_hiss.wav",
        "shaders/batch.vert",
        "shaders/bloom_glow.frag",
        "shaders/vignette_speed.frag",
    ]
    for i in range(1, 7):
        required.append(f"images/vehicles/chassis_{i}.png")
    for i in range(1, 11):
        required.extend((f"images/biomes/ground_{i:02d}.png", f"images/biomes/edge_{i:02d}.png"))
        for layer in range(1, 7):
            required.append(f"images/backgrounds/biome_{i:02d}_layer_{layer}.png")
    for relative in required:
        require_file(relative)

    print(f"[OK] {len(vehicles)} vehicles ({unlocked} unlocked), "
          f"{len(tracks)} tracks, {len(biomes)} biomes, {len(all_hazards)} interactive hazard types, "
          f"and {len(required)} runtime assets")
    return len(vehicles), len(tracks), len(required)


def validate_apk(apk_path: Path) -> None:
    if not apk_path.is_file():
        fail(f"APK not found: {apk_path}")
    try:
        with zipfile.ZipFile(apk_path) as archive:
            names = set(archive.namelist())
            corrupt = archive.testzip()
            if corrupt:
                fail(f"APK contains a corrupt ZIP member: {corrupt}")
    except (OSError, zipfile.BadZipFile) as exc:
        fail(f"APK is not a valid ZIP archive: {exc}")

    required_entries = [
        "AndroidManifest.xml",
        "assets/data/tracks.json",
        "assets/data/vehicles.json",
        "assets/images/backgrounds/biome_10_layer_6.png",
        "assets/audio/engine_offroad.wav",
        "assets/shaders/batch.vert",
    ]
    for relative in required_entries:
        if relative not in names:
            fail(f"APK is missing packaged entry: {relative}")

    native_names = ("libgdx.so", "libgdx-box2d.so")
    for abi in ("arm64-v8a", "armeabi-v7a", "x86_64"):
        for native in native_names:
            if f"lib/{abi}/{native}" not in names:
                fail(f"APK is missing {abi} native library: {native}")

    print(f"[OK] APK package integrity and ARM64, ARMv7 and x86_64 native libraries verified ({apk_path.stat().st_size:,} bytes)")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", type=Path, help="Also inspect the assembled APK ZIP and native libraries")
    args = parser.parse_args()
    validate_project()
    if args.apk:
        validate_apk(args.apk)


if __name__ == "__main__":
    main()
