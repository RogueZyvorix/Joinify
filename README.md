# Joinify

A lightweight **client-side** Minecraft mod for managing friends, real-time chat, custom player skins, and in-game world hosting — with automatic **Ely.by** and **Microsoft/Mojang** session authentication.

## ✨ Key Features

- **Dual Account Authentication:** Automatically detects whether you are running through **authlib-injector / Ely.by** or an official **Microsoft/Mojang** account and verifies your session with the launcher — no manual login required.
- **WebSocket Session Sync (v0.2.1):** More reliable Joinify server connection with session recovery/keepalive handling, so friends/refresh actions stay in sync after authentication.
- **Wardrobe & Custom Skins:** Upload PNG skins (64x64 or 64x32, max 16 KB) with **Classic** or **Slim** model, preview them in 2D/3D, and sync the active skin to friends in real time.
- **Auto-Equip on Restart (v0.2.1):** The last equipped Wardrobe skin is saved locally and automatically re-applied on Minecraft startup (Title Screen preview and in-world), without being lost after Ely.by auth / server sync.
- **In-Game Full-Screen UI & Sidebar:**
  - Access a full-screen interface from the **Title Screen** (via the **Joinify** button next to "Multiplayer", or by pressing **`Z`**).
  - Access a compact sidebar from the **Pause Menu** during gameplay without obstructing your view.
- **Friend List & Real-Time Chat:** Add friends, manage friend requests (accept/decline), monitor online status, and send direct messages.
- **World Hosting & One-Click Joining:**
  - Open your singleplayer world for multiplayer via the **Host World** button (configure *Game Mode*, *Allow Cheats*, and *Online Mode*).
  - Receive interactive toast notifications in the bottom-right corner when invited — press **`Y`** or click **Join** to connect instantly.
- **Bilingual Support:** Automatically adapts to your game language — supports **English (`en_us`)** and **Indonesian (`id_id`)**.

## ⚠️ Limitations & Notes (`v0.2.1`)

- **Account Requirement:** Online connectivity requires a verified **Ely.by** session (via authlib-injector/launcher) or a valid official **Microsoft/Mojang** session. Browser-based OAuth login inside the mod is not available.
- **Skin Files:** Custom skins must be valid PNG files sized **64x64** or **64x32** pixels with a maximum of **16 KB**. If the native file dialog is unavailable, Joinify falls back to the newest `.png` in `.minecraft/joinify_skins/` (configurable folder hint shown in the Skin dialog).
- **Relay/Hosting:** Multiplayer hosting uses Joinify's WebSocket relay/tunnel backend; availability depends on the configured Joinify server.
- **Client-side mod:** Joinify is a client mod. Install it on the client; server-side installation is not required.

## 📋 Supported Versions (v0.2.1)

Stable targets (per `stonecutter.properties.toml`; Minecraft 26+ is deferred):

- **Minecraft `1.18.2`** — Fabric, Forge
- **Minecraft `1.20.1`** — Fabric, Forge
- **Minecraft `1.21.1`** — Fabric, NeoForge
- **Minecraft `1.21.11`** — Fabric, NeoForge

*Requires the matching mod loader for your target (Fabric Loader + Fabric API for Fabric targets).*

## 🚀 Installation

1. Download the `.jar` for your Minecraft version and mod loader from the **Releases** page.
2. Place the `.jar` into your `.minecraft/mods/` folder (for Fabric targets, also install **Fabric API**).
3. Launch Minecraft with an **Ely.by** (e.g. ElyPrismLauncher) or official **Microsoft/Mojang** account and press **`Z`** to open Joinify.

## 🖥️ Backend (Joinify Server)

The Joinify backend (`Server/index.js`) uses a WebSocket API with **SQLite** (`better-sqlite3`, WAL mode) for persistent user/friend/chat/wardrobe metadata, and stores skin files as encrypted blobs on disk.

## 📄 License

This project is licensed under the **MIT** license — see the [LICENSE](LICENSE) file for full details.
