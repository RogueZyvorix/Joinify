
## 1. Identity & Architecture
- **Mod Name:** Zyconnect
- **Mod ID:** `zyconnect`
- **Base Package:** `com.roguezyvorix.zyconnect`
- **Environment:** Client-side ONLY (`ClientModInitializer`, `environment: "client"` in `fabric.mod.json`). Never put server-only classes or server-side registration hooks.
- **Mod Loader:** Fabric
- **Mappings:** Yarn Mappings
- **Multi-Version Tool:** Stonecutter (`dev.kikugie.stonecutter`)
- **Supported Versions:** `1.20.1`, `1.21.1`, `1.21.11`

## 2. Strict Stonecutter Rules (CRITICAL)
This repository uses a single source tree (`src/main`) shared across multiple Minecraft versions.
1. **NEVER delete or break Stonecutter preprocessor comments** (`//? if ...`, `//?} else {`, `//?}`).
2. When writing code that differs between Minecraft versions (e.g., `DrawContext` methods, `Identifier` constructors, or `Screen` rendering), always wrap them properly:
   ```java
   //? if >=1.21.1 {
   Identifier id = Identifier.of("zyconnect", "textures/gui/panel.png");
   //?} else {
   /*
   Identifier id = new Identifier("zyconnect", "textures/gui/panel.png");
   */
   //?}
   ```
3. Do not manually uncomment inactive version blocks unless switching the active Stonecutter project via Gradle.

## 3. Coding & Dependency Guidelines
- **Lightweight Philosophy:** Keep the mod footprint small. Prefer built-in Java standard libraries (such as `java.net.http.HttpClient` for WebSocket/HTTP and `com.google.gson` bundled with Minecraft) instead of adding heavy external dependencies.
- **UI & Rendering:** Use Minecraft's `DrawContext` for 2D rendering. Keep UI logic modular inside a dedicated `ui` or `screen` package.
- **Mixins:** Register all mixins strictly under the `"client"` array inside `src/main/resources/zyconnect.mixins.json`. Keep mixins minimal and use `@Inject` cleanly without `@Overwrite`.

## 4. Build & Verification Commands
- **Check/Build single version (fast, low RAM):** `./gradlew :1.21.1:build`
- **Run test client:** `./gradlew :1.21.1:runClient`
- **Build all versions:** `./gradlew buildAndCollect`
- **Switch active IDE version:** `./gradlew -Pstonecutter.active=1.21.1` (or `1.20.1` / `1.21.11`)

## 5. Agent Workflow
- Always implement features incrementally (skeleton -> basic UI -> logic/networking).
- Before modifying existing classes, inspect imports and package structures to match Yarn mappings for the target versions.
- When fixing compilation errors, verify compatibility across `1.20.1`, `1.21.1`, and `1.21.11`.
