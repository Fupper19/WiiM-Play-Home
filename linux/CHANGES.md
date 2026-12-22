# Changes from upstream WiiM Play 0.2

Original developer: Scott Shumate (ShumaTech). Copyright (C) 2024 ShumaTech.
Upstream: https://github.com/shumatech/wiimplay
Further development: HDUUS in collaboration with ChatGPT.
License: GNU GPL version 3 or later (see LICENSE).

## 0.13.1

- Introduce the independent Home Audio Player logo and display name, with the subtitle “unofficial controller for wiim devices”.
- Replace old logo assets, including legacy Go resources; link original screenshots upstream. Keep package, settings path and GitHub release endpoint unchanged.

## 0.13.0

- Local playlists, native file/folder drop (optional tkdnd), embedded/folder artwork.
- Focused media-key shortcuts, German/Swedish core translations with English fallback, dark accent themes.
- JSON radio favorites backup and merge, opt-in GitHub release check and DEB download.

## 0.12.1
- Widen sidebar from 192 to 240 px and double main station artwork from 164 to 328 px per side.
- Enlarge main album-art area and adapt playback controls to narrower windows; keep mini player unchanged.

## 0.12.0
- Add Danish/English interface selection, persisted in settings and applied on restart.
- Translate navigation, controls, mini player, tray menu, radio country filters, categories and status messages. Keep station names and user metadata unchanged.
- Add GUI regression test for language persistence, translated filters, PC output and mini player.

## 0.11.0 — 2026-12-20
- Add optional local PC audio output using mpv and its private Unix IPC socket, without WiiM hardware or publishing local files.
- Support local playlists, direct radio and DLNA URLs, volume, mute, pause, seek, track navigation, mini player and automatic continuation on successful mpv exit.
- Persist selected output and PC volume independently. Keep WiiM discovery and existing playback path; no synchronized PC/WiiM playback.
- Add simulated GUI and backend tests; physical sound output and actual mpv executable not available for verification.

## 0.10.2 — 2026-12-20
- Default to continuous local playback from selected track and double-click; retain single-track mode.
- Preserve last useful timing, read optional file duration, poll more frequently during local playback, and handle missing URI/time fields and confirmed stop transitions. Explicit stop disables auto-advance. Unknown-duration external stops may be indistinguishable from natural ends.
- Add ten simulated regression tests, no hardware verification.

## 0.10.1 — 2026-12-20
- Fix local next/previous using an app-managed queue and direct audio URLs, including single-track selection and mini player.
- Add local navigation buttons and conservative automatic continuation near the reported track end; no hardware verification.

## 0.10.0 — 2026-12-20
- Add local audio file and recursive folder selection, single-track and device-managed M3U playlist playback.
- Serve selected files on a route-specific temporary HTTP server with random URLs, HEAD and byte-range support; no directory browsing. Shut down server when app exits.
- Add local file server and GUI regression tests. Physical playback and codec compatibility remain unverified.

## 0.9.0 — 2026-12-20
- Add 32 international stations (51 total), country filtering and country-aware text search.
- Integrate international stations with playback, active markers, artwork lookup/import, favorites, mini player and history. Preserve original Danish indexes and settings.
- Add unit and GUI tests for catalog, filters, simulated playback and favorites. No live hardware or stream verification.

## 0.8.0 — 2026-12-20
- Add selected-room and whole-group absolute volume controls, fixed-volume protection and saved group shortcuts.
- Add on-demand radio catalog artwork lookup and local artwork import; show radio metadata artwork when available.
- Add optional GTK3 XEmbed status icon helper with tray commands and safe fallback.
- Add graphical EQ editor with local profiles, firmware-dependent write and read-back verification.
- Add external Spotify/Tidal/Qobuz shortcuts (not native streaming clients), automatic rediscovery, audio quality metadata, local playback history and personal dashboard.
- Preserve original Go source, license, 19 stations, mini player and visualizer. No app updater or alarms.

## 0.7.0 — 2026-12-20
- Add compact always-on-top optional desktop player with shared transport, volume, current artwork, status and animated playback bars.
- Restore full window without interrupting playback; remember mini position and pin setting.
- Add mini player GUI regression tests using simulated device responses.

## 0.6.0 — 2026-12-20
- Add animated mint playback bars and pulsing artwork border driven by device transport state, not measured audio.
- Mark active known radio station on dashboard and radio list; clear indicators on pause, stop or connection failure.
- Add group playback indicators based on selected leader status and confirmed membership; periodically refresh membership.
- Add GUI regression tests with simulated playback, grouping and network failure.

## 0.5.0 — 2026-12-20
- Add native WiiM multiroom grouping UI with membership verification, multiple member selection, individual removal, disband and manual refresh.
- Support UUID-based router join and legacy Linkplay join fallback; do not report success on command acknowledgment alone.
- Add simulated multiroom protocol and GUI tests. No physical synchronized playback tested.

## 0.4.2 — 2026-12-20
- Search multiple SSDP targets on active IPv4 interfaces; verify generic renderer names using device API.
- Add bounded private-LAN fallback discovery, extended search button, HTTP/HTTPS protocol detection and manual IP UPnP discovery.
- Add local station-name artwork for all 19 radio stations, shown in list and player; identify known streams from metadata/UPnP URI.
- Add simulated Mini discovery and radio GUI regression tests. No physical WiiM tested.

## 0.4.1 — 2026-12-20
- Fix volume slider updates being overwritten by stale status polling; serialize outgoing volume changes.
- Add +/- buttons, keyboard and wheel support, and UPnP fallback for discovered devices.
- Show fixed-volume warning without changing device output configuration.
- Add GUI regression tests with mocked device I/O.

## 0.4.0 — 2026-12-20
- Dark mint dashboard with sidebar navigation, quick radio playback, device connection status and user-supplied logo.
- Personal radio favorites and hardware presets share a dedicated Favorites page.
- Preserves existing configuration, radio catalog, upstream source and license.

## 0.3.2 — 2026-12-20
- Bundled 19 Danish internet radio stations, searchable by name or genre.
- Separate permanent catalog and personal favorites; one-click favorite saving, playback by double-click or button.
- Existing settings and upstream credits retained.

## 0.3.1 — 2026-12-20
- Added explicit upstream and contributor credits in the Python frontend footer, About dialog, original Go About dialog and documentation.
- Installer retains license and change notes and checks the same Python interpreter as the launcher.
- Playback and network functionality unchanged from 0.3.

## 0.3 — 2026-12-20
- Added independent Danish Python/Tk frontend using local WiiM HTTP API and UPnP/DLNA, tests and Linux installer.
- Modified wiimdev/wiim.go in the retained Go source.
