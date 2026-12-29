# Home Audio Player for Linux

![Home Audio Player logo](home/wiim_logo.png)

*unofficial controller for wiim devices*

**Version 0.18.0 · Unofficial desktop music controller · GPL-3.0-or-later**

## QR remote control

Open **Webfjernbetjening** in the Linux app and scan the QR code with a phone on the same trusted home network. Choose a player, browse radio stations or tracks already added on your PC, view artwork, change volume and manage rooms. Keep the desktop app running. Stop the remote to invalidate the QR code. The connection uses unencrypted HTTP on port 8321. Keep the code private and do not forward this port.

Quit the separate QR test app before starting this update. The regular app keeps your existing Linux settings.

While you listen to radio, the current track’s album cover takes the place of the station logo on Home, in fullscreen and in the mini player. The logo returns when artwork is unavailable. Adjust individual rooms or move their volumes together. Choose a volume step per device, rename a speaker and adjust supported inputs and tone controls. Startup checks for stable Linux releases run at most once a day. You confirm installation.

DLNA playback now continues through the selected folder. Keep the controller running. Use Stop in the app to cancel automatic advance.
DLNA Previous and Next follow the selected folder in server order, skipping subfolders. The same list works in Home, fullscreen and the mini player.
DLNA playback displays track or folder art from the server. DLNA and PC music share a switch for online artwork searches using artist and title.
Fullscreen (F11) now includes Previous, Play/Pause, Next track and Stop below the visualization.
Local PC playback opens Home with larger covers. Disable optional online artist and title searches for missing covers on the PC music page.
Choose Bars, Mirror, Waves, Dots, VU Amber or VU Night. F11 opens fullscreen and Esc closes it. Radio metadata supplies artist and title when available. Missing artwork can be looked up by artist and title using iTunes, MusicBrainz and Cover Art Archive. PC playback also checks DR channel metadata for the current song. Disable online lookup under Radio.
Radio playback opens Home. The spectrum uses the local desktop output monitor during PC playback, including sounds from other apps. No sound is stored or transmitted. WiiM uses a decorative animation.
In PC mode, volume and mute follow the default desktop output in both directions via pactl. This affects other applications using that output. WiiM volume remains independent.
Radio includes seven DR logos (2017). Automatic lookup sends built-in station URLs and names to Radio Browser and downloads available images from third-party HTTPS hosts. Disable it on the Radio page. Custom logos take priority. See [credits](CHANGES.md).
Control WiiM devices and listen to your music on Linux Mint. An independent community project, not the official WiiM Home app.

[Dansk vejledning](README-DANSK.md) · [Changes](CHANGES.md) · [License](LICENSE) · [Original project](https://github.com/shumatech/wiimplay)

![Home Audio Player 0.16.0 dashboard](docs/screenshots/home-da.png)

*The radio screenshot shows 0.14.0. The dashboard shows 0.16.0. Remaining screenshots show the actual version 0.13.1 interface with simulated playback, not live audio or a verified hardware connection.*

## Download and installation

Download [Home Audio Player 0.18.0 for Linux Mint](https://github.com/Fupper19/WiiM-Play-Home/releases/download/v0.18.0/wiimplay-home_0.18.0-1_all.deb). On Linux Mint, close the previous version, double-click `wiimplay-home_0.18.0-1_all.deb` and select Install. Open **Home Audio Player (DEB)** from the application menu. Alternatively, in the download directory:

```bash
sudo apt install ./wiimplay-home_0.18.0-1_all.deb
```

The package contains architecture-independent Python code; dependencies must be available for your distribution and architecture. The main dependencies are Python 3.10+, Tk, Pillow, Mutagen, mpv, iproute2, pulseaudio-utils, NumPy and CA certificates. GTK3/PyGObject and tkdnd are optional for the tray and drag-and-drop. Linux Mint with X11 is the intended environment. Settings and favorites are stored per user. If you also installed the old user-local version, choose the DEB launcher.

## Features

- Automatic WiiM discovery, manual IP connection and reconnection; WiiM Mini and other models via supported local APIs.
- Radio: 51 built-in Danish and international stations, country filters, search, favorites and JSON backup/restore.
- Local music files and folders, drag-and-drop, named playlists, next/previous and automatic continuation; embedded or folder artwork.
- Optional PC audio output using mpv; WiiM hardware is not required for this mode.
- WiiM multiroom grouping and individual/group volume controls; PC audio is not part of synchronized WiiM groups.
- Dark interface, three accent themes, mini player, optional tray, animated playback indicator and firmware-dependent equalizer.
- Danish, English, German and Swedish; secondary German/Swedish text falls back to English.
- DLNA browsing, audio format metadata and external Spotify/Tidal/Qobuz shortcuts (not integrated streaming clients).
- Manual GitHub release check: opens the matching DEB download, with no unattended installation.

## Quick start

1. Select a WiiM device from the output selector (same local network) or select **This PC**. If discovery fails, try manual IP entry in Settings.
2. Open **Radio** to choose a station, or **Music on PC** to add files or folders and start a playlist. Keep the PC and app running while serving local files to WiiM.
3. Open **Multiroom** to group compatible WiiM devices. Select the group leader before playing music. Individual device controls depend on firmware.
4. Open **Mini player** or press Ctrl+M for a compact window. Media keys work when the app has focus and the desktop forwards them; Ctrl+Left/Right also changes tracks.
5. Choose the language and accent theme under Settings, then restart the app. Use **Check for updates** to check the latest stable GitHub release.

## Screenshots

| Radio | Local music |
| --- | --- |
| ![Radio](docs/screenshots/radio-da.png) | ![Local music](docs/screenshots/local-da.png) |
| **Settings** | **Mini player** |
| ![Settings](docs/screenshots/settings-da.png) | ![Mini player](docs/screenshots/mini-da.png) |

## Source and testing

The active frontend is `home/wiimhome.py`, with supporting Python modules in `home/`. The original Go/GTK project is retained in the repository. See [original README and history](docs/README-original-and-history.md) for its documentation (its features do not necessarily apply to the Python frontend).

Run the Python frontend directly after installing dependencies, or use `bash install.sh` for a user-local installation. From the project root:

```bash
cd home
python3 -m unittest test_home test_multiroom test_mini_radio test_pro test_world_radio test_local_music test_pc_player test_extras
```

The screenshots were captured from the running Tk app using simulated playback. Physical WiiM, actual audio output, live radio URLs, desktop-specific tray/drag-and-drop and end-to-end GitHub updates have not been independently verified here. Codec, device and firmware support can vary. Please report your Linux version, app version, device model and firmware when reporting problems; do not include passwords or private network details.

## Credits and license

Original WiiM Play 0.2: Scott Shumate (ShumaTech), Copyright (C) 2024 ShumaTech. [Original repository](https://github.com/shumatech/wiimplay).

Further development: **HDUUS in collaboration with ChatGPT**. See [CHANGES.md](CHANGES.md) for modifications. Distributed under [GNU GPL v3 or later](LICENSE). WiiM and other third-party marks and artwork belong to their respective owners; the GPL does not grant rights to third-party branding. The former official-style WiiM logo has been replaced with an independent app logo. The repository and package identifiers are retained for compatibility. Third-party marks remain protected. No affiliation with or endorsement by WiiM/Linkplay is implied.
