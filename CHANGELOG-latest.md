### Joinify v0.2.1 — Session Sync Fixes, Wardrobe Persistence & Multi-Loader Targets

- **WebSocket Session Sync (Ely.by / Mojang):** Fixed "Sesi tidak valid" / sync issues by aligning auth-session handling on the backend (`ws` session fields, `accessToken`/`token` compatibility, tolerant `sync`/`request_sync`/`refresh` handling) and making reconnect/session recovery safer.
- **Wardrobe Skin Auto-Equip on Restart:** The last equipped local Wardrobe skin (`activeSkinId` in `.minecraft/joinify_skins/skins.json`) is now re-applied automatically on client startup (Title Screen preview and in-world), and is protected from being overwritten by auth/server-sync races.
- **Backend Persistence (SQLite):** Joinify server (`Server/index.js`) stores users/friends/pending/messages/wardrobe metadata in SQLite (WAL) with encrypted skin blob storage and WebSocket keepalive for more stable tunnel connections.
- **Stable Multi-Loader Targets (Stonecutter):** Release targets for v0.2.1 cover `1.18.2` (Fabric/Forge), `1.20.1` (Fabric/Forge), `1.21.1` (Fabric/NeoForge), and `1.21.11` (Fabric/NeoForge). Minecraft 26+ is deferred.
