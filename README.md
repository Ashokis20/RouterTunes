# RouterTunes

**RouterTunes** is an FTP-based Android music player for streaming music from your own router, home server, or any compatible FTP server. Add your own server details and browse your remote music library without downloading every song before playback.

> **FTP-only edition:** RouterTunes uses FTP connections configured by the user. SMB/SMB1/SMB2/SMB3 and the Privacy Vault/SSH feature are not included.

## Highlights

- **Use your own FTP server:** Connect to any reachable FTP server for which you have valid access permissions. The app is not locked to a particular router brand or network.
- **Multiple FTP profiles:** Save and switch between connection profiles with a custom name, server hostname/IP, port, username, password, and music root folder.
- **Direct remote music streaming:** Play supported tracks from the FTP library through the app's streaming bridge. The complete song does not need to be downloaded first.
- **Lyrics alongside music:** Retrieve and display synchronized TTML/XML lyrics for supported tracks.
- **Original + Latin transliteration:** View the original-script lyrics, Latin-script pronunciation/transliteration, or both together. This helps with reading lyrics in languages such as Telugu; it is transliteration, not a translation of the meaning into English.
- **Lyrics display controls:** Switch between word-focused and line-focused lyric display, and import TTML/XML lyrics for a track.
- **Offline listening:** Download tracks for local playback, keep available artwork and lyric sidecars with offline tracks, and import audio files from the device.
- **Play music stored on your device:** Browse and add audio files from your phone or Android device using the file picker, then play them directly in RouterTunes without connecting to an FTP server.
- **FTP recycle bin:** Move remote songs or albums to the RouterTunes trash folder and restore them while retained. By default, items are automatically deleted after 24 hours; the auto-expiry setting can be disabled.
- **Google Cast:** Cast supported playback to compatible Cast devices on your network.
- **Rich artwork experience:** Display static and supported animated album artwork, switch between square and fullscreen artwork, and enjoy artwork-driven theme colors and a blurred background effect in the lyrics view.
- **Player controls:** Playback queue, shuffle, repeat, playlists, favourites, and playback notification controls.

## Music and artwork formats

Remote library audio extensions recognized by the app include:

- M4A / MP4
- AAC
- FLAC
- MP3
- WAV
- OGG
- OPUS

Artwork and companion files can include JPG/JPEG/PNG images and supported animated MP4, WebP, and GIF artwork. Availability depends on the files present on the FTP server and the server's permissions.

## Lyrics

RouterTunes supports synchronized TTML/XML lyric sidecars.

Lyrics display options include:
- Original lyrics in their source script.
- Latin transliteration/pronunciation.
- Original lyrics and Latin transliteration together.
- Word-focused or line-focused display.

**Language note:** Latin transliteration changes the script to make pronunciation easier to read. It does not translate Telugu or another language into English or change the lyrics' meaning.

## Remote recycle bin

The FTP recycle bin moves remote items into a hidden `.routertunes-trash` folder inside the configured FTP root. Items can be restored while they remain there. The default retention period is **24 hours**, and auto-expiry can be disabled in the app's setting.

This is the remote FTP recycle bin. Removing an offline download deletes its local files; the current edition does not provide a separate offline recycle bin.

The FTP account must have the necessary directory listing, read, write, rename, and delete permissions for the corresponding features to work.

## FTP connection and security

1. Open RouterTunes and go to **Settings / Connections**.
2. Create a new connection profile.
3. Enter a profile name, FTP hostname or IP address, port, username, password, and music root folder.
4. Save the profile, select it, and connect/scan the library.

Saved profile passwords are encrypted locally using AES-GCM with a key held in Android Keystore.

**Important:** Standard FTP does not encrypt credentials or data while they travel across the network. Use it only on a trusted network. This edition does not implement FTPS or SFTP. The app does not ship with a preconfigured router address or shared credentials.

## What this edition does not include

- No SMB, SMB1, SMB2, or SMB3 connection support.
- No Privacy Vault or SSH vault integration.
- No FTPS or SFTP support.
- No built-in router account or preconfigured router profiles.

## Requirements

- Android 8.0 (API 26) or newer.
- For building: JDK 17 and Android SDK Platform 36.

## Build from source

Requirements: JDK 17 and Android SDK Platform 36.

Windows PowerShell:

```powershell
.\\gradlew.bat assembleDebug
```

Linux or macOS:

```bash
chmod +x ./gradlew
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.


## Version 1.0 — ARM Mobile Edition

This release is built specifically for ARM-based Android mobile devices.

### Native architecture support
- `arm64-v8a` — 64-bit ARM Android devices.
- `armeabi-v7a` — 32-bit ARM Android devices.
- x86 and x86_64 native libraries have been excluded to reduce APK size.

The release APK is approximately 108 MB, compared with the previous 217 MB build.

All existing RouterTunes features are retained. This is an Android mobile build, not a desktop x86/x64 distribution.

## Version 5.0.2 startup reliability update

- Restores saved local audio display names on an IO worker instead of querying Android document/media providers on the main thread.
- Restores the offline index asynchronously so slow or stale emulated-storage/FUSE paths cannot delay the first screen or prevent the saved FTP profile scan from starting.
- Keeps local document-provider metadata lookups, recycle-bin restoration, and previous-crash-report file access off the UI thread.
- Uses a fallback URI name immediately while saved local display names are resolved in the background.
- Preserves the existing application ID and stored app data.
- This is a startup I/O hardening update, not proof that every Android kernel-level `D (disk sleep)` condition is fixed; such a state can also originate below the app in Android storage or device I/O.

## Project details

- **Application ID:** `com.ashok.routertunes`
- **Version:** `1.0` (version code 40)
- **Minimum Android version:** Android 8.0 (API 26)
- **Compile SDK:** 36
- **UI:** Kotlin / Jetpack Compose

## License

No license has been selected for this repository yet. Until a license is added, standard copyright applies; public visibility alone does not grant permission to redistribute or modify the project.
