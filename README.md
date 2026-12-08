<div align="center">

# Cubiq Launcher

**An open-source Minecraft: Java Edition launcher for Android with an authentic PC launcher experience.**

[![Release](https://img.shields.io/github/v/release/VivxKumar07/Cubiq-Launcher?style=flat-square&color=40c463)](https://github.com/VivxKumar07/Cubiq-Launcher/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0+-green?style=flat-square&logo=android&logoColor=white)](https://github.com/VivxKumar07/Cubiq-Launcher)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square)](LICENSE)
[![Based on](https://img.shields.io/badge/Based%20on-ZalithLauncher2%20%26%20Pojav-orange?style=flat-square)](https://github.com/MovTery/ZalithLauncher2)

**Official Website of Cubiq Launcher :** https://cubiq.antideploy.app/

**Cubiq Launcher** is a modern, high-performance, open-source **Minecraft: Java Edition launcher for Android** designed from the ground up with an authentic, pixel-accurate PC Minecraft Launcher interface built natively in **Jetpack Compose**.

Experience seamless desktop Minecraft Java on mobile with hardware-accelerated Vulkan & OpenGL ES renderers, customizable touch controls, physical gamepad support, peer-to-peer LAN multiplayer, and one-click modding.

[📥 **Download Latest APK**](https://github.com/VivxKumar07/Cubiq-Launcher/releases/latest) • [✨ **Features**](#features) • [📖 **Quick Start**](#quick-start) • [⚖️ **Fork Terms & GPLv3**](#fork-terms-gplv3-section-7) • [📜 **Credits**](#credits)

</div>

---

## What's New in v1.2.1

- Unified **Santa Claus Holiday Theme** (crimson/gold buttons, visible snowfall, garland lights, fireplace/live backdrops) with a one-tap switch in **Settings → Customization** to turn seasonal effects off and return to classic normal look
- Redesigned compressed & expanded sidebar with sharp custom icons fitting in a single view without scrolling, unobstructed floating 3D avatar badge, Hero Card toggle + **Cubiq Reimagined Lobby Mode** quick cards, and top-bar unofficial fork notice (no startup popup)
- **Cubiq Skins & 3D Gear Overhaul**: real full-body 3D skin previews, catalog pagination (`Load More`), English-translated cosmetic names, flowing cape shimmer wave, accurate 3D outer gear & orbiting companion pets, and instant stage equipping
- New **Customization** tab placed right beside **Renderer** & **Game** featuring an interactive **Mouse Cursor Style** switcher, first-time setup wizard, and full-page scrollable Unpack Setup
- Fixed **Friends & Party** tab & naming, joystick hold-up sprint locking, and optimized Vulkan settings for Cubiq Edition (Horizon)

---

## Features

- Desktop-inspired Jetpack Compose interface with customizable themes, wallpapers, holiday visuals, lobby music, and click sound packs
- Collapsible PC sidebar in landscape mode that showcases an interactive 3D skin stage on the home screen
- Full Java Edition support (1.7 through 1.21+) plus integrated Minecraft Cubiq Edition (Horizon Rust)
- Touch controls editor, Bedrock/Pocket controls, ZL1 and ZL2 menus, custom mouse cursor packs, hardware gamepads, and keyboard/mouse remapping
- Mod loaders built in: Fabric, Forge, NeoForge, and Quilt with direct Modrinth and CurseForge downloads
- Multiple graphics renderers including Krypton Wrapper, Kopper Zink, GL4ES, LTW, and MobileGlues
- Accounts for Microsoft, Ely.by, Offline profiles, and Cubiq ID with Friends, Unique ID lookup, Parties, and Terracotta P2P LAN
- Vertical Wardrobe with Cubiq Store skins, 3D animated capes, and 3D hats, wings, outfits, and companion pets
- Built-in screen recorder and screenshot tool saving to `Movies/Cubiq` and `Pictures/Cubiq` with internal audio support
- In-app updater that downloads and installs new releases directly inside the launcher

---

## Requirements

- Android 8.0 (API 26) or newer
- 3 GB RAM minimum (6 GB+ recommended for mods and shaders)
- 2 GB+ free storage

---

## Quick Start

- Download the APK for your device from [Releases](https://github.com/VivxKumar07/Cubiq-Launcher/releases/latest)
- Install the APK and grant unknown-app installation if prompted
- Add a Microsoft, Ely.by, Offline, or Cubiq account from the profile menu
- Pick or create an installation, then tap PLAY

---

## Building from Source

Requires JDK 17 or 21 and Android SDK (API 34+).

```bash
git clone --recursive https://github.com/VivxKumar07/Cubiq-Launcher.git
cd Cubiq-Launcher
./gradlew :CubiqLauncher:assembleDebug
```

Built APKs are written to `CubiqLauncher/build/outputs/apk/debug/`.

---

## Fork Terms (GPLv3 Section 7)

Cubiq Launcher is an unofficial modified fork of [ZalithLauncher 2](https://github.com/MovTery/ZalithLauncher2) by MovTery and [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher). Any distributed fork or derivative build must keep original copyright notices, disclose that it is an unofficial modified version, use a distinct name and version, and stay licensed under GNU GPLv3.

---

## Credits

- ZalithLauncher 2 (MovTery and contributors) - GPL-3.0
- PojavLauncher (PojavLauncherTeam) - GPL-3.0
- LWJGL 3, GL4ES, Mesa/Zink, Terracotta, authlib-injector, Horizon Engine

Minecraft is a trademark of Mojang Synergies AB and Microsoft Corporation. Cubiq Launcher is an independent community project and is not affiliated with Mojang or Microsoft.
