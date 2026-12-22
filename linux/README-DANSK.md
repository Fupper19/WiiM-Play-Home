# Home Audio Player 0.13.1 (uofficiel Linux-udgave)


[English README](README.md) · [Udgivelser](https://github.com/Fupper19/WiiM-Play-Home/releases) · [Licens](LICENSE)

![Hovedvindue i 0.13.1](docs/screenshots/home-da.png)

*Skærmbillede fra den faktiske app med simuleret afspilning.*

## Anbefalet installation med DEB

Download `wiimplay-home_0.13.1-1_all.deb` fra Releases eller mappen [packages](packages/). Luk den gamle app, dobbeltklik på DEB-filen og vælg Installer pakke. Start **Home Audio Player (DEB)** fra Mint-menuen. Alternativt kan du køre `sudo apt install ./wiimplay-home_0.13.1-1_all.deb` fra downloadmappen. Python, Tk, Pillow, Mutagen og mpv installeres som afhængigheder; proceslinjeikon og træk og slip kræver valgfrie pakker.

Vælg en WiiM-enhed eller Denne pc øverst, og vælg derefter Radio eller Musik på pc. Under Indstillinger kan du vælge sprog, farvetema og søge efter opdateringer. Se [udgivelsesvejledningen](GITHUB-UDGIVELSE.md) for GitHub.

[Radio](docs/screenshots/radio-da.png) · [Musik på pc](docs/screenshots/local-da.png) · [Indstillinger](docs/screenshots/settings-da.png) · [Miniafspiller](docs/screenshots/mini-da.png)

38 automatiske tests er bestået ved udgivelsesklargøring. Fysisk WiiM-afprøvning, live radio, faktisk lyd og skrivebordsspecifikke funktioner er ikke uafhængigt verificeret her. Det tidligere WiiM-logo er erstattet af appens eget logo. Tredjepartsmærker kan stadig være beskyttet.

## Nyt i 0.13.1

- Nyt selvstændigt logo og visningsnavn Home Audio Player. Pakkenavn, indstillinger og GitHub-repository er uændrede.

## Nyt i 0.13.0

- **Musik på pc:** Træk musikfiler eller hele mapper ind i musiklisten (kræver `tkdnd` og understøttet X11-skrivebord). Under Mine afspilningslister kan den aktuelle liste gemmes, åbnes og slettes. Filerne kopieres ikke.
- **Albumcover:** Indlejrede covers og billeder i musikfilens egen mappe (fx `cover.jpg`, `folder.png`) vises automatisk i både hoved- og miniafspiller.
- **Musiktaster:** Afspil/pause, stop, næste, forrige og lydstyrke via XF86-taster, når appen har fokus og skrivebordet videresender tasterne. Ctrl+venstre/højre er alternative genveje til nummerskift. Global medietastintegration er ikke inkluderet.
- **Sprog:** Dansk, engelsk samt tysk og svensk (centrale menuer og knapper; sekundære tekster falder tilbage til engelsk). Genstart appen efter sprogskift.
- **Favoritter:** Eksportér og importér egne radiolinks som JSON under Favoritter → Mine radiolinks. Import fletter og fjerner dubletter efter URL.
- **Tema:** Indstillinger → Farvetema. Vælg mintgrøn, blå eller lilla; mørk baggrund bevares. Genstart for at anvende.
- **Opdatering:** Indstillinger → Søg efter opdateringer. Læser seneste stabile GitHub-release fra `Fupper19/WiiM-Play-Home`. Kun en nyere DEB med forventet navn accepteres. Efter godkendelse åbnes download i browseren; installér med Linux Mints pakkeinstallationsprogram. Funktionen kræver, at repository og release er offentliggjort. Ingen automatisk installation eller firmwareopdatering.


Denne pakke indeholder det oprindelige GPLv3-eller-nyere-projekt WiiM Play 0.2 af Scott Shumate (ShumaTech), med enkelte fejlrettelser i Go-koden, og en ny selvstændig dansk/engelsk Python/Tk-brugerflade. Den nye brugerflade bruger WiiM-enhedens lokale HTTP API og UPnP/DLNA. Den erstatter ikke den officielle WiiM Home-app, og der er ingen tilknytning til WiiM/Linkplay.

## Installation på Linux Mint
Udpak arkivet, åbn en terminal i den udpakkede mappe og kør:

```bash
bash install.sh
```

Installationsscriptet installerer kun manglende Python/Tk/Pillow-afhængigheder med apt og kopierer appen til din hjemmemappe. Find **Home Audio Player** i Mint-menuen. Den oprindelige Go-app bliver ikke overskrevet. Du kan også starte direkte med `python3 home/wiimhome.py`, hvis afhængighederne er installeret.

## Nyt i 0.12.1 – Større stationslogo og menu
Venstremenuen er 240 pixels bred, og hovedafspillerens stationslogo er 328 × 328 pixels (dobbelt bredde og højde). Albumcoverets visningsområde er også større; miniafspilleren er uændret. Ved smalle vinduer flyttes afspilningsknapperne under billedet.

## Nyt i 0.12.0 – Sprogvalg
Åbn **Indstillinger → Sprog / Language**, vælg Dansk eller English, og tryk Anvend sprog. Luk og åbn programmet igen. Valget gemmes lokalt; pc-afspilning stopper ved lukning. Stationernes navne, musikmetadata, tekniske svar og brugergemte navne oversættes ikke.

## Nyt i 0.11.0 – Afspil på denne pc
Vælg **Denne pc – højttalere / hovedtelefoner** i enhedsmenuen øverst. Musikfiler, direkte radiostreams og DLNA-links afspilles via mpv på Linux-systemets standardlydudgang. Du kan vælge højttalere/hovedtelefoner i Linux Mints lydindstillinger. Pc-tilstanden kræver ikke en WiiM eller en lokal musikserver. Næste/forrige, automatisk næste nummer, pause, stop, lydstyrke og miniafspiller fungerer i pc-tilstand. Multirum, WiiM-EQ og hardware-presets kræver fortsat en WiiM. Ved skift fra WiiM til pc kan eksisterende WiiM-afspilning fortsætte separat; skift tilbage til en WiiM stopper pc-afspilleren. Skift flytter ikke automatisk et igangværende nummer. mpv installeres som afhængighed. Lokale lydfiler og afspilning via rigtig lydenhed er ikke afprøvet i testmiljøet; testene simulerer mpv og WiiM.

## Brug
- Tilslut computer og WiiM til samme lokale netværk. Vælg enhed øverst. Hvis automatisk søgning ikke virker, brug Tilføj IP (find IP-adressen i den officielle app eller routeren).
- Hjem (afspiller): status, titel, kunstner, albumcover hvis enheden leverer det, lydstyrke, mute, transport, spoling og gentagelse/blanding.
- DLNA (musikbibliotek): find en DLNA-server (f.eks. NAS eller ReadyMedia/minidlna); dobbeltklik på mapper og musiknumre. Musikfilen sendes direkte til WiiM som en URL, ikke gennem computeren. Enkeltvis afspilning; automatisk kø fra biblioteket er ikke implementeret.
- Radio: 51 faste stationer (19 danske og 32 udenlandske), landefilter, søgning, dobbeltklik eller afspilningsknap, samt egne radiolinks. Faste stationer kan kopieres til egne favoritter, men ikke slettes fra kataloget. Dine eksisterende favoritter bevares. Stationerne afspilles på den valgte WiiM; de er ikke installeret som hardware-presets. Radio kræver internet. Streamadresser kan ændre sig. Almindelige hjemmesidelinks fungerer ikke som musikstreams.
- Favoritter: egne radiolinks og afspil de første 12 presets, som er oprettet på WiiM i den officielle app. Navne og redigering af presets er ikke implementeret.
- Lyd: læs model/firmware, skift understøttet lydkilde og EQ-forvalg. Ikke alle modeller har samme funktioner.

## Nyt i 0.10.2 – Automatisk næste nummer
- Dobbeltklik og **Afspil fra valgt** starter nu hele resten af listen. Brug **Kun valgt nummer** til enkelt afspilning.
- Appen aflæser WiiM-status oftere under lokal musik og bevarer sidst kendte afspilningsposition og længde, også når WiiM nulstiller dem ved stop.
- Længden kan desuden læses fra filens metadata via python3-mutagen (valgfri installationsafhængighed). Hvis længden helt mangler, bruges to på hinanden følgende stopstatusser efter bekræftet afspilning. I dette tilfælde kan et eksternt stop ikke altid skelnes fra et naturligt nummerstop; brug Stop i appen for at afbryde køen.
- Manuel Stop, pause, skift til anden kendt kilde og sidste nummer i normaltilstand er dækket af simulerede tests. Ingen fysisk WiiM-test.

## Nyt i 0.10.1 – Næste og forrige ved lokal musik
- Appen holder selv styr på den lokale kø og sender hvert nummer direkte til WiiM, i stedet for at forvente at WiiM understøtter næste/forrige for en ekstern URL.
- Næste og forrige virker fra Hjem, Musik på pc og miniafspilleren. Også efter Afspil valgt nummer kan du skifte manuelt til andre numre i den valgte liste.
- Afspil liste fra valgt forsøger at fortsætte automatisk, når WiiM rapporterer stop efter en position tæt på nummerets slutning. Afhænger af firmware og rapporteret tid/status; fysisk afprøvning mangler. Stop i appen afbryder automatisk fortsættelse. Køen er et øjebliksbillede af filerne ved start.

## Nyt i 0.10.0 – Musik på pc (historik)
- Vælg **Musik på pc** i venstre menu. Tilføj enkelte musikfiler eller en mappe (inklusive undermapper). Vælg et nummer, og tryk Afspil valgt nummer, eller vælg Afspil liste fra valgt for automatisk afspilning af listen (i 0.10.0 via M3U). Listen er midlertidig og gemmes ikke efter genstart.
- Understøttede filendelser i browseren: MP3, FLAC, WAV, M4A, AAC, OGG, OPUS, AIFF og WMA. Selve afkodningen afhænger af WiiM-modellen, firmware og filens codec; der er ingen konvertering.
- En lille HTTP-server starter først ved lokal afspilning, på den pc-netværksadresse som ruten til WiiM bruger, med en automatisk valgt TCP-port. Den deler kun de valgte musikfiler og afspilningslisten via tilfældige, svært gættelige links. Ingen mappeoversigt eller adgang til andre filer. Nye lokale afspilninger erstatter de gamle links. Lukning af appen stopper serveren. Brug kun på et betroet lokalt netværk, og del ikke linkene.
- Pc og WiiM skal kunne nå hinanden på lokalnettet. Pc’en skal være tændt, og appen skal køre under afspilningen (miniafspiller og proceslinjeikon er fint). Hvis firewall blokerer forbindelsen, tillad kun indgående TCP på serverporten fra WiiM-enheden på lokalnettet; slå ikke firewallen fra. Gæstenetværk og klientisolering kan forhindre afspilning.
- Til multirum: opret gruppen først og vælg hovedenheden. Appen sender musik til hovedenheden, og WiiM håndterer gruppens afspilning. Spoling, automatisk fortsættelse og multirum afhænger af enhedens firmware. Den officielle API understøtter URL- og playlist-kommandoer: https://www.wiimhome.com/pdf/HTTP%20API%20for%20WiiM%20Products.pdf
- Testet med lokal HTTP-server (GET, HEAD, byte ranges, M3U, afvisning af ukendte filer og tilbagekaldelse af gamle links) og simulerede WiiM-kommandoer. Fysisk afspilning er ikke verificeret.

## Nyt i 0.9.0 – International radio
- Menuen Radio samler 51 stationer fra 9 lande. Vælg Alle lande, Udlandet eller et bestemt land; søg efter navn, genre eller land. Vis alle nulstiller begge filtre.
- 32 nye stationer fra Sverige, Norge, Tyskland, Storbritannien, Frankrig, Nederlandene, Schweiz og USA. De 19 danske stationers indeks er bevaret, så tidligere importerede logoer stadig passer. Forsidens danske genveje er uændrede.
- Udenlandske stationer har samme afspilning, favoritter, statusmarkering, miniafspiller, historik og logoimport som de danske. Kataloget er indbygget; afspilning kræver internet.
- Direkte streamadresser er hentet fra offentlige kilder 20. december 2026; faktisk modtagelse på WiiM og geografisk tilgængelighed er ikke afprøvet. Nogle stationer kan begrænse adgang eller skifte adresse.

### Kilder til udenlandske streams
- Sverige: https://om.sverigesradio.se/lankar-till-ljudstrommar-for-alla-kanaler
- Norge: https://info.nrk.no/radio/ og https://www.freqtrail.com/stations/NO
- Tyskland: https://www.deutschlandfunk.de/livestream-100.html og https://www1.wdr.de/unternehmen/der-wdr/dialog/digitalradio/webradio-100.html
- Storbritannien: https://netplayer.net/radio/radio-caroline-15398/listen
- Frankrig: https://developers.radiofrance.fr/doc/en/tutorial-by-example/list-brands
- Nederlandene: https://tingfm.com/radio/27168 og https://tingfm.com/radio/27170
- Schweiz: https://www.radioswisspop.ch/en/reception/internet, https://www.radioswissjazz.ch/en/reception/internet og https://www.radioswissclassic.ch/en/reception/internet
- USA: https://somafm.com/listen/sonoscustom.html

## Nyt i 0.8.0 – Professional Edition
- Multirum: markér enheder, vælg lydstyrke i procent og tryk **Anvend på valgte** eller **Hele gruppen**. Der spørges om bekræftelse; fast lydstyrke springes over, og fejl rapporteres pr. enhed. Gruppevolumen sætter samme absolutte niveau (ikke relative forskelle). Gem gruppe til genvej på Hjem; genoprettelse tilføjer gemte medlemmer, men fjerner ikke andre.
- Dansk radio: vælg station og tryk **Find logo til valgt station** for opslag i Radio Browser (eksakt streamadresse). Kataloglogoer er ikke verificeret som officielle; **Vælg logobillede** importerer et eget stationsbillede. De oprindelige navneikoner er reserve. Logoer gemmes lokalt; metadata med titel, kunstner og billede vises når WiiM leverer dem. Ingen eksterne logoer leveres i pakken.
- Indstillinger: **Skjul til proceslinjen** åbner et GTK3-statusikon på Cinnamon/X11 med afspilning, pause, stop, lydstyrke, miniafspiller og afslut. Hovedvinduet skjules kun hvis panelet faktisk viser ikonet. Hvis panelet ikke understøtter ikonet, forbliver appen synlig. GTK3/PyGObject er valgfrit. Lukning af hovedvinduet skjuler appen efter statusikonet er aktiveret; brug ikonets Afslut for at lukke helt.
- Lyd: grafisk 10-bånds EQ (0–99, neutral 50, ikke dB), læs aktuelle værdier, anvend og læs tilbage samt gem lokale profiler. Kræver kompatibel firmware med EQGetBand/EQSetBand; aktivér EQ på WiiM ved behov. Ikke en parametrisk EQ. Ingen automatisk ændring af lydindstillinger.
- Streaming: genveje til Spotify, Tidal og Qobuz. Brug tjenestens egen app/Connect-menu og vælg WiiM. Appen kan styre og vise status fra WiiM efterfølgende, når enheden understøtter det. Ingen indbygget søgning/login eller egen streamingklient; browserafspillerens Connect-understøttelse varierer.
- Automatisk genfinding ved forbindelsesfejl med gemte enheder og UUID når tilgængelig; kan slås fra i Indstillinger. Genstarter ikke musik automatisk. Ved ændret IP uden UUID kan manuel søgning være nødvendig.
- Hjem: seneste musik, mest afspillede stationer og gemte grupper. Historik gemmes lokalt i settings.json. Format, bitrate, samplefrekvens og bitdybde vises når oplyst af WiiM.
- Ingen automatisk appopdatering, vækkeur eller sleeptimer.
- Referencer: https://cvdlinden.github.io/wiim-httpapi/tags/Equalizer.html ; https://docs.radio-browser.info/ ; https://faq.wiimhome.com/en/support/solutions/articles/72000608942-how-to-stream-music-to-your-wiim-device-via-tidal-connect ; https://faq.wiimhome.com/en/support/solutions/articles/72000644329-how-to-stream-music-to-your-wiim-device-via-qobuz-connect .
- Test: 22 automatiske funktionstests og 7 GUI-tests med simulerede enheder; fysisk WiiM, live katalogopslag, Connect og det faktiske Cinnamon-statuspanel ikke afprøvet. Statusikonets kommandoer og skjul/vis testet med simulation.

## Nyt i 0.7.0 – Miniafspiller
- Vælg **Miniafspiller** øverst i hovedvinduet (eller Ctrl+M). Hovedvinduet skjules, og et kompakt vindue med stationsikon/albumcover, titel, status, lydbølger, transportknapper og lydstyrke vises.
- Flyt vinduet med titellinjen, og vælg **Altid øverst** efter behov. Placering og valget gemmes. **Fuld app**, Escape, Ctrl+M eller lukning af minivinduet åbner hovedvinduet igen. Musikken fortsætter på WiiM ved skift mellem visninger.
- Samme enhed og lydstyrkekø anvendes i begge visninger. Gruppestatus vises ved bekræftet multirumsafspilning; lydstyrke gælder stadig den valgte enhed. Transport og lydstyrke deaktiveres i miniafspilleren ved manglende forbindelse, og lydstyrke deaktiveres ved fast lydstyrke.
- Test: `cd home && xvfb-run -a python3 test_mini_player_gui.py`. Testet med simulerede enheder; vinduesplacering og altid-øverst afhænger af skrivebordets vindueshåndtering.

## Nyt i 0.6.0 – Music Visualizer
- Mintgrønne animerede lydbølger og pulserende ramme omkring cover eller stationsikon. Animationen følger afspilningsstatus fra den valgte WiiM og stopper ved pause, stop, ukendt status eller forbindelsesfejl. Der måles ikke på det faktiske lydsignal.
- Status øverst i afspilleren og grøn prik ved aktiv kendt radiostation på Hjem og Dansk radio. Markeringen afhænger af genkendelse af stationen.
- Multirum opdateres automatisk ca. hvert 15. sekund, når en enhed har kendt afspilningsstatus. Grøn gruppemarkering bygger på hovedenhedens afspilningsstatus og bekræftet medlemskab, ikke individuelt målt lyd eller forsinkelse.
- Ny GUI-test: `cd home && xvfb-run -a python3 test_visualizer_gui.py` (simulerede enheder).

## Nyt i 0.5.0 – Multirum
- Vælg den WiiM, der skal være hovedenhed, øverst. Åbn **Multirum**, markér de øvrige enheder (Ctrl/Shift for flere), og vælg **Tilføj valgte**. Vent på bekræftet gruppestatus. Afspil radio eller musik fra hovedenheden under Hjem eller Dansk radio. WiiM-enhederne håndterer selv den synkrone lyd; computeren sender ikke separate streams.
- Fjern enkelte medlemmer eller opløs hele gruppen. Vælg **Opdatér gruppestatus** efter ændringer fra den officielle app. Hvis den valgte enhed er følger, vælg dens hovedenhed i enhedslisten. Ved manglende enheder bruges udvidet søgning eller manuel IP. Gruppestatus bekræfter medlemskab, ikke målt lydforsinkelse. Eksisterende grupper flyttes ikke automatisk.
- Nye og ældre routerbaserede Linkplay-gruppekommandoer forsøges på følgerens egen HTTP/HTTPS-forbindelse og medlemskab kontrolleres på hovedenheden. Gruppeændringer kan kort afbryde afspilning. Appen understøtter ikke Wi-Fi Direct-gruppering eller måling/korrektion af lydforsinkelse. Lydstyrken på Hjem gælder den valgte enhed; fælles gruppelydstyrke er ikke tilføjet.
- API-referencer: https://cvdlinden.github.io/wiim-httpapi/tags/Multiroom.html og https://github.com/mjcumming/pywiim/blob/main/docs/design/API_DESIGN_PATTERNS.md . Testet med simulerede enheder, ikke fysisk synkron afspilning.
- Nye tests: `cd home && python3 -m unittest -v test_multiroom` og `xvfb-run -a python3 smoke_multiroom_gui.py`.

## Nyt i 0.4.2 – WiiM Mini og radioikoner
- Automatisk søgning via flere SSDP-mål på aktive IPv4-netkort. Enheder med generiske UPnP-navne kontrolleres med WiiM/Linkplay API, og HTTPS/HTTP vælges ved læsning af enhedsinfo.
- Hvis ingen WiiM findes, søger appen efter WiiM på de direkte tilsluttede private IPv4-netværk (begrænset til højst 508 adresser, højst et /24 pr. netkort). Det kan tage lidt tid. Ingen porte åbnes eller firewallregler ændres. Vælg **Indstillinger → Udvidet søgning på lokalnettet**, hvis eksempelvis Pro findes, men Mini mangler. Du kan fortsat indtaste Miniens IPv4-adresse manuelt; se den i den officielle app eller routeren.
- Alle 19 danske radiostationer har lokale farvede navneikoner (ikke officielle stationslogoer), i radiolisten og på forsiden. Under afspilning vises stationens ikon, når appen kender den valgte station eller kan genkende streamadresse/stationsnavn fra WiiM. Ved afspilning startet fra andre tjenester er korrekt genkendelse afhængig af tilgængelige metadata.
- Hvis Mini stadig ikke findes, kontrollér at computeren og Mini er på samme lokalnet, og at gæstenetværk, klientisolering eller VPN ikke blokerer forbindelsen. Prøv manuel IP. Ingen fysisk enhed blev testet; enhedssøgning og afspilning er testet med simulerede svar.
- Test: `cd home && python3 -m unittest -v test_home test_mini_radio`, samt `xvfb-run -a python3 smoke_gui.py`, `xvfb-run -a python3 test_volume_gui.py` og `xvfb-run -a python3 smoke_radio_gui.py`.
- API-referencer: https://cvdlinden.github.io/wiim-httpapi/tags/Device%20information.html og https://github.com/mjcumming/pywiim/blob/main/docs/user/DISCOVERY.md .

## Nyt design i 0.4.0
Sort og mørkegrøn brugerflade med mintfarvede kontroller, fast venstremenu og hjemskærm med afspiller, fem hurtige radiostationer og enhedsstatus. Brugerens WiiM-logo anvendes i appen og programmenuen; logoet tilhører dets respektive rettighedshaver og indebærer ikke officiel tilknytning.

## Begrænsninger
Ingen indbygget søgning/login til Spotify, Tidal, Qobuz eller Amazon Music, alarm, room correction eller avanceret parametrisk EQ i den nye app. Brug den officielle app til førstegangsopsætning og disse funktioner. Den oprindelige Go-app med MPRIS, kø og statusikon ligger fortsat i kildekoden, men bliver ikke installeret af dette script. WiiM-enheder anvender typisk selvsignerede HTTPS-certifikater; certifikatvalidering er derfor slået fra for den lokale WiiM HTTP API. Brug kun et betroet lokalnetværk. Der kræves ingen WiiM-login i den nye app.

## Test og udvikling
`cd home && python3 -m unittest -v test_home test_mini_radio` tester URL-kodning, fejlhåndtering, metadata og DLNA-parsing med simulerede svar. `xvfb-run -a python3 home/smoke_gui.py` fra projektroden tester opstart og statusvisning. Ingen fysisk WiiM blev testet. Go-koden er ikke kompileret i testmiljøet (GTK3-udviklingsbiblioteker og Go-afhængigheder mangler).

API-referencer: https://cvdlinden.github.io/wiim-httpapi/ og https://wiimhome.com/app .

## Ophav og licens
- Oprindelig udvikler: Scott Shumate (ShumaTech), Copyright (C) 2024 ShumaTech.
- Originalt projekt: https://github.com/shumatech/wiimplay (version 0.2).
- Videreudviklet af HDUUS i samarbejde med ChatGPT.
- Licens: GNU General Public License version 3 eller nyere (GPL-3.0-or-later). Se `LICENSE`.
- Ændringsdato: 20. december 2026. Se `CHANGES.md` for ændringer.
- Den originale Go-kildekode og den nye Python-kildekode medfølger. Programmet er uofficielt og leveres uden garanti.

## Radiokatalog
Streamadresser er baseret på offentlige stationslinks og kataloger (20. december 2026):
- https://www.radioals.dk/ (Radio Als, stationens eget link)
- https://www.freqtrail.com/stations/DK og https://www.freqtrail.com/stations/DK?https=1&page=1 (DR, kommercielle stationer og julemusik)
- https://kurtspcservice.dk/netradioLink.html (DR P1, P2, P3, P6, P8, myROCK, NOVA)
- https://www.freqtrail.com/stations/DK?https=1&page=2 (RADIO IIII)
- https://www.ssisradioplayer.ch/RadioListe.asp (Radio 100)

Der er ikke udført live-afspilningstest på WiiM i udviklingsmiljøet.

## Lydstyrke i 0.4.1

Brug skyderen, plus/minus, musehjulet eller piletasterne, når WiiM har meldt sin aktuelle lydstyrke. Appen samler hurtige ændringer og ignorerer forældede statussvar. Hvis enheden afviser HTTP-kommandoen, forsøges UPnP RenderingControl på automatisk fundne enheder. Ved fast lydstyrke vises en advarsel. Slå eventuelt Fast lydstyrke fra i den officielle WiiM Home-app, hvis du ønsker variabel udgang, og opdatér enhedsinfo under Lyd. Appen ændrer ikke fast lydstyrke automatisk.

Testet med simuleret enhedsforbindelse, ikke fysisk WiiM.
