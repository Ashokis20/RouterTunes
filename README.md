# RouterTunes

RouterTunes is an Android music player for browsing and playing music stored on FTP servers, home servers, and network storage. This edition uses FTP connections configured by the user.

## Features

- Create, edit, select, and remove multiple FTP connection profiles.
- Configure a connection name, server hostname or IP address, FTP port, username, password, and music root directory.
- Scan and stream remote music through the local playback bridge.
- Offline music downloads and local music-file import.
- Album artwork and companion-file retrieval.
- Synchronized TTML lyrics support.
- Playback queue, shuffle, repeat, and playback notifications.
- Google Cast integration where supported by the device and network.

## Connection security

- Saved FTP profile passwords are encrypted locally using AES-GCM with a key held in Android Keystore.
- No router address, username, password, or music directory is preconfigured in the source.
- Standard FTP does **not** encrypt credentials or traffic in transit. Use FTP only on trusted networks. FTPS and SFTP are not implemented.
- Do not commit real router credentials, private keys, signing files, Firebase configuration, or personal network details.

## Requirements

- Android Studio with the Android Gradle Plugin configured by this project.
- JDK 17.
- Android SDK Platform 36.
- Android 8.0 (API 26) or newer.

## Build

Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

Linux or macOS:

```bash
chmod +x ./gradlew
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Add an FTP connection

1. Open RouterTunes and open Settings / Connections.
2. Choose **New connection**.
3. Enter a display name, server hostname or IP address, FTP port, username, password, and music root folder.
4. Choose **Save connection**.
5. Choose **Connect & scan** to browse the remote music library.

Connection profiles are stored locally on the device.

## Project details

- Application ID: `com.ashok.routertunes`
- Namespace: `com.ashok.routertunes`
- Version: `5.0.0` (version code 38)
- Minimum SDK: 26
- Compile SDK: 36
- Kotlin / Jetpack Compose UI

## License

No license has been selected for this repository yet. Until a license is added, standard copyright applies; public visibility alone does not grant permission to redistribute or modify the project.
