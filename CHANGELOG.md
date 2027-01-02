# Changelog

## v0.2.1 (2026-05-13)
### Joinify v0.2.1 — Session Sync Fixes, Wardrobe Persistence & Multi-Loader Targets

- **WebSocket Session Sync (Ely.by / Mojang):** Fixed "Sesi tidak valid" / sync issues by aligning auth-session handling on the backend (`ws` session fields, `accessToken`/`token` compatibility, tolerant `sync`/`request_sync`/`refresh` handling) and making reconnect/session recovery safer.
- **Wardrobe Skin Auto-Equip on Restart:** The last equipped local Wardrobe skin (`activeSkinId` in `.minecraft/joinify_skins/skins.json`) is now re-applied automatically on client startup (Title Screen preview and in-world), and is protected from being overwritten by auth/server-sync races.
- **Backend Persistence (SQLite):** Joinify server (`Server/index.js`) stores users/friends/pending/messages/wardrobe metadata in SQLite (WAL) with encrypted skin blob storage and WebSocket keepalive for more stable tunnel connections.
- **Stable Multi-Loader Targets (Stonecutter):** Release targets for v0.2.1 cover `1.18.2` (Fabric/Forge), `1.20.1` (Fabric/Forge), `1.21.1` (Fabric/NeoForge), and `1.21.11` (Fabric/NeoForge). Minecraft 26+ is deferred.

## v0.2.0 (2026-05-12)
### Joinify v0.2.0 — Rebrand, 2D/3D Wardrobe, Dual Auth & Unlimited Rooms

- **Rebrand to Joinify & Modern UI:** Added character preview on the Title Screen and Pause Menu, quick-access sidebar buttons (`J`, `H`, and `Wardrobe`), and a split-view messenger UI with right/left chat bubbles.
- **2D/3D Custom Skins Wardrobe:** Manage local `.png` skins (`Classic` and `Slim` models) with interactive 3D preview and automatic multiplayer skin synchronization.
- **Dual Account Authentication:** Supports both official **Microsoft / Mojang** accounts and **Ely.by** sessions seamlessly.
- **Easy Multiplayer World Hosting:** Two-step hosting flow from both the Title Screen and Pause Menu with secure WebSocket tunneling (no port forwarding required).
- **Live Server Status:** Real-time `Online` / `Offline` server health indicator on the Joinify screen.

## v0.1.0
- Initial release
