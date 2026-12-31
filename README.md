# Joinify

A lightweight **Fabric**-based mod for Minecraft that introduces friend list management, real-time chat, custom player skins, and in-game multiplayer world hosting, with automatic **Ely.by** and **Microsoft/Mojang** authentication.

## ✨ Key Features

- **Dual Account Authentication:** Automatically detects whether you are running through **authlib-injector / Ely.by** or an official **Microsoft/Mojang** account and verifies your session with the launcher—no manual login required.
- **Custom Skins:** Upload a PNG skin (64x64 or 64x32, max 16 KB) with a **Classic** or **Slim** model from the **Skin** dialog. Skins are synced to friends in real time and applied to your player and other online players via a client mixin.
- **In-Game Full-Screen UI & Sidebar:**
  - Access a full-screen interface from the **Title Screen** (via the **Joinify** button next to "Multiplayer", or by pressing **`Z`**).
  - Access a compact sidebar from the **Pause Menu** during gameplay without obstructing your view.
- **Friend List & Real-Time Chat:** Add friends, manage friend requests (accept/decline), monitor online status, and send direct messages to other players.
- **World Hosting & One-Click Joining:**
  - Open your singleplayer world for multiplayer via the **Host World** button (configure *Game Mode*, *Allow Cheats*, and *Online Mode*).
  - Receive interactive toast notifications in the bottom-right corner when invited—press **`Y`** or click **Join** to connect instantly, without needing to enter server IP addresses or ports.
- **Bilingual Support:** Automatically adapts to your game language—supports both **English (`en_us`)** and **Indonesian (`id_id`)**.

## ⚠️ Limitations & Notes (`v0.2.0`)

- **Account Requirement:** Online connectivity requires a verified **Ely.by** session (via authlib-injector/launcher) or a valid official **Microsoft/Mojang** session. Browser-based OAuth login inside the mod is not available.
- **Skin Files:** Custom skins must be valid PNG files sized **64x64** or **64x32** pixels with a maximum of **16 KB**. If the native file dialog is unavailable, Joinify falls back to the newest `.png` in `.minecraft/joinify_skins/` (configurable folder hint shown in the Skin dialog).
- **Concurrent Room Limit:** The built-in relay server currently supports a maximum of **9 active rooms (hosts)** at any given time.
- **Fabric Only:** Versions for Forge and NeoForge are not yet available.

## 📋 Supported Versions

- **Minecraft `1.20.1`** (Fabric)
- **Minecraft `1.21.1`** (Fabric)
- **Minecraft `1.21.11`** (Fabric)

*(Requires [Fabric Loader](https://fabricmc.net) and [Fabric API](https://modrinth.com)).*

## 🚀 Installation

1. Download the `.jar` file corresponding to your Minecraft version from the **[Releases](https://github.com)** page.
2. Place the `.jar` file, along with the **Fabric API**, into your `.minecraft/mods/` folder.
3. Launch Minecraft with an **Ely.by** (for example via ElyPrismLauncher) or official **Microsoft/Mojang** account and press **`Z`** to open Joinify.

## 📄 License

This project is licensed under the **MIT** license — see the [LICENSE](LICENSE) file for full details.
