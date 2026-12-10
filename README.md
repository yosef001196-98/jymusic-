# JY Music 🎵

A sleek, modern, dark-mode Android music player built with **Jetpack Compose** and **Kotlin**.

## ✨ Features
- 🎧 **Device Audio Scanning**: Plays local MP3, M4A, and audio files directly from device storage.
- 🎛️ **Equalizer & Sound Effects**: Adjust Bass, Mid, and Treble (-15dB to +15dB).
- ⏱️ **Sleep Timer**: Auto-pause music after 15, 30, 45, or 60 minutes.
- ⏩ **Playback Speed Control**: 0.5x to 2.0x playback rates.
- 📝 **Lyrics**: View and edit lyrics for any track.
- 📑 **Playlists & Multi-Select**: Auto-playlists (Liked Songs, Recently Played, Most Played) and custom user playlists with batch song additions.
- 📱 **Sleek Spotify-style UI**: Pitch black AMOLED styling with vibrant neon green glow and interactive Now Playing screen.

## 🔄 In-app updates
The app checks this repo's **Releases** when it starts, and from the update button in the top bar. When a release is newer than the installed build it says what the new version is, downloads the APK itself, and hands the file to Android's installer. Nothing installs on its own: Android always shows its own screen and you tap Install.

Release tags carry the version, so the app has something honest to compare itself against:

```
v1.1+2   ->   versionName 1.1, versionCode 2
```

`versionName` and `versionCode` live in `app/build.gradle.kts`. To publish a build:

1. bump `versionCode` (and `versionName`) there,
2. tag the commit `v<versionName>+<versionCode>` and push the tag.

The **Build Android APK** workflow builds the APK and publishes the release. It refuses to publish when the tag and the Gradle version disagree, so a tag never claims a version the APK does not have.

## 📦 Download APK
To download the compiled APK:
1. Go to the **[Actions](../../actions)** tab in this repository.
2. Click on the latest workflow run ("Build Android APK").
3. Scroll down to **Artifacts** and download **`JY-Music-Debug-APK`**.
4. Install on your Android device!
