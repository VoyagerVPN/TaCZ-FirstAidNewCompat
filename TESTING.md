# Integration tests

Verified environment: Minecraft 1.20.1, Forge 47.3.32, TaCZ 1.1.8-hotfix, First Aid New 1.3.1-hotfix20181682026+forge1.20.1, and Java 17.

Version 1.0.4 passed **25/25 core GameTests** and **29/29 with LRarmor 0.1.4.4 and GeckoLib 4.8.4**.

## Run

```powershell
.\setup.ps1
.\gradlew.bat build runGameTestServer
.\gradlew.bat -Plrarmor runGameTestServer
```

Add `--offline` after the dependencies have been downloaded. A successful `build` is not evidence that the GameTests ran: check the server's `All ... required tests passed` message. Test sources and their structure template are not packaged in the mod JAR.

## Coverage

| Area | Scenarios |
| --- | --- |
| Body-part selection | All eight parts at four rotations; both sides of arm/torso, head/torso, and foot/leg boundaries |
| Bullet sequence | Normal and armor-piercing components; two differently rotated targets pierced by one bullet; collapse between components |
| Armor and effects | Four diamond armor slots and durability; Protection; Resistance; armor penetration; morphine preservation |
| First Aid New | Critical condition from gunshots and explosions; rescue through New's API; repeated collapse; death; friendly mode; totems |
| Explosions | Actual blast center; two victims; opposite sides; damage conservation through a destroyed foot |
| Cancellation | Walls; TaCZ Pre cancellation; First Aid damage cancellation; a successful subsequent shot |
| Other damage | Falls, fire, and melee, using the actual incoming damage after vanilla adjustments |
| Posture | Full and partial collapse; body rotation; passenger exclusion; crawling pose with and without the TaCZ crawl flag |
| Extended collision | Real bullets reach a downed torso outside the general AABB at four rotations, with single-hit and piercing paths |
| Empty space | A bullet above the crawling model does not damage it merely because it crosses the general AABB |
| Optional LRarmor | All 62 armor items; Defender against bullets, explosions, falls, and transferred damage; Medic activation, healing, and cooldown preservation |

## Test boundary

Targets are real `ServerPlayer` instances in a `ServerLevel`. Only packet sending is stubbed. Spawn protection expires through normal player ticks; damage handlers are not replaced.

Projectile tests construct a real `EntityKineticBullet` using AK-47 data and TaCZ's public property API. They set the initial position, velocity, damage, armor penetration, and piercing count, then call the bullet's real `tick()`. TaCZ performs collision detection and damage processing. Tests do not write a hit location into these bullets.

Eight focused tests also exercise events and geometry directly. Seventeen core tests use real projectile or explosion processing and related damage behavior. Four additional tests cover LRarmor.

Explosions use `ServerLevel.explode`. PvP, temporary blocks, event listeners, and changed settings are restored after each scenario. Medic healing tests temporarily disable natural regeneration.

Crawling tests set `Pose.SWIMMING` through the public API and advance the transition with player ticks. They do not operate a trapdoor or press the crawl key. Rescue is exercised through New's API, not by holding the interaction key.

## Reproduced regressions

- **1.0.2:** A boundary hit could select a neighboring part because the general entity AABB supplied the impact position. The fix selects the first body-part intersection.
- **1.0.2:** Collapse from the first damage component could move the piercing component to another body part. The part is now retained for the whole hit.
- **1.0.3:** The custom distributions skipped the Forge damage hook needed by Defender. Medic also needed its native handler called before First Aid canceled the hurt event. Loading without LRarmor is separately verified.
- **1.0.4:** A vertical bullet above the protruding downed torso missed the general entity box and left 100 HP instead of 90. Body-part intersection now participates in TaCZ's entity search, before damage distribution.

## Remaining manual verification

The suites do not exercise trigger input, ammo consumption, client animation, HUD behavior, actual network latency, or synchronization between two clients. The eight debug volumes share collision geometry, but their visual alignment across client poses still needs an in-game review. The Forge client loaded version 1.0.4; the complete F3+B visual check was not completed.

Individual limb animation, render interpolation, historical hitbox rewind, and elytra flight are outside the verified geometry.
