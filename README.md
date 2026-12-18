# VEX Client

Fabric client mod for **Minecraft 1.21.11** (Java 21).

- Press **Right Shift** in-game to open the VEX menu (press it again or Esc to close).
- Radial menu with smooth open/close animation.
- Your own skin, full body, doing the **floss** in the middle.
- "VEX CLIENT" logo on the menu + an always-on HUD watermark.
- Hover a bubble: it springs up smoothly. Left-click opens its module list (mouse wheel scrolls).
- Left-click a module = toggle. **Right-click a module = settings + hotkey binding.**
- Modules marked SOON are planned; SP = single-player worlds only.

## Get the .jar (no coding needed)

1. Create a new GitHub repo and upload everything in this folder (keep the `.github` folder!).
2. Open the repo's **Actions** tab -> the **Build VEX Client** run -> download the **VEX-Client-jar** artifact.
3. Unzip it. Put the `vex-client-1.0.0.jar` in your `.minecraft/mods` folder
   together with **Fabric API** (for 1.21.11) and Fabric Loader 0.18+.

Or build locally: install Java 21 + Gradle 9.2+, then run `gradle build`. The jar lands in `build/libs/`.

## Adding modules

Open `src/main/java/com/vexclient/feature/Features.java` and add a line like:

```java
public static final Feature MY_THING = add(new Feature("My Thing", "What it does", Category.CLIENT, false, true));
```

It shows up in its category panel automatically and is saved to `config/vexclient.properties`.
Then check `MY_THING.enabled` wherever your logic lives (e.g. the tick event in `VexClient.java`).

## Allowed servers

Fly and Speed only work in single-player worlds and on servers you list. After you run the game once,
open `config/vexclient.properties` and edit the line:

```
allowed_servers=localhost,127.0.0.1,your.server.address
```
