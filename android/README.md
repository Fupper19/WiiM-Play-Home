# Home Audio Player for Android (1.0 beta 1)

Unofficial controller for wiim devices. Independent Android implementation inspired by Home Audio Player 0.13.1 (Linux). No AirMusic or AirPlay.

The first beta includes radio (51 saved streams from the desktop catalog), local phone audio via the Android file picker, phone or WiiM radio output, discovery over SSDP and manual local IP, playback control and volume. Local phone files play on the phone only. Group creation, background playback, equalizer, and complete translations are not included yet. Actual WiiM/network playback requires device testing; stream URLs are inherited and may change. The Android UI is Danish. Use on a trusted local network: WiiM devices can present self-signed HTTPS certificates, and the per-device HTTP API connection accepts these certificates only for private IPv4 addresses. Internet radio retains standard HTTPS validation.

Build: JDK 17, Android SDK 35, Gradle 8.9, run gradle :app:assembleDebug in android/. GitHub Actions uploads the debug-signed APK for testing. Debug keys may change across builds; uninstalling the previous debug APK may be needed. No production signing key is stored in this repository.

Original WiiM Play: Scott Shumate (ShumaTech), copyright © 2024 ShumaTech, https://github.com/shumatech/wiimplay. Further development: HDUUS in collaboration with ChatGPT. GPL-3.0-or-later: https://www.gnu.org/licenses/gpl-3.0.html. This is not an official WiiM/Linkplay product.

## 1.3 Beta 2

Beta 2 uses dk.hduus.homeaudio.beta2 so Beta 1 can remain installed with its data.
Use the output selector to choose a discovered WiiM or add a private IPv4 address.
Select the leader, then Multiroom and the speaker to add. Select a member to leave or the leader to dissolve a group. Firmware support varies.
Phone media volume changes are sent to the selected player while the controller runs. Remote volume is read separately every three seconds.
Station artwork belongs to the broadcasters. Sources include picons/picons (default SVGs), Sveriges Radio, myTuner, SomaFM and station websites. Classic FM uses its current Classic Pop identity.

## 1.3 Beta 3

AirPlay discovery browses Bonjour _airplay._tcp and _raop._tcp alongside SSDP.
On the same Wi-Fi, tap the output selector and choose Find WiiM / AirPlay.
A question mark indicates a receiver whose WiiM control API has not yet been confirmed.
Tapping it attempts verification again. Discovery never starts an AirPlay stream.

## 1.3 Beta 4

Select the WiiM output, then add tracks under Music or select a track from a saved playlist.
The phone serves only the current track to the selected player over local HTTP.
Keep both on the same trusted LAN. File format support depends on the receiver.
Stop sharing with Stop or by selecting another output. The foreground playback service handles track changes.
Home offers phone EQ curves and manual controls, or WiiM firmware presets for the selected output.
