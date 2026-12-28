# leg1tka — Java / Fabric 26.3

Raven-inspired client GUI and a basic smooth PvP AimAssist implementation.

## Controls
- Insert: open GUI
- R: toggle AimAssist
- GUI: enable/disable, Speed, FOV, target point (Head / Body / Legs)
- Config: `config/legitassist.properties`

## AimAssist behaviour
When enabled, the client selects another living player inside the configured distance
and horizontal FOV, then smoothly adjusts local yaw/pitch toward the selected body point.

Triggerbot: attacks the player under the crosshair only with a full cooldown and while
falling after a jump (critical hit). Sprinting cancels crits, so it waits until you stop.
ESP: body outline, name, held items (with their names) and armor, also through walls.

## Build
JDK 25 + Gradle 9.5.1: `gradle build`. The mod is `build/libs/legitassist-0.2.0.jar`
(not the `-sources` one). Or push the project to GitHub: the workflow in
`.github/workflows/build.yml` builds the jar and attaches it as an artifact.

Install into `mods/` with Fabric Loader 0.19.5+ and Fabric API for 26.3.
