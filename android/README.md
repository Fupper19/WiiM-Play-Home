# Home Audio Player for Android 1.6.6

[All platforms](../README.md) · [Linux Mint edition](../linux/README.md)

**[Download the Android APK](https://github.com/Fupper19/WiiM-Play-Home/releases/download/android-1.6.6/Home-Audio-Player-Android-1.6.6.apk)** · [Release notes and SHA-256](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/android-1.6.6)

Play radio, local tracks and DLNA libraries on your phone, tablet, WiiM or compatible DLNA and Google Cast receivers. Connect to the same Wi-Fi and select **Output → Find devices**. You can also enter a WiiM's local IPv4 address.

- 51 built-in stations, Radio Browser search, custom streams and favorites
- Radio logos, track information, album covers, six visualizers and full-screen controls
- Automatic queue advance, repeat, shuffle and playback transfer where the receiver supports seeking
- WiiM Mini discovery, WiiM multiroom, equalizer and sleep timer
- Danish, English and German interfaces with light, dark and automatic themes

Requires Android 8.0 or later. Install over the official 1.6.5 release to keep its data. The separate 1.6.x test builds have their own settings and widgets. If you have been testing, add the widget belonging to the official app.

## Android 1.6.6

Vælg din Nest Hub som Cast-udgang, og start netradio. Appen sender titel, kunstner og cover ved start, når oplysningerne er tilgængelige. Ellers bruger den kanalnavnet og et eventuelt stationslogo.

Aktivér **Indstillinger → Cast · Opdatér ved sangskift** for løbende opdateringer. Det kræver, at **Onlinecovers og DR-info** er slået til. Der kan komme en kort pause, når streamen genindlæses. Funktionen er derfor slået fra som standard.

Installer oven i den officielle 1.6.5. Testudgaven har separate indstillinger.

### English

Choose a Cast receiver and start a radio station. Track, artist and artwork are sent when available. The station name and built-in logo serve as a fallback. For ongoing updates, enable **Settings → Cast · Refresh on song change** and keep **Online covers and DR info** enabled. This reloads the stream and can briefly interrupt playback. Automatic refresh is off by default.

Install over the official 1.6.5 app. Test versions keep separate settings.

## Android 1.6.5

### Dansk

Installer 1.6.5 oven i den officielle 1.6.2 for at beholde indstillinger og favoritter. Du kan også vælge **Indstillinger → Søg efter opdateringer** i den officielle app og godkende installationen. Testudgaverne har egne indstillinger og widgets.

- Appen åbner startskærmen, før den søger efter enheder. Google Cast indlæses, når du åbner listen over lydudgange.
- Vælg din WiiM og start en radiokanal. **Cover til WiiM Home** kan sende kanalnavn, kunstner, sangtitel og albumcover til kompatible WiiM-afspillere. Det afhænger af radiostationen og afspilleren, hvad du ser.
- Lad Android-enheden være på samme wi-fi under afspilning. For at spille direkte på WiiM kan du slå **Cover til WiiM Home** fra og vælge kanalen igen. Funktionen kræver **Onlinecovers og DR-info**.
- Under **WiiM** betyder **Cover klar**, at billedet kan hentes. **Cover hentet** betyder, at billedet er blevet hentet. **Direkte** betyder, at WiiM selv henter radiostreamen.
- Widgetten viser kanalnavnet som tekst ved siden af sangens cover, titel og kunstner, når oplysningerne er tilgængelige.

### English

The home screen opens before device discovery and Google Cast loads on demand. **Artwork for WiiM Home** uses Android to relay compatible radio streams with track information and artwork over the local network. Availability depends on the station and receiver. Keep Android on the same Wi-Fi and enable online covers. For direct playback, disable the feature and select the station again.

## New in 1.6.2

- The home screen widget displays the station name as text next to the current track’s cover, title and artist when available. It keeps playback controls available even when a station provides no cover.
- Choose **WiiM** on Home to follow the most recently active room or pin one player. View current artwork and track information, including playback started outside the app when the receiver provides metadata.
- Faster track changes, lock screen artwork and Android Auto radio browsing with favorites first. Android Auto availability depends on the device and installation source.
- **Settings → Check for updates** starts a manual check. Automatic checks are enabled by default and run at startup at most once per day following a successful check. Confirm the download and installation when prompted.

## New in 1.5

Control each room or change the volume of the whole group while preserving relative levels. View device information and choose input and volume step. Select Amber or Night analog meters. LIVE uses local playback data when available. DEMO animates the needles for remote playback. The app checks for stable Android updates at startup at most once a day, verifies the APK and asks you to confirm installation.

## New in 1.4.1

When you play local or DLNA music, compatible receivers can display the cover, title, artist and album. The app prepares a smaller JPEG and retries failed requests. Keep the phone on the same Wi-Fi so the receiver can fetch the image. WiiM cover display requires a compatible UPnP transport.

## Installation

1. Open the downloaded APK on Android and approve installation if prompted.
2. Select your output. Choose **Music → DLNA** for a network library, or choose a station under **Radio**.
3. For local audio, use the file picker or grant library access. Microphone permission is optional for the audio spectrum.
4. Tap **Exit** or dismiss the app from recent apps to stop playback. Minimize to keep listening.

Online cover search sends artist and title to Apple and optionally MusicBrainz. Disable online covers and DR information in Settings. See [radio logo credits](BETA14.md).

Use a trusted local network. The WiiM controller accepts self-signed certificates on private IPv4 addresses. AirPlay discovery helps identify receivers. The app does not transmit AirPlay audio.

## Build and release history

Use JDK 17, Android SDK 35 and Gradle 8.9. Run `gradle :app:testDebugUnitTest :app:assembleRelease` in `android/`. The Android-unsigned artifact is the unsigned release build. The separate debug APK is for testing only. Use the signed APK from the release for installation. The private key stays outside the repository.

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

## 1.3 Beta 5

The last selected WiiM is checked again on launch. UUID matching allows a changed IP on discovery.
Choosing phone playback clears that preference. An active playback service takes priority.
Home shows station metadata supplied by Media3 or WiiM, favorite stations, file seeking,
a queue shortcut and room controls. Select the group leader to open Rooms. The group slider sets
all reachable members to the same percentage. A separate volume slider controls each member.
Sleep timer offers 15, 30, 45, 60 and 90 minutes. A WiiM timer runs on that device.
Music library requests audio access on first use and reads Android MediaStore on subsequent starts.
The system file picker remains available without broad audio access. Use arrows to reorder the queue.
Update checks query public GitHub release metadata on launch at most once per day after a successful check.
The user chooses whether to open the release. No APK is installed automatically.
Beta 5 uses its own Android application ID and debug signature. Beta 4 can stay installed.

### Device checks still needed

1. Reopen after changing WiiM address, then choose phone and reopen again.
2. Compare radio artist/title on an ICY stream and a station without metadata.
3. Grant and deny library access. Reorder tracks around the playing item and seek on phone and WiiM.
4. Test room and group sliders at low volume. Verify sleep while the screen is locked.
5. Check favorites and the manual update action in Danish, English and German.

## 1.3 Beta 6

Radio → Radio Browser searches the public directory by station, genre and country.
Search terms go to Radio Browser only when a search is submitted. The app can try alternate
directory servers. Use + Add station to enter a direct HTTP(S) audio URL from a trusted source.
Custom stations are stored locally. Tap the heart to show a station on Home, or × to remove it.
A name collision adds a number. An existing stream URL reuses the existing station.
Now Playing shows ICY or device metadata where available. Radio Browser bitrate is a directory
value, labeled separately when the decoder or WiiM supplies no bitrate. Stream formats, availability
and metadata depend on the station, playback device and network. Beta 6 installs separately.

## 1.3 Beta 7

Choose a WiiM and use the gear under Now Playing or beside any room in Rooms.
The input label follows getPlayerStatus mode, independently of AirPlay discovery.
The last selected player is checked on startup and retried on connectivity failures
while the controller is visible. A new IP requires a matching device UUID.
Phone selection cancels reconnection. File streams may need restarting after an IP change.

Rooms uses the leader's current member list and SlaveVolume command, with direct
player control as fallback. Group volume sets the same percentage on reachable
members. Rename sends setDeviceName and checks getStatusEx. A firmware that
rejects this command may require WiiM Home for renaming.

Tone controls require the stereo Eq10HP plugin for the current input. Bass changes
31/63/125 Hz and treble changes 4/8/16 kHz by up to 6 dB per adjustment,
clamped to ±12 dB per band. Saving a tone change activates graphic EQ.
Channel balance is detected independently. Writes are checked by reading back.
Device compatibility and actual audio output still require hardware testing.

## 1.3 Beta 8

Tap the cover or the expand button in Now Playing for fullscreen. Tap again, close or use
Android Back to return. Tablets with at least 600 dp of available and smallest width use a
side menu. Wider players place controls alongside artwork.

Settings → Colors offers six fixed accents or an automatic accent sampled from embedded
album art and bundled radio logos. Neutral images fall back to mint. Artwork is loaded
off the UI thread and the accent is adjusted for light and dark themes.

Settings → Spectrum defaults to decorative animation. Follow phone audio is opt-in and
uses Android Visualizer only on a positive audio session ID from this app's local player.
Android requires RECORD_AUDIO for this API. No microphone capture, storage or upload is used.
The display falls back to animation for WiiM, permission denial or unsupported devices.
The spectrum can also be disabled. Beta 8 installs separately from Beta 7.

CI runs JVM tests for color selection, sizing and FFT bars, plus Robolectric phone/tablet
screen tests. Hardware rendering, audio effects and tablet ergonomics still need device tests.

## 1.3 Beta 9

Open Output and leave the list open while WiiM devices are verified. Results update in
place, including when unrelated AirPlay services answer first. Tap Find WiiM / AirPlay
to repeat discovery. SSDP requests are repeated on Wi-Fi. Bonjour includes LinkPlay.
The app tries getStatusEx and getStatus on compatible HTTP/HTTPS endpoints. Only private
IPv4 addresses advertised by devices, manually entered, or previously selected are checked.
Choosing phone playback still disables auto-selection. A previously selected WiiM address
is retained within Beta 9 so it can be checked even if multicast is unavailable.
Beta 9 is separate from Beta 8. On first use you can enter your speaker IP from WiiM Home.
