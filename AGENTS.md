
## 1. Identity & Architecture
- **Mod Name:** Joinify
- **Mod ID:** `joinify`
- **Base Package:** `com.roguezyvorix.joinify`
- **Environment:** Client-side ONLY. Never put server-only classes or server-side registration hooks.
- **Mod Loaders:** Fabric, Forge, NeoForge (platform entrypoints: `JoinifyClient`/Fabric, `JoinifyForge`/Forge, `JoinifyNeoForge`/NeoForge; shared bootstrap in `JoinifyBootstrap`).
- **Mappings:** Mojang official mappings (Loom).
- **Multi-Version Tool:** Stonecutter (`dev.kikugie.stonecutter`)
- **Supported Stable Versions (v0.2.1, per `stonecutter.properties.toml`; 26+ deferred):** `1.18.2-fabric`, `1.18.2-forge`, `1.20.1-fabric`, `1.20.1-forge`, `1.21.1-fabric`, `1.21.1-neoforge`, `1.21.11-fabric`, `1.21.11-neoforge`.

### Current Architecture Notes (v0.2.1)
- **Auth & Session:** Client authenticates via Ely.by or Mojang/Microsoft session (`AuthManager`) and connects to Joinify backend over WebSocket (`JoinifySocketClient`). Server (`Server/index.js`) validates auth, stores session on `ws` (`_joinify`/`username`/`authenticatedUser`), accepts `accessToken` or `token`, and must not reject `sync/request_sync/refresh` when the WS session is already authenticated (no token re-send required). On session/DB mismatch, server should recover gracefully instead of dropping the socket.
- **Wardrobe / Skin Persistence:** Local wardrobe index is stored under `.minecraft/joinify_skins/skins.json` (`JoinifySkinLibrary`, including `activeSkinId`). On startup/tick, client re-applies the locally equipped active skin (`JoinifyBootstrap.tryApplyLocalActiveSkin`) so it persists across restart (Title Screen preview + in-world) and is not overwritten by auth/WS sync races.
- **Backend:** `Server/index.js` (Node.js, `ws` + `better-sqlite3`) uses SQLite (`Server/data/joinify.db`, WAL) for users/friends/pending/messages/wardrobe metadata; skin binaries are encrypted on disk. WebSocket keepalive (ping/pong) and tolerant message handling are required for tunnel stability.
- **Networking/Transport:** 1-port TCP-over-WebSocket multiplexing for host/join tunneling (`ws_host_*`, `ws_tunnel_*`); server should never close WS due to message order/format differences.

## 2. Strict Stonecutter Rules (CRITICAL)
This repository uses a single source tree (`src/main`) shared across multiple Minecraft versions.
1. **NEVER delete or break Stonecutter preprocessor comments** (`//? if ...`, `//?} else {`, `//?}`).
2. When writing code that differs between Minecraft versions (e.g., `DrawContext` methods, `Identifier` constructors, or `Screen` rendering), always wrap them properly:
   ```java
   //? if >=1.21.1 {
   Identifier id = Identifier.of("joinify", "textures/gui/panel.png");
   //?} else {
   /*
   Identifier id = new Identifier("joinify", "textures/gui/panel.png");
   */
   //?}
   ```
3. Do not manually uncomment inactive version blocks unless switching the active Stonecutter project via Gradle.

## 3. Coding & Dependency Guidelines
- **Lightweight Philosophy:** Keep the mod footprint small. Prefer built-in Java standard libraries (such as `java.net.http.HttpClient` for WebSocket/HTTP and `com.google.gson` bundled with Minecraft) instead of adding heavy external dependencies.
- **UI & Rendering:** Use Minecraft's `DrawContext`/`GuiGraphics` (`PoseStack` on <=1.19.x) for 2D rendering. Keep UI logic modular inside a dedicated `ui` or `screen` package.
- **Mixins:** Register mixins under the correct side in `src/main/resources/joinify.mixins.json` (client mixins in `"client"`). Keep mixins minimal and use `@Inject` cleanly without `@Overwrite`.
- **Multiplatform:** Keep shared logic in common code; gate loader/version differences with Stonecutter comments and the correct entrypoint class.

## 4. Build & Verification Commands
- **Check/Build single version (fast, low RAM):** `./gradlew :1.21.1-fabric:build`
- **Run test client:** `./gradlew :1.21.1-fabric:runClient`
- **Build all versions:** `./gradlew buildAndCollect`
- **RAM-safe sequential build (preferred for low-RAM/local verification):** run targets sequentially with `--no-daemon --max-workers=2` (max 2 workers; do not run parallel heavy builds).
  - Example: `./gradlew :1.20.1-forge:buildAndCollect --no-daemon` then `:1.21.1-fabric:buildAndCollect --no-daemon`
  - Full collection: `./gradlew buildAndCollect --no-daemon --max-workers=2`
- **Switch active IDE version:** `./gradlew -Pstonecutter.active=1.21.11-fabric` (or another target from `stonecutter.properties.toml`)

## 5. Agent Workflow
- Always implement features incrementally (skeleton -> basic UI -> logic/networking).
- Before modifying existing classes, inspect imports and package structures to match mappings for the target versions.
- When fixing compilation errors, verify compatibility across all supported Stonecutter targets (including 1.18.2 and Forge/NeoForge targets), not only Fabric 1.20.1+.
