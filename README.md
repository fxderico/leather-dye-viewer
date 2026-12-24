# Leather Dye Viewer

Fabric mod for Minecraft 1.21.11. Hover dyed leather armor and the tooltip shows the dyes behind the color.

Needs [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api). Works on anything dyeable, including horse and wolf armor.

## What the tooltip means

| Header | Meaning |
| --- | --- |
| **Dyes used** | The real dyes, recorded when the item was dyed. |
| **One way to make this color** | Nobody recorded the dyes, so this is a calculated recipe that gives the exact same color. The original may have used different dyes. |
| **No exact recipe found** | Usually a color set by commands or plugins. Shows the closest color you can craft in one go. |

Numbered lines are separate crafts: do 1, then dye the result with 2.

## Where to install it

- **Client only:** calculated recipes work on any server.
- **Client and server:** also records the real dyes from then on. Players without the mod can still join.
- **Singleplayer:** you get both.

Minecraft itself only saves the final color, so armor dyed before the mod was installed can only be calculated.

## Building

Needs Java 21.

```
./gradlew build                 # jar ends up in build/libs
./gradlew runGameTest           # server tests
./gradlew runClientGameTest     # client tests, with tooltip screenshots
```

## Releasing

Set `version` in `gradle.properties` and push it to `main`. Then on GitHub, open **Actions > Release > Run workflow**. It builds, tests, tags and publishes the jar. Pushing a `v<version>` tag does the same.
