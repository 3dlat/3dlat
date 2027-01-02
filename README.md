# 3dlat

A client-side mod for Kuudra runs in Hypixel SkyBlock. Minecraft 26.2, Fabric.

It shows information and changes how things look on your own screen. It does not click, aim or move for you.

## Features

**During a run**
- Pace card: your time against your best run, live, with an optional target time
- Shows who shoots Last Breath, and warns when nobody did
- Tentacles turn red when they can grab you and green when they cannot
- Reminder for the skip pearl when you break the pod
- Team rend pulls in your chat

**After a run**
- MVP, records and where you lost time
- Your last runs, supply times per pre spot, and averages of the players you win with
- Your own notes on players: `/3dlat note Name text`

**Looks (only you see them)**
- Kuudra, the tentacles and the mobs as birds, a cheese cube, a toast, an old TV, cats and more
- Your own 64x64 skins, also as a cube
- Another look for Kuudra in every phase
- Sounds and particles for your weapons

Open the menu with `/3dlat`. Move the cards with `/3dlat hud`.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 or newer for Minecraft 26.2.
2. Put these into your `mods` folder:
   - `3dlat-0.12.1.jar`
   - Fabric API
   - YetAnotherConfigLib (YACL) 3.9.4 or newer
   - Hypixel Mod API 1.0.2 or newer
3. Optional: Mod Menu.

The names of who pulled with rend, and your own rend numbers, need the IQ mod. Everything else works without it.

## Good to know

- **Use it at your own risk.** This mod is not made or approved by Hypixel.
- Some options send chat messages by themselves: Auto Reply, the Last Breath party message and the run summary party message. All of them are off until you turn them on, and Safe Mode blocks them all. Automatic messages may be against a server's rules.
- Your runs, notes and settings stay in the `config` folder on your computer.
- Adding a skin by player name asks Mojang for that skin.

## Source code

The code is here so that anyone can check what the mod does. To build it yourself you need Java 25:

```
./gradlew build
```

The mod file is then in `build/libs`. All rights reserved: please do not publish copies or changed versions.
