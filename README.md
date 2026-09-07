# [TaCZ] First Aid New Compat

Body-part damage compatibility between **Timeless and Classics Zero (TaCZ)** and **First Aid New** for Minecraft **1.20.1 / Forge**.

Gunshots damage the body part intersected by the bullet: head, torso, either arm, either leg, or either foot. The mod also integrates armor, armor penetration, explosions, and First Aid New's unconscious state.

## Features

- Eight body-part hit volumes, with armor applied through the corresponding equipment slot.
- Bullet damage and armor-piercing damage stay on the same body part, even when the first component causes the player to collapse.
- Downed-player hit detection extends beyond Minecraft's general entity bounding box. Crawling uses the vanilla swimming-pose offset, including TaCZ crawling.
- Explosion distribution uses the actual explosion center and preserves damage transferred from destroyed body parts.
- First Aid New retains control of pain, unconsciousness, rescue, death, and health synchronization.
- Optional integration with LRarmor's Defender protection and Medic rescue bonuses.
- **F3+B** displays the eight colored hit volumes alongside Minecraft's white entity bounding box. Both rendering and bullet intersection use the same geometry.

## Requirements

The following combination has been tested:

| Component | Version |
| --- | --- |
| Minecraft | 1.20.1 |
| Forge | 47.3.32 |
| [TaCZ](https://modrinth.com/mod/timeless-and-classics-zero) | 1.1.8-hotfix |
| [First Aid New](https://modrinth.com/mod/first-aid-new/version/eBaMj8Iw) | 1.3.1-hotfix20181682026+forge1.20.1 |
| Java | 17 |
| LRarmor (optional) | 0.1.4.4 |
| GeckoLib (required by LRarmor) | 4.8.4 |

First Aid New's Modrinth version label differs slightly from its JAR metadata; the link above identifies the tested file. This compatibility mod requires that exact First Aid New version. Other TaCZ or Forge versions are not verified merely because the loader accepts them.

## Installation

1. Install Minecraft 1.20.1 with Forge and the required mods listed above.
2. Add `tacz-firstaid-new-compat-1.0.4.jar` to the `mods` folder on **both the client and server**.
3. Remove older copies of this compatibility mod before updating.

Do **not** combine this mod with the original First Aid or the original TaCZ First Aid Compat. This project targets **First Aid New**, which shares the `firstaid` mod ID with the original mod.

LRarmor and GeckoLib are optional and are installed separately. Dependency JARs are not bundled in this repository or in the mod JAR.

## Hitbox display

Press **F3+B** to toggle Minecraft's hitbox display. The added volumes use these colors:

| Part | Color |
| --- | --- |
| Head | Red |
| Torso | Yellow |
| Left / right arm | Green / teal |
| Left / right leg | Blue / purple |
| Left / right foot | Pink / orange |

The white box remains Minecraft's general collision box. The colored volumes determine TaCZ body-part hits; they do not change movement collision with blocks.

## Build from source

The verified build workflow uses Windows and PowerShell:

```powershell
.\setup.ps1
.\gradlew.bat build
```

`setup.ps1` downloads the pinned mod dependencies and a Windows x64 JDK 17, verifies their hashes against `dependencies.lock.json`, and stores them under `.cache`. Use `-SkipJdk` if you already provide Java 17 through `JAVA_HOME`.

The Windows Gradle wrapper uses `.cache/gradle` and prefers a JDK installed in `.cache/tools/jdk`. Build output is `build/libs/tacz-firstaid-new-compat-1.0.4.jar`.

After the first successful dependency download, builds and tests can run with `--offline`. The setup script's bundled JDK workflow is Windows-specific; other operating systems have not been verified.

## Verification

```powershell
# Core integration: 25 tests, without LRarmor
.\gradlew.bat runGameTestServer --offline

# Optional integration: 29 tests, with LRarmor and GeckoLib
.\gradlew.bat -Plrarmor runGameTestServer --offline
```

Both suites passed for version 1.0.4. They cover real TaCZ bullet ticks, Minecraft explosions, armor, cancellation, and First Aid New state transitions. `build` alone does not run the GameTest server. Test classes are excluded from the distributed JAR.

See [TESTING.md](TESTING.md) for coverage and the limits of these checks.

## Known limitations

The hit volumes approximate body parts at the current tick. They do not follow individual limb animations, client render interpolation, or TaCZ's historical latency compensation. They are not a pixel-perfect collision mesh for an animated skin. Additional poses such as elytra flight are not covered by the test matrix.

The automated suites do not prove two-client visual synchronization, real network latency behavior, or the complete rescue interaction through player controls. The Forge client has loaded with 1.0.4; a complete visual check of the F3+B overlay remains outstanding.

## Credits and license

Created by **Ranazy**. Based on the body-part distribution work in [TaCZ FirstAidCompat](https://github.com/VoyagerVPN/TaCZ-FirstAidCompat), adapted for First Aid New.

This project is licensed under the [MIT License](LICENSE). TaCZ, First Aid New, LRarmor, and GeckoLib are separate projects with their own licenses.
