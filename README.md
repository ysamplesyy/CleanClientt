# CleanClient 1.14.0 (Fabric 1.21.11)

## Build
- Java 21 JDK is required.
- Run `build.bat` on Windows. The output JAR is in `build/libs/`.
- Fabric API must also be installed in the Minecraft `mods` folder.

## Menu
- Right Shift opens the menu.
- Existing menu layout, colors, fonts, textures, sounds and cosmetics are retained.
- The previous hard-coded server allow-list has been removed. The client modules can run in singleplayer and multiplayer.

## Combat / render notes
- `Bigger Hitboxes` expands remote player bounding boxes locally for client targeting and draws a larger outline. The server has its own hitboxes and may reject attacks outside its own reach/hitbox checks.
- `Player ESP` draws player outlines on top of world geometry, so they remain visible through blocks on the client.
- `Auto Crystal` uses the normal client interaction path; server rules still apply.
- Several helpers (Auto Mace, Shield Breaker, Stun Slam, Fast Crystal, Double Anchor and Auto Swap) select a suitable hotbar item; they do not independently guarantee a hit, break a shield, or perform a full combo.

## Important
Server lock: modules run only in singleplayer or on your own server (ServerLock.java). Bigger Hitboxes is visual only. Not compiled or tested yet.

## Fly module
The `Fly` module is permission-based: it activates vanilla flight only when the current world/server grants flight (`mayfly`, e.g. Creative or an authorized server permission). Its `Fly speed` slider controls the vanilla flying-speed value (0.01–0.20). It does not spoof movement packets or bypass server anti-cheat; a server that does not grant flight will reject/correct unauthorized movement.
