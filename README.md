# Zyconnect

A lightweight **Fabric**-based mod for Minecraft that introduces friend list management, real-time chat, and in-game multiplayer world hosting, powered by **Ely.by** session authentication.

## ✨ Key Features

- **Automatic Ely.by Account Detection:** Verifies your Ely.by account session directly from the launcher—no manual login required.
- **In-Game Full-Screen UI & Sidebar:**
- Access a full-screen interface from the **Title Screen** (via the **Zyconnect** button next to "Multiplayer," or by pressing **`Z`**). 
- Access a compact sidebar from the **Pause Menu** during gameplay without obstructing your view.
- **Friend List & Real-Time Chat:** Add friends, manage friend requests (accept/decline), monitor online status, and send direct messages to other players.
- **World Hosting & One-Click Joining:**
- Open your singleplayer world for multiplayer via the **Host World** button (configure *Game Mode*, *Allow Cheats*, and *Online Mode* for Ely.by or offline accounts). 
- Receive interactive toast notifications in the bottom-right corner when invited—press **`Y`** or click **Join** to connect instantly, without needing to enter server IP addresses or ports.
- **Bilingual Support:** Automatically adapts to your game language—supports both **English (`en_us`)** and **Indonesian (`id_id`)**.

## ⚠️ Limitations & Notes (`v0.1.0`)

- **Requires Ely.by Account via Launcher:** Online connectivity currently functions only when an Ely.by account session is verified through the launcher. Browser-based OAuth login for offline players is not yet available.
- **Concurrent Room Limit:** The built-in relay server currently supports a maximum of **9 active rooms (hosts)** at any given time. - **Fabric Only:** Versions for Forge and NeoForge are not yet available.

## 📋 Supported Versions

- **Minecraft `1.20.1`** (Fabric)
- **Minecraft `1.21.1`** (Fabric)
- **Minecraft `1.21.11`** (Fabric)

*(Requires [Fabric Loader](https://fabricmc.net) and [Fabric API](https://modrinth.com)).*

## 🚀 Installation

1. Download the `.jar` file corresponding to your Minecraft version from the **[Releases](https://github.com)** page.
2. Place the `.jar` file, along with the **Fabric API**, into your `.minecraft/mods/` folder.
3. Launch Minecraft using an **Ely.by** account (for example, via ElyPrismLauncher) and press **`Z`** to open Zyconnect.

## 📄 License

This project is licensed under the **MIT** license — see the [LICENSE](LICENSE) file for full details.
