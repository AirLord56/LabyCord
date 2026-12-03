# LabyCord

LabyCord is a Laby Client addon that brings Discord voice information into Minecraft.

## Features

- Customizable voice channel HUD with speaking, mute and deafen indicators.
- Minecraft skin heads, Discord avatars or initials.
- Local Minecraft account linking and optional chat notifications.
- Configurable mute and deafen hotkeys.
- English, Spanish and German translations.

## Requirements

- Laby Client with Minecraft 1.21.11.
- The Discord desktop app and authorization for LabyCord. Public use depends on Discord RPC approval.
- Java 21 or a compatible JDK for development (the CI workflow uses JDK 25).

Enable LabyCord in the addon settings, select **Connect to Discord**, authorize the application and add the HUD widget in the HUD editor.

## Build

```sh
./gradlew build
./gradlew createReleaseJar
```

On Windows, use `gradlew.bat` instead. The release JAR is generated in `build/libs/`. The build includes regression checks.

## Privacy

Account links are stored locally. OAuth tokens are encrypted with Windows DPAPI where available; otherwise, they are kept in memory only. Minecraft heads are retrieved from Skin Render and avatars from Discord. LabyCord does not operate a backend or record voice audio.

Never share configuration files or authorization tokens. To revoke access, remove LabyCord from Discord's Authorized Apps.

---

Developed by **AirLord56**. Not affiliated with Discord or LabyMedia.
