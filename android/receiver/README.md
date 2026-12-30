# Home Audio Player TV 1.2

Use **AirPlay** on Home or in Settings. On the iPhone, join the same local network, open the music controls in Control Center, tap the AirPlay audio icon and select **Home Audio Player TV**. The TV displays the metadata and cover provided by the sender. The analog meters read the decoded PCM samples. Choose VU to change color.

The receiver plays 44.1 kHz stereo ALAC audio. Screen mirroring, video and synchronized AirPlay 2 groups are unsupported. Only use the receiver on your trusted home network. While the AirPlay page is open, nearby devices on that network can send audio without a PIN. Back or Stop closes the receiver. Version 1.2 updates 1.1 in place. The separate beta keeps its own preferences.

## Source and build

The Android code and integration are distributed under GPL-3.0-or-later. See the accompanying sources for all upstream copyright notices and licenses. No signing material is included.

- [UxPlay](https://github.com/FDH2/UxPlay) provides the AirPlay server. Its receiver core is built as supplied. The Android app uses NsdManager for service registration and AudioTrack for playback.
- [FFmpeg](https://ffmpeg.org/) supplies the ALAC decoder and audio utilities, configured without GPL or nonfree options.
- [libplist](https://github.com/libimobiledevice/libplist) handles property lists.
- [OpenSSL](https://www.openssl.org/) provides the library dependency of UxPlay.

All upstream revisions are pinned in deps.sh. Full sources are in the third-party folder of the source archive. See .github/workflows/android.yml for the build with JDK 17, Gradle 8.9, Android SDK 35 and Android NDK r28c. To relink, replace the relevant library in vendor/<ABI>/lib, then run bash build.sh <ABI> from android/receiver for each supported ABI. To rebuild with local archives copy them to vendor/ and skip downloading in fetch_project. From android run gradle :app:testDebugUnitTest :app:assembleDebug. A locally signed build can be installed after removing the installed app or changing the application ID.
