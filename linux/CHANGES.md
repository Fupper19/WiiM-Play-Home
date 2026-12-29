## Nyt i Linux 0.18.0

**Webfjernbetjening med QR-kode** giver dig adgang fra telefonens browser. Du kan vælge afspiller, søge blandt radiostationer, afspille musik fra pc’ens liste, se albumcover, justere lydstyrken og styre multirum.

1. Afslut en eventuel QR-test helt via systembakken. Installer den almindelige DEB-pakke.
2. Vælg **Webfjernbetjening** nederst i appen, og scan QR-koden med telefonen på samme private netværk.
3. Lad appen køre. **Skjul vindue** holder forbindelsen åben. **Stop webfjernbetjening** lukker den og gør koden ugyldig.

Fjernbetjeningen bruger ukrypteret HTTP på port 8321. Brug kun et betroet hjemmenetværk, og hold QR-koden privat. Appen beholder indstillingerne fra den almindelige version 0.17.1.

## Nyt i Linux 0.17.1

Når du hører radio, overtager sangens albumcover automatisk den store plads til kanallogoet på Hjem, i fuldskærm og i miniafspilleren. Logoet kommer tilbage, når der mangler et cover. Kanallisten beholder de oprindelige logoer.

- Vælg **VU · Rav** eller **VU · Nat**. LIVE måler pc’ens samlede lydudgang. DEMO viser en animation ved afspilning direkte på WiiM.
- Åbn **Multirum → Lydstyrke i hvert rum**. Du kan justere hvert rum for sig eller flytte hele gruppen med samme antal procentpoint inden for 0–100 %.
- Under **Lyd og enhedsindstillinger** kan du vælge lydstyrketrin, omdøbe højttalere og justere lydkilde, bas, diskant og balance på understøttede modeller.
- Appen søger ved opstart højst én gang i døgnet efter stabile Linux-udgaver. Du godkender selv installationen. Automatisk søgning kan slås fra i Indstillinger.

## Nyt i 0.16.7

Ved DLNA-afspilning starter næste sang i mappen automatisk. Normal stopper efter sidste sang. Gentag alle begynder forfra, og Gentag én afspiller samme sang igen. Lad appen køre, også ved afspilning på WiiM. Brug Stop i appen, hvis du vil afbryde. Når WiiM ikke oplyser varigheden, tolkes to på hinanden følgende stopmeldinger efter afspilning som afslutningen på et nummer.

## Nyt i 0.16.6

Ved DLNA-afspilning skifter Forrige og Næste mellem sangene i den valgte mappe. Undermapper springes over. Rækkefølgen bevares, når du bladrer videre i biblioteket. Hjem, miniafspilleren og fuldskærm bruger samme liste. Med Gentag alle kan du skifte fra sidste til første nummer og omvendt.

## Nyt i 0.16.5

Ved afspilning fra DLNA på pc eller WiiM viser appen titel, kunstner og cover fra musikserveren. Den prøver først nummerets billeder og derefter albummappens. Mangler billedet, kan den søge med kunstner og titel via iTunes, MusicBrainz og Cover Art Archive. Indstillingen for onlineopslag deles af DLNA og Musik på pc. Selve musikfilen og serveradressen sendes ikke til coveropslag.

## Nyt i 0.16.4

I fuldskærm (F11) findes Forrige, Afspil/Pause, Næste sang og Stop under lydgrafikken. Du bliver i fuldskærm, når du skifter nummer eller stopper. Næste sang kræver et næste nummer på listen. Ved live radio kan du stoppe afspilningen.

## Nyt i 0.16.3

Med Denne pc som lydudgang åbner Musik på pc automatisk Hjem, når du starter et nummer. Coveret vises i op til 390 pixels og fylder mere i fuldskærm. Appen bruger først coveret i musikfilen eller mappen. Mangler det, kan den sende kunstner og titel til iTunes og MusicBrainz og hente et omslag. Selve musikfilen sendes ikke. Slå funktionen fra under Musik på pc. Første gang følger indstillingen dit valg for radio.

## Nyt i 0.16.2

Albumcoveret på Hjem er øget fra 100 til 130 pixels. I fuldskærm tilpasses det skærmens størrelse op til 300 pixels. Stationslogoet og coveropslaget er uændrede.

## Nyt i 0.16.1

På Denne pc læser appen flere sangfelter fra mpv. Under afspilning af DR søger den desuden i DR's kanaldata efter det aktuelle musiknummer. Oplysninger kan være forsinkede eller utilgængelige. Der vises ikke et tilfældigt album under tale.

Appen prøver iTunes først og derefter MusicBrainz og Cover Art Archive. Kun kunstner og titel bruges til coversøgning. Hjem viser, om oplysninger mangler, eller om et opslag skal gentages. Manglende billeder gemmes ikke som faste resultater. Under Radio kan du slå “Hent sanginfo og covers via DR, iTunes og MusicBrainz” fra.

Teknisk reference for DR's dataformat og kanal-id'er: https://github.com/mikkelke/ma-dr-podcasts

## Nyt i 0.16.0

- Vælg Søjler, Spejl, Bølger eller Lysprikker på Hjem eller i fuldskærm. Appen husker valget, som også gælder miniafspilleren.
- Tryk F11 for stort stationslogo, sangoplysninger, albumcover og grafik. Esc eller F11 lukker fuldskærm. Mellemrum skifter mellem pause og afspilning.
- Sang og kunstner vises automatisk, når stationen sender oplysningerne. Appen læser også kombinerede felter som “kunstner – titel”. Dette er ikke lydgenkendelse.
- Hvis der mangler et billede, sender appen kunstner og titel til MusicBrainz og forsøger at hente et matchende omslag fra Cover Art Archive. Slå det fra under Radio → Find albumcover online via MusicBrainz. Et match kan være en anden udgivelse af samme sang. Uden match vises stationslogoet fortsat.

Pc-grafikken følger standardlydudgangen. WiiM viser en animation. Ved manglende metadata kan navn og billede mangle.

## Nyt i 0.15.0

Når du starter radio fra Radio eller Favoritter, åbner Hjem automatisk. Markér stadig en station med ét klik for at ændre logo eller gemme den. Dobbeltklik, tryk Enter i radiooversigten eller brug afspilningsknappen for at lytte.

Hjem og miniafspilleren viser et frekvensspektrum under pc-afspilning. Bas er til venstre, diskant til højre. Appen bruger parec til at læse standardudgangens samlede lyd, inklusive andre programmers lyd, og beregner søjlerne lokalt med NumPy. Ingen lyd gemmes eller sendes videre. Mikrofonen bruges ikke. Ved pause stopper målingen. WiiM og systemer uden tilgængelig lydmåling viser en animation.

## Nyt i 0.14.1

Vælg **Denne pc – højttalere / hovedtelefoner**. Når der står **Systemlyd**, følger hovedvinduet og miniafspilleren Linux Mints standardudgang, også under pause. Lydstyrke og lyd fra/til virker begge veje. Appens skyder ændrer dermed også lydstyrken for andre programmer på samme udgang. Appen læser lydniveauet hvert halve sekund. Ved forstærkning over 100 % viser teksten den faktiske værdi, mens skyderen stopper ved 100 %.

WiiM styres separat. Pc-synkronisering bruger pactl fra pulseaudio-utils med PulseAudio eller PipeWire via pipewire-pulse. Hvis systemlyden ikke er tilgængelig ved start, bruges afspillerens lokale lydstyrke. Appen prøver løbende igen.

# Home Audio Player 0.14.0

Radiooversigten viser nu 48-pixel ikoner. DR P1, P2, P3, P4, P5, P6 Beat og P8 Jazz har indbyggede logoer fra 2017. P4 Syd og P4 København bruger begge P4. Afspilleren og miniafspilleren viser samme stationslogo.

Under Radio kan du slå **Hent logoer automatisk** fra eller vælge dit eget billede med **Vælg logobillede …**. Dine egne billeder har førsteprioritet. Appen slår som standard manglende logoer op hos Radio Browser med indbyggede streamadresser og stationsnavne. Den henter billeder fra eksterne HTTPS-servere. Personlige radiolinks indgår ikke i opslagene. Katalogbilleder kan mangle, være ældre eller være uofficielle. Appen bruger et navneikon, hvis den ikke finder et billede. Automatiske billeder gemmes i station-logos/auto under appens indstillingsmappe.

## Logoer

DR, 2017. Wikimedia Commons angiver disse filer som public domain (PD-textlogo). Varemærker tilhører rettighedshaverne. Appen er uafhængig af DR.

- https://commons.wikimedia.org/wiki/File:DR_P1_2017_logo.png
- https://commons.wikimedia.org/wiki/File:DR_P2_2017_logo.png
- https://commons.wikimedia.org/wiki/File:DR_P3_2017_logo.png
- https://commons.wikimedia.org/wiki/File:DR_P4_2017_logo.png
- https://commons.wikimedia.org/wiki/File:DR_P5_2017_logo.png
- https://commons.wikimedia.org/wiki/File:DR_P6_Beat_2017_logo.png
- https://commons.wikimedia.org/wiki/File:DR_P8_2017_Jazz_logo.png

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
