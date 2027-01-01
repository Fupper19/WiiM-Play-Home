# Home Audio Player

Choose the edition for your device.

| Platform | Version | Download and documentation |
| --- | --- | --- |
| [Android](android/) | 1.6.6 | **[Download the Android APK](https://github.com/Fupper19/WiiM-Play-Home/releases/download/android-1.6.6/Home-Audio-Player-Android-1.6.6.apk)** · [Installation](android/README.md) |
| [Apple TV](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/tvos-1.6) | 1.6 | **[Download the unsigned tvOS IPA](https://github.com/Fupper19/WiiM-Play-Home/releases/download/tvos-1.6/Home-Audio-Player-tvOS-1.6-unsigned.ipa)** · [Installation (DA/EN)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/tvos-1.6) · [tvOS source code](https://github.com/Fupper19/WiiM-Play-Home/tree/tvos-1.6/tvos) |
| [Google TV](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/google-tv-1.3.2) | 1.3.2 | **[Download the Google TV APK](https://github.com/Fupper19/WiiM-Play-Home/releases/download/google-tv-1.3.2/Home-Audio-Player-Google-TV-1.3.2.apk)** · [TV source code](https://github.com/Fupper19/WiiM-Play-Home/tree/google-tv-1.3.2/android) |
| [Linux Mint](linux/) | 0.18.0 | **[Download the Linux DEB](https://github.com/Fupper19/WiiM-Play-Home/releases/download/v0.18.0/wiimplay-home_0.18.0-1_all.deb)** · [Dansk vejledning](linux/README-DANSK.md) · [Changes](linux/CHANGES.md) |

[Nyt i Android 1.6.6](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.6.6) · [Nyt i Linux 0.18.0](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.18.0) · [Nyt i Google TV 1.3.2](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/google-tv-1.3.2)

### Apple TV 1.6 · tvOS 17 eller nyere

Testet af HDUUS på Apple TV med tvOS 18.6 via Sideloadly. Samme IPA som den testede 1.6 Beta, uden ny kompilering. [Dansk og engelsk installationsvejledning](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/tvos-1.6).

Installer med Sideloadly eller KodiTVBox. **KodiTVBox koster penge.** Kontrollér tvOS-kompatibilitet og understøttelse af egne IPA-filer før køb. IPA-filen er gratis og kræver signering. Ingen automatisk appopdatering.

### Google TV, Android og Linux

**Google TV 1.3.2** fixes AirPlay discovery on iPhone. Open **AirPlay** on the TV and select **Home Audio Player TV** in the iPhone audio controls. The app registers both services via Bonjour with Android DNS-SD as a fallback. Use **Settings → Check for updates** to update 1.3.1, or confirm the installation when prompted at startup. Automatic checks run up to once a day.

**Google TV 1.2** introduced AirPlay audio from iPhone with track information, cover art and analog VU meters. Open **AirPlay** on the TV and select **Home Audio Player TV** in the iPhone’s audio controls. [Setup and source credits](https://github.com/Fupper19/WiiM-Play-Home/blob/google-tv-1.2/android/receiver/README.md).

**Android 1.6.6** updates the official 1.6.5 app in place. Google Cast now receives radio track details and artwork when available. Optional refresh on song changes may briefly interrupt playback. It starts device discovery after the home screen appears. Compatible WiiM players can receive the radio station, song and artwork from Android. Keep Android on the same Wi-Fi during playback or turn off **Artwork for WiiM Home** for direct streaming. The widget shows the station name alongside album art, title and artist when available. Choose **WiiM** to follow the active room or select a specific player. The app checks for stable Android updates at launch up to once a day. You confirm installation. Test editions keep separate settings and widgets. **Linux 0.18.0** upgrades the existing DEB installation. Open **Webfjernbetjening** to control music from a phone via QR code. Quit the separate QR test app first.

## Download counters / Downloadtællere

| File / Fil | Downloads |
| --- | --- |
| Apple TV 1.6 (IPA) | [![Apple TV IPA downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/tvos-1.6/Home-Audio-Player-tvOS-1.6-unsigned.ipa?label=tvOS%20IPA&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/tvos-1.6) |
| Google TV 1.3.2 (APK) | [![Google TV APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/google-tv-1.3.2/Home-Audio-Player-Google-TV-1.3.2.apk?label=TV%20APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/google-tv-1.3.2) |
| Google TV 1.2 (APK) | [![Google TV APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/google-tv-1.2/Home-Audio-Player-Google-TV-1.2.apk?label=TV%20APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/google-tv-1.2) |
| Google TV 1.1 (APK) | [![Google TV APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/google-tv-1.1/Home-Audio-Player-Google-TV-1.1.apk?label=TV%20APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/google-tv-1.1) |
| Linux Mint 0.18.0 (DEB) | [![Linux DEB downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.18.0/wiimplay-home_0.18.0-1_all.deb?label=DEB&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.18.0) |
| Linux 0.18.0 (complete ZIP) | [![Linux ZIP downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.18.0/Home-Audio-Player-0.18.0-GitHub.zip?label=ZIP&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.18.0) |
| Linux Mint 0.17.1 (DEB) | [![Linux DEB downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.17.1/wiimplay-home_0.17.1-1_all.deb?label=DEB&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.17.1) |
| Linux 0.17.1 (complete ZIP) | [![Linux ZIP downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.17.1/Home-Audio-Player-0.17.1-GitHub.zip?label=ZIP&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.17.1) |
| Android 1.6.6 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.6.6/Home-Audio-Player-Android-1.6.6.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.6.6) |
| Android 1.6.5 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.6.5/Home-Audio-Player-Android-1.6.5.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.6.5) |
| Android 1.6.2 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.6.2/Home-Audio-Player-Android-1.6.2.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.6.2) |
| Android 1.5 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.5/Home-Audio-Player-Android-1.5.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.5) |
| Google TV 1.0 (APK) | [![Google TV APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/google-tv-1.0/Home-Audio-Player-Google-TV-1.0.apk?label=TV%20APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/google-tv-1.0) |
| Linux Mint 0.16.7 (DEB) | [![Linux DEB downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.16.7/wiimplay-home_0.16.7-1_all.deb?label=DEB&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.16.7) |
| Linux 0.16.7 (complete ZIP) | [![Linux ZIP downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.16.7/Home-Audio-Player-0.16.7-GitHub.zip?label=ZIP&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.16.7) |
| Linux Mint 0.16.6 (DEB) | [![Linux DEB downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.16.6/wiimplay-home_0.16.6-1_all.deb?label=DEB&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.16.6) |
| Linux 0.16.6 (complete ZIP) | [![Linux ZIP downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.16.6/Home-Audio-Player-0.16.6-GitHub.zip?label=ZIP&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.16.6) |
| Linux Mint 0.13.1 (DEB) | [![Linux DEB downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.13.1/wiimplay-home_0.13.1-1_all.deb?label=DEB&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.13.1) |
| Linux 0.13.1 (complete ZIP) | [![Linux ZIP downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/v0.13.1/Home-Audio-Player-0.13.1-GitHub.zip?label=ZIP&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.13.1) |
| Android 1.4.1 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.4.1/Home-Audio-Player-Android-1.4.1.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.4.1) |
| Android 1.4 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.4/Home-Audio-Player-Android-1.4.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.4) |
| Android 1.3 (APK) | [![Android APK downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/android-1.3-beta9/Home-Audio-Player-Android-1.3-beta9.apk?label=APK&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.3-beta9) |
| All release assets / Alle releasefiler | [![All release downloads](https://img.shields.io/github/downloads/Fupper19/WiiM-Play-Home/total?label=Total&color=2e9f80)](https://github.com/Fupper19/WiiM-Play-Home/releases) |

Counters use GitHub release asset download counts via Shields.io and may be cached. Total includes older releases, checksums and other assets; counts are not unique users or installations.

## Credits

Original WiiM Play: Scott Shumate (ShumaTech), copyright © 2024 ShumaTech. [Upstream](https://github.com/shumatech/wiimplay).
Further development: HDUUS in collaboration with ChatGPT.
License: GNU GPL v3 or later. This project is independent and not affiliated with WiiM/Linkplay.
