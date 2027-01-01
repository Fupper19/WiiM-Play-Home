# Home Audio Player for Apple TV · 1.6 Beta

Native SwiftUI tvOS app, minimum tvOS 17. Made for Siri Remote.
Independent unofficial WiiM controller. GPL-3.0-or-later.
Original WiiM Play: Scott Shumate (ShumaTech). Further development HDUUS with ChatGPT.

## Nyt i 1.6
- Næste/forrige radiokanal i Hjem og fuldskærm, med gennemløb af radiolisten. Ingen automatisk kanalskift ved streamstop.
- Bland og gentag alle/ét nummer for musikkø, lokalt eller kompatible netværksafspillere. Automatisk overgang afhænger af WiiM/DLNA-status.
- Vis kilde og lydkvalitet, når WiiM leverer oplysninger; Apple TV viser stream-bitrate hvis oplyst.
- Omdøb den valgte WiiM og læs/juster kanalbalance med verificering; fjern enkelte medlemmer fra gruppen. Firmware afhængig.
- Større fuldskærmscover og valgfri coverbaseret accent. Minimum tvOS 17. Ingen automatisk opdateringskontrol. Hardwaretest påkrævet.

## Nyt i 1.5.1
- Google TV 1.3.1 inspireret albumcover: flere metadatafelter, relative lokale coverlinks, Apple-søgning og MusicBrainz/Cover Art Archive som reserve. Radiocover prioriterer sangens cover over stationslogo. Opslag sender kunstner og titel til disse tjenester og kan slås fra.
- WiiM-visning: se musik i de rum der kan læses på lokalnettet, automatisk senest aktive gruppes leder eller manuelt valgt rum. Ingen afspilningskommandoer; nye HTTPS-enheder kan kræve manuelt valg første gang.
- Ingen automatisk opdateringskontrol. Manuel kontrol i Indstillinger kan vise QR-link; signering og installation via Sideloadly eller KodiTVBox. Minimum tvOS 17.
- Fysisk test af cover, grupper og fjernbetjening på tvOS 18.6 og 26.6 kræves.

## Nyt i 1.5 (historik)

Hjem viser cover eller radiologo ved siden af titel, kunstner og afspilningsknapper. Tryk på billedet for at skifte til fuld skærm. Fjernbetjeningens afspilningsknap skifter mellem start og pause. Vælg lydgrafik øverst for at skifte mellem VU i rav eller nat, søjler, spejl, bølger og prikker. LIVE bygger på lydprøver fra afspilleren. DEMO er en animation, når måling mangler. Ved ekstern radio kan en ekstra lydløs strøm give en tidsforskel.

- En DLNA-sang starter en midlertidig kø af de indlæste numre i mappen. Brug Vis flere, hvis mappen er større. Den gemte kø bevares.
- Vælg lydudgang i toppen for at flytte en aktiv radiokanal eller et tilgængeligt musiklink til Apple TV, WiiM eller en DLNA-afspiller med AVTransport. Spoling, lydstyrke og automatisk skift af nummer afhænger af enheden. Ved Apple TV-afspilning af SMB-filer ligger filen lokalt og kan ikke flyttes. Multirum og EQ kræver en kompatibel WiiM.
- DR-kanaler bruger også DR's programdata. Hvis et cover mangler, kan appen søge hos Apple med kunstner og sangtitel. Dette kan slås fra i Indstillinger.
- Brug AirPlay i iPhonens Kontrolcenter til lyd direkte til Apple TV. Den indbyggede modtager i tvOS håndterer dette uden for appens lydmåling.
- I 1.5 fandtes automatisk opdateringskontrol; den er fjernet i 1.5.1. Betaudgaven kan også finde nye betaer. Brug Indstillinger til at slå funktionen fra eller tjekke straks. Ved en ny version kan du scanne QR-koden og hente filen på iPhone. Installation kræver stadig signering, fx via KodiTVBox.
- Byg med versionsnummer og tag som tvos-1.5-beta. Ved udgivelse skal filen hedde Home-Audio-Player-tvOS-1.5-beta-unsigned.ipa. Opdateringskontrollen sammenligner filnavnet uden forskel på store og små bogstaver og validerer linket til projektet.

## Tidligere versioner

## Nyt i 1.4.1
- Kompakt rullende menu med eksplicit tvOS-fokus: højre eller OK åbner det fremhævede menupunkt og fokuserer handlingsknappen, venstre returnerer fra handlingsknappen. Ned går til sidens første kontrol. Alle sider har en synlig tilbageknap.
- Lyd: særskilt læsning af enhedsstatus, lydstyrke og EQ med vedvarende statusbeskeder. Multirum viser den tilsluttede WiiM også når gruppeoplysninger mangler.
- Ingen automatisk appopdatering. Fokus og hardwarefunktioner skal testes på Apple TV.

## Nyt i 1.4
- Radiovalg åbner Hjem, med stationsnavn, titel og kunstner, hvor metadata findes. WiiM API og tidsbestemte streammetadata.
- Ægte PCM-baserede lydniveausøjler via AVPlayer audio tap. Ikke FFT. Ikke alle streams understøtter tap; viser utilgængelig frem for kunstig animation.
- Ved WiiM-radio kan en ekstra lydløs stream analyseres på Apple TV, med mulig forsinkelse og ekstra netværkstrafik. Kan deaktiveres under Indstillinger. Kan ikke måle WiiM's direkte udgang eller andre kilder.
- Søgning efter DLNA/UPnP musikservere og SMB Bonjour-annoncer, mappebrowser. DLNA-musik kan afspilles på WiiM og Apple TV. SMB2/3 kan browses med lokale loginoplysninger og afspilles på Apple TV via en midlertidig fil (maks. 150 MB); WiiM kræver DLNA. SMB-adgangskoder gemmes ikke. SMB1 understøttes ikke.
- Ingen automatisk appopdatering. Fysisk test kræves. AMSMB2 er dynamisk linket; se THIRD_PARTY.txt.

## Nyt i 1.3
- Ingen automatiske appopdateringer eller automatisk kontrol af versioner.
- Hurtig forbindelse til sidste valgte WiiM og gentagne forsøg ved forbindelsestab; manuel valg af Apple TV deaktiverer genforbindelse.
- Musikbibliotek via direkte HTTP(S) links og M3U, gemte spillelister, redigerbar kø, næste/forrige, søgning og ±15 sek. seek når varighed er kendt. Lokal afspilning går videre ved afslutning; WiiM-kø afhænger af firmwarestatus. Ikke SMB/DLNA-browser eller Androids lokale filbibliotek.
- Albumcover fra indlejret AVAsset-metadata eller WiiM metadata, hvor kilden leverer det.
- Grafisk EQ læser tilgængelige op til ti bånd, bas/diskant og verificerer ændringer. Kun kompatibel WiiM-stereo EQ.
- Fælles multirumlydstyrke via eksisterende firmwarekommandoer; delvise fejl vises.
- Fysiske enhedstests kræves.

## Nyt i 1.2
- Gentagne SSDP-søgninger, Bonjour (AirPlay, RAOP, Linkplay, WiiM), husket IP og automatisk genforbindelse efter valg.
- Dansk, engelsk og tysk for centrale menuer; enkelte dynamiske fejltekster er fortsat på dansk.
- Mørkt/lyst/automatisk tema, seks accentfarver, fuldskærm og dekorativ visualisering (ikke målt lyd).
- EQ-profiler fra WiiM, mute, timer, multirum med tilføjelse, opløsning og individuel lydstyrke. Afhænger af firmware og kræver enhedstest.
- Radio Browser-søgning, egne links og favoritter. Søgning kontakter Radio Browser.
- Androids lokale filbibliotek, kø/afspilningslister, egentlig lydmåling, avanceret EQ og fuld funktionsparitet er endnu ikke portet.

## Nyt i 1.1.1
- Apple TV-hjemmeskærmsikon og Top Shelf, genereret fra det originale Linux-logo. Appikonet kompileres som tvOS-lag.
- Ved lokal bygning: kør først `python3 -m pip install Pillow` i et virtuelt miljø og derefter `python3 scripts/generate_brand_assets.py` fra tvos-mappen, før `xcodegen generate`.

## Nyt i 1.1
- Brugerflade inspireret af Linux 0.13.1: samme logo, mørke paneler, mint, venstremenu, nu-afspilles, dansk radio og enhedsstatus.
- Separate radio-, favorit-, lyd- og indstillingssider, tilpasset Siri Remote.
- Stadig kun radiokilder og de eksisterende WiiM-kommandoer; ikke fuld funktionsparitet med Linux.

## Nyt i 1.0.1
- Enhedslisten viser WiiM/UPnP-navn over IP-adressen, når enheden oplyser navnet. IP vises stadig som reserve.
- Ingen ændring af Android- eller Linux-udgaverne.

## Funktioner
- Lokal radio på Apple TV via AVPlayer, eller afspilning direkte på WiiM.
- Genbruger Android-udgavens radioliste og tilgængelige radiologoer.
- SSDP-søgning efter medieafspillere; manuel lokal IPv4-adresse som alternativ.
- Afspil/pause, stop, WiiM-lydstyrke, favoritter og status.
- Dansk brugerflade. Ingen konto, telemetri eller cloudserver.

Beta: endnu ikke afprøvet på et fysisk Apple TV eller WiiM. Søgning afhænger af netværket. Første HTTPS-forbindelse til den valgte lokale IP accepterer og gemmer enhedens certifikat; senere certifikatændringer afvises på samme port. HTTP kan bruges som alternativ af hensyn til ældre lokal WiiM-firmware og er ikke krypteret. Brug kun på et betroet lokalnetværk.

## Byg
GitHub Actions bygger på macOS og pakker en **usigneret** tvOS-IPA som artifact. Den kan ikke installeres direkte.
På Mac: installer Xcode med tvOS SDK og XcodeGen (brew install xcodegen). Kør fra tvos-mappen: xcodegen generate. Åbn HomeAudioPlayerTV.xcodeproj i Xcode.
Vælg Signing & Capabilities, dit Apple-team og et unikt bundle-ID om nødvendigt. Par dit Apple TV med Xcode (på samme netværk), vælg det som destination, og vælg Run. Alternativt kan et korrekt signeret arkiv distribueres gennem TestFlight eller til registrerede enheder.
Se https://developer.apple.com/documentation/xcode/running-your-app-on-simulated-or-physical-devices og https://developer.apple.com/documentation/xcode/distributing-apps-to-your-development-devices.
