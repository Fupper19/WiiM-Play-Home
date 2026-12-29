# SPDX-License-Identifier: GPL-3.0-or-later
"""Danish source strings and English UI translations."""
LANGUAGE='da'
LANGUAGES={'da':'Dansk','en':'English'}
def set_language(code):
    global LANGUAGE
    LANGUAGE=code if code in LANGUAGES else 'da'
def tr(text):
    return EN.get(text,text) if LANGUAGE=='en' else text

EN = dict(line.split('|',1) for line in '''
Denne pc – højttalere / hovedtelefoner|This PC – speakers / headphones
Oprindelig udvikler: Scott Shumate (ShumaTech)|Original developer: Scott Shumate (ShumaTech)
Videreudviklet af HDUUS i samarbejde med ChatGPT|Further developed by HDUUS in collaboration with ChatGPT
GNU GPL v3 eller nyere (GPL-3.0-or-later)|GNU GPL v3 or later (GPL-3.0-or-later)
Radio  •  Musik  •  Streaming til din WiiM|Radio  •  Music  •  Streaming to your WiiM
▣  Miniafspiller|▣  Mini player
Vælg lydudgang …|Choose audio output …
●  Ikke forbundet|●  Not connected
Om programmet|About
Søger efter WiiM på dit netværk …|Looking for WiiM on your network …
⌂   Hjem|⌂   Home
♡   Favoritter|♡   Favorites
♫   Musik på pc|♫   Music on PC
▣   Multirum|▣   Multiroom
♫   Lyd|♫   Sound
⚙   Indstillinger|⚙   Settings
Home Audio • Miniafspiller|Home Audio • Mini player
↗  Fuld app|↗  Full app
Altid øverst|Always on top
Lyd fra|Mute
Lyd til|Unmute
Indstillinger|Settings
WiiM-enheder på dit lokale netværk|WiiM devices on your local network
↻  Søg efter WiiM-enheder|↻  Search for WiiM devices
Udvidet søgning på lokalnettet|Extended local network scan
＋  Tilføj IP-adresse manuelt|＋  Add IP address manually
Multirum • Synkron lyd|Multiroom • Synchronized audio
Vælg hovedenheden øverst. Tilføj andre WiiM-enheder til gruppen. Afspil derefter musik eller radio fra hovedenheden.|Select the main device above. Add other WiiM devices to the group, then play music or radio from the main device.
Ingen hovedenhed valgt|No main device selected
Ingen gruppe endnu. Markér en eller flere enheder nedenfor.|No group yet. Select one or more devices below.
Hovedenhed|Main device
Følger|Follower
I gruppen|In group
Ikke i denne gruppe|Not in this group
Navn|Name
Gruppestatus|Group status
Afspilning|Playback
↻ Opdatér gruppestatus|↻ Refresh group status
＋ Tilføj valgte|＋ Add selected
− Fjern valgte|− Remove selected
Opløs gruppen|Disband group
Vil du adskille alle enheder i denne gruppe?|Separate all devices in this group?
WiiM håndterer synkroniseringen. Gruppeændringer kan afbryde musikken kortvarigt. Lydstyrken på Hjem gælder den valgte enhed.|WiiM handles synchronization. Group changes may briefly interrupt music. Home volume applies to the selected device.
Multirum: ikke undersøgt|Multiroom: not checked
Multirum: alene|Multiroom: standalone
Multirum: følger hovedenhed|Multiroom: following main device
Multirum: kun WiiM|Multiroom: WiiM only
Multirum: status ukendt|Multiroom: unknown status
●  Gruppe aktiv|●  Group active
●  Forbundet|●  Connected
●  Forbinder …|●  Connecting …
●  Forbindelse mistet|●  Connection lost
●  Afspiller|●  Playing
●  Afventer WiiM|●  Waiting for WiiM
Ⅱ  Pause|Ⅱ  Paused
■  Stoppet|■  Stopped
◌  Indlæser …|◌  Loading …
Om Home Audio Player|About Home Audio Player
Tilføj WiiM|Add WiiM
WiiM-enhedens IPv4-adresse:|WiiM device IPv4 address:
Indtast en gyldig IPv4-adresse|Enter a valid IPv4 address
Ingen WiiM fundet. Du kan afspille på denne pc eller søge igen.|No WiiM found. Play on this PC or search again.
Søger efter WiiM Mini / Pro / øvrige WiiM på lokalnettet …|Searching for WiiM Mini / Pro / other WiiM devices …
Denne pc|This PC
Pc valgt|PC selected
Bruger Linux-systemets højttalere eller hovedtelefoner.|Uses the Linux system speakers or headphones.
WiiM-lydindstillinger kræver en valgt WiiM-enhed.|WiiM sound settings require a selected WiiM device.
Vælg musik eller radio|Choose music or radio
Afspilning på denne pc|Playback on this PC
Lydudgang: Denne pc. WiiM-afspilning kan fortsætte separat.|Audio output: This PC. WiiM playback may continue separately.
Afspiller på denne pc …|Playing on this PC …
Afspilning stoppet|Playback stopped
Slå lyd til|Unmute
Slå lyd fra|Mute
Forbinder …|Connecting …
Ingen enhed valgt|No device selected
Vælg først en WiiM|Select a WiiM first
Vælg først en WiiM-enhed|Select a WiiM device first
Vælg først en WiiM-enhed øverst.|Select a WiiM device above first.
Vælg en WiiM øverst.|Select a WiiM above.
Denne funktion kræver en WiiM-enhed.|This feature requires a WiiM device.
▥  Nu afspilles|▥  Now playing
Bland|Shuffle
Gentag alle|Repeat all
Gentag én|Repeat one
◉  Dansk radio|◉  Danish radio
Al radio ›|All radio ›
▣  WiiM-enhed|▣  WiiM device
Tilslut din WiiM til samme netværk.|Connect your WiiM to the same network.
Vælg enhed / tilføj IP …|Select device / add IP …
↻  Genopfrisk forbindelse|↻  Refresh connection
▣  Multirum|▣  Multiroom
Afventer lydstyrke fra WiiM …|Waiting for WiiM volume …
Sender lydstyrke …|Sending volume …
Fast lydstyrke|Fixed volume
Fast lydstyrke er slået til på WiiM. Slå den fra under Lydindstillinger i WiiM Home.|Fixed volume is enabled on WiiM. Disable it in WiiM Home sound settings.
Ingen titel|No title
♫  Musik på pc|♫  Music on PC
Musik på pc|Music on PC
Vælg musikfiler, og afspil dem på denne pc, en WiiM eller en multirumsgruppe. Vælg lydudgang øverst.|Choose music files and play them on this PC, a WiiM or a multiroom group. Select the output above.
Tilføj musikfiler …|Add music files …
Tilføj musikmappe …|Add music folder …
Fjern valgte|Remove selected
Ryd liste|Clear list
Titel / filnavn|Title / filename
Mappe|Folder
▶ Afspil fra valgt|▶ Play from selected
Kun valgt nummer|Selected track only
⏮ Forrige|⏮ Previous
⏭ Næste|⏭ Next
Ingen musikfiler valgt|No music files selected
Ved pc-afspilning bruges systemets lydudgang, uden netværksdeling. Ved WiiM-afspilning skal pc og WiiM være på samme netværk; kun valgte filer deles via midlertidige links.|PC playback uses the system audio output without network sharing. For WiiM playback, both devices must be on the same network; only selected files are shared through temporary links.
Vælg musikfiler|Select music files
Vælg musikmappe|Select music folder
Musikfiler|Music files
Alle filer|All files
Søger efter musik i mappen …|Searching the folder for music …
Vælg et musiknummer først|Select a track first
En eller flere filer er flyttet eller slettet. Tilføj dem igen.|One or more files have been moved or deleted. Add them again.
Første nummer på listen|First track in the list
Sidste nummer på listen|Last track in the list
Vent på at WiiM har modtaget musiknummeret|Wait until WiiM has received the track
Find musikservere (DLNA)|Find music servers (DLNA)
Tilbage|Back
Find en DLNA-server, fx NAS eller minidlna.|Find a DLNA server, e.g. NAS or MiniDLNA.
Titel / mappe|Title / folder
Kunstner|Artist
Åbn / afspil valgt|Open / play selected
Musik|Music
Radio • Danmark og udlandet|Radio • Denmark and abroad
Mine radiolinks|My radio links
Søg:|Search:
Vis alle|Show all
Land:|Country:
Land|Country
Ikon|Icon
Radiostation|Radio station
Musik / kategori|Music / category
▶ Afspil valgt station|▶ Play selected station
Gem i mine radiolinks|Save to my radio links
Dobbeltklik på en station for at lytte på din WiiM.|Double-click a station to listen on the selected output.
Tilføj direkte radiostream eller musiklink|Add a direct radio stream or music link
Afspil link|Play link
Gem som favorit|Save as favorite
Afspil favorit|Play favorite
Fjern favorit|Remove favorite
Favorit|Favorite
Navn:|Name:
Ugyldigt musiklink|Invalid music link
Indtast et direkte HTTP- eller HTTPS-musiklink|Enter a direct HTTP or HTTPS music link
WiiM-presets|WiiM presets
WiiM-enhedens gemte presets|Saved WiiM presets
Afspiller presets, der allerede er gemt på enheden.|Plays presets already saved on the device.
Lyd og enhedsindstillinger|Sound and device settings
Lydkilde|Audio source
Netværk|Network
Optisk|Optical
Skift lydkilde|Change audio source
Anvend EQ|Apply EQ
Opdatér enhedsinfo og EQ|Refresh device info and EQ
Musiktjenester|Music services
Åbn tjeneste|Open service
Åbn tjenesten, vælg din WiiM i dens Connect-menu, og styr derefter afspilning her, hvis enheden tillader det. Abonnement og model kan have betydning.|Open the service, select your WiiM in its Connect menu, then control playback here if supported. Subscription and model may affect availability.
Der er ikke indbygget login, musiksøgning eller egen Connect-klient. Brug om nødvendigt tjenestens mobil- eller desktopapp.|No built-in login, music search or Connect client. Use the service's mobile or desktop app if needed.
Skjul til proceslinjen|Hide to system tray
Genfind automatisk ved forbindelsesfejl|Reconnect automatically after connection failure
Lydstyrke %|Volume %
Anvend på valgte|Apply to selected
Hele gruppen|Entire group
Gem gruppe|Save group
Markér en eller flere enheder. Vælg niveau og anvend.|Select one or more devices. Choose a level and apply.
Grafisk 10-bånds EQ og egne profiler|Graphic 10-band EQ and custom profiles
Find logo til valgt station|Find logo for selected station
Vælg logobillede …|Choose logo image …
Din musik|Your music
Mest spillet:|Most played:
Dine mest spillede stationer og senest spillede musik vises her.|Your most played stations and recently played music appear here.
Vælg en radiostation|Select a radio station
Billeder|Images
Billedet er for stort|Image is too large
WiiM • 10-bånds EQ|WiiM • 10-band EQ
Grafisk equalizer • 50 = neutral|Graphic equalizer • 50 = neutral
Læser EQ …|Reading EQ …
EQ læst. Ændringer sendes kun når du trykker Anvend.|EQ read. Changes are sent only when you press Apply.
Anvend profilen på den aktive lydkildes EQ? Skru evt. ned først.|Apply the profile to the active source EQ? Consider lowering the volume first.
EQ bekræftet|EQ confirmed
Enheden rapporterer andre værdier|Device reports different values
Gem EQ|Save EQ
Profilnavn:|Profile name:
Læs EQ|Read EQ
Anvend på WiiM|Apply to WiiM
Gem profil|Save profile
0–99 er WiiMs EQ-værdier, ikke dB. EQ skal være aktiveret på enheden. Profiler gemmes lokalt.|0–99 are WiiM EQ values, not dB. EQ must be enabled on the device. Profiles are stored locally.
Proceslinjeikon ikke tilgængeligt; se installationsvejledningen.|System tray icon unavailable; see installation guide.
Vis Home Audio Player|Show Home Audio Player
Miniafspiller|Mini player
Afspil / pause|Play / pause
Lydstyrke +|Volume +
Lydstyrke −|Volume −
Afslut program|Quit application
Lydstyrke|Volume
hele gruppen|entire group
valgte enheder|selected devices
Gruppens navn:|Group name:
Gemte grupper|Saved groups
Tilføj de gemte medlemmer til hovedenheden? Andre eksisterende medlemmer fjernes ikke.|Add saved members to the main device? Existing members will not be removed.
Gemt gruppe genoprettet|Saved group restored
Ingen bekræftet gruppe at gemme|No confirmed group to save
Hovedenhedens gemte IP findes ikke. Søg efter enheder først.|Saved main device IP not found. Search for devices first.
Hovedenhed følger en anden gruppe|Main device follows another group
Vælg gruppens hovedenhed først|Select the group's main device first
Vælg og opdatér hovedenhedens gruppe først|Select and refresh the main device's group first
Markér en eller flere WiiM-enheder|Select one or more WiiM devices
Vælg en WiiM for at styre multirum.|Select a WiiM to control multiroom.
Gruppestatus bekræftet af WiiM. Afspil fra hovedenheden.|Group status confirmed by WiiM. Play from the main device.
Læs gruppestatus|Read group status
Læser gruppestatus …|Reading group status …
Ændrer gruppen og afventer WiiM-bekræftelse …|Changing group and waiting for WiiM confirmation …
find den i WiiM Home|find it in WiiM Home
Følger en anden WiiM. Vælg hovedenheden øverst (|Following another WiiM. Select the main device above (
Fejl: |Error: 
Forbinder til |Connecting to 
Kontrollerer WiiM på |Checking WiiM at 
Ingen WiiM svarer på |No WiiM responding at 
. Kontrollér IP og samme netværk.|. Check the IP and local network.
Kommando sendt til |Command sent to 
Afspilning sendt til |Playback sent to 
Lokal musik sendt til |Local music sent to 
Valgt enhed: |Selected device: 
Lydstyrke sendt til WiiM: |Volume sent to WiiM: 
Lydstyrke: |Volume: 
Lydformat: ikke oplyst af WiiM|Audio format: not reported by WiiM
Søger i Radio Browser efter |Searching Radio Browser for 
Logo gemt for |Logo saved for 
 er allerede gemt| is already saved
 er gemt i mine radiolinks| saved to my radio links
Senest: |Recent: 
Multirum: |Multiroom: 
●  Gruppe afspiller • |●  Group playing • 
 musikfiler på listen| music files in list
 musikservere fundet| music servers found
 enheder fundet| devices found
 enhed(er) i gruppen.| device(s) in group.
 enheder| devices
 enheder accepterede | devices accepted 
 • Opdatér gruppestatus.| • Refresh group status.
 af | of 
 stationer| stations
Nummer |Track 
Indstil |Set 
 til | to 
Kan ikke læse gruppen: |Cannot read group: 
Ikke alle ændringer lykkedes: |Some changes failed: 
EQ kunne ikke bekræftes: |EQ could not be confirmed: 
  Billede fra streamens metadata|  Image from stream metadata
Dansk radio|Danish radio
Nyheder og debat|News and discussion
Klassisk|Classical
Pop og aktualitet|Pop and current affairs
Lokalradio|Local radio
Musik og nostalgi|Music and nostalgia
Alternativ musik|Alternative music
Lokalradio / Sønderborg|Local radio / Sønderborg
Pop og hits|Pop and hits
Rolig musik|Easy listening
Pop og klassiske hits|Pop and classic hits
Klassiske hits|Classic hits
Julemusik|Christmas music
Klassisk og jazz|Classical and jazz
Nyheder|News
Klassisk og kultur|Classical and culture
Nyheder og kultur|News and culture
Verdensmusik|World music
Rock og klassiske hits|Rock and classic hits
Kultur og debat|Culture and discussion
Jazz og blandet musik|Jazz and eclectic music
Nyheder og sport|News and sports
Pop og soft rock|Pop and soft rock
Jazz, soul og blues|Jazz, soul and blues
Elektronisk|Electronic
Danmark|Denmark
Sverige|Sweden
Norge|Norway
Tyskland|Germany
Storbritannien|United Kingdom
Frankrig|France
Nederlandene|Netherlands
Schweiz|Switzerland
Alle lande|All countries
Udlandet|International
10-bånds EQ understøttes ikke eller svarer ikke|10-band EQ is unsupported or not responding
Ufuldstændige EQ-data|Incomplete EQ data
Ugyldig EQ-profil|Invalid EQ profile
Ugyldig lydstyrke|Invalid volume
Ingen forbindelse|No connection
Lydstyrke skal være mellem 0 og 100|Volume must be between 0 and 100
Uventet status fra WiiM|Unexpected WiiM status
Gruppeliste mangler|Group list missing
Ufuldstændig gruppeliste|Incomplete group list
Ugyldig gruppeliste|Invalid group list
Uventet gruppesvar|Unexpected group response
Den valgte enhed er ikke hovedenhed|Selected device is not the main device
Vælg to forskellige WiiM-enheder|Select two different WiiM devices
Enheden er allerede i en anden gruppe. Opløs eller forlad den gruppe først.|Device is already in another group. Disband or leave that group first.
WiiM bekræftede ikke gruppen. Opdatér status og kontrollér firmware/netværk.|WiiM did not confirm the group. Refresh status and check firmware/network.
Kunne ikke bekræfte at enheden forlod gruppen. Prøv den officielle app.|Could not confirm the device left the group. Try the official app.
WiiM bekræftede ikke opløsningen. Opdatér status.|WiiM did not confirm disbanding. Refresh status.
Intet egnet kataloglogo fundet; vælg evt. et billede selv|No suitable catalog logo found; choose an image manually
Svaret er for stort|Response is too large
WiiM svarer ikke på |WiiM not responding at 
Enheden afviste kommandoen: |Device rejected command: 
Musikfilen findes ikke længere: |Music file no longer exists: 
mpv mangler. Installér pakken mpv i Linux Mint.|mpv is missing. Install the mpv package in Linux Mint.
Sprog / Language|Language / Sprog
Anvend sprog / Apply language|Apply language / Anvend sprog
Sprog ændret|Language changed
Sproget er gemt. Genstart Home Audio Player for at bruge det nye sprog. Lokal pc-afspilning stopper ved lukning.|Language saved. Restart Home Audio Player to use it. Local PC playback stops when the app closes.
'''.strip('\n').splitlines())
EN.update({
    'UOFFICIEL LINUX-APP\nVersion ': 'UNOFFICIAL LINUX APP\nVersion ',
    'Vælg den fundne enhed i feltet øverst.\nAppen gemmer din sidst valgte enhed.': 'Select the discovered device above.\nThe app remembers your last selected device.',
    'Tilgængelige lydkilder og EQ afhænger af WiiM-modellen.\nIngen indstillinger ændres automatisk.': 'Available sources and EQ depend on the WiiM model.\nNo settings are changed automatically.',
    '\nUofficiel, uafhængig Linux-app\n\n':'\nUnofficial, independent Linux app\n\n',
    '\n\nLicens: ':'\n\nLicense: ',
    '\n\nDen originale kildekode og licens følger med kildepakken.\nProgrammet leveres uden garanti og er ikke tilknyttet WiiM/Linkplay.':'\n\nThe original source and license are included in the source package.\nNo warranty is provided; this app is not affiliated with WiiM/Linkplay.',
})

EN.update({'Søg efter flere WiiM':'Search for more WiiM devices','Tilføj IP':'Add IP'})

EN.update({'IP-adresse':'IP address','WiiM-enhed':'WiiM device'})

# Additional UI languages: untranslated secondary messages fall back to English.
LANGUAGES.update({'de':'Deutsch','sv':'Svenska'})
EN.update(dict(line.split('|',1) for line in '''Farvetema|Color theme
Mintgrøn|Mint green
Blå|Blue
Lilla|Purple
Gem tema|Save theme
Genstart appen for at anvende temaet.|Restart the app to apply the theme.
Søg efter opdateringer|Check for updates
Søger efter opdateringer …|Checking for updates …
Du har den nyeste udgivelse|You have the latest release
Ny version: |New version: 
Opdatering|Update
Hent DEB-filen i browseren og installér den. Fortsæt?|Download the DEB in your browser and install it. Continue?
Kunne ikke hente udgivelser: |Could not fetch releases: 
Mine afspilningslister|My playlists
Træk musikfiler eller mapper hertil|Drop music files or folders here
Træk og slip kræver tkdnd|Drag and drop requires tkdnd
Eksportér favoritter|Export favorites
Importér favoritter|Import favorites
Erstat eksisterende liste?|Replace existing playlist?
Nogle musikfiler mangler|Some music files are missing
Slet valgt liste?|Delete selected playlist?
Gem aktuel liste|Save current playlist
Åbn liste|Open playlist
Slet liste|Delete playlist
Favoritter eksporteret|Favorites exported
Favoritter importeret|Favorites imported'''.splitlines()))
DE={}; SV={}
for line in '''⌂   Hjem|⌂   Startseite|⌂   Hem
♡   Favoritter|♡   Favoriten|♡   Favoriter
♫   Musik på pc|♫   Musik auf dem PC|♫   Musik på datorn
♫  Musik på pc|♫  Musik auf dem PC|♫  Musik på datorn
▣   Multirum|▣   Multiroom|▣   Multirum
♫   Lyd|♫   Ton|♫   Ljud
⚙   Indstillinger|⚙   Einstellungen|⚙   Inställningar
Indstillinger|Einstellungen|Inställningar
▣  Miniafspiller|▣  Miniplayer|▣  Minispelare
Home Audio • Miniafspiller|WiiM • Miniplayer|WiiM • Minispelare
↗  Fuld app|↗  Vollansicht|↗  Fullständig vy
Altid øverst|Immer im Vordergrund|Alltid överst
Om programmet|Über das Programm|Om programmet
Denne pc – højttalere / hovedtelefoner|Dieser PC – Lautsprecher / Kopfhörer|Den här datorn – högtalare / hörlurar
Denne pc|Dieser PC|Den här datorn
Vælg lydudgang …|Audioausgabe wählen …|Välj ljudutgång …
Radio  •  Musik  •  Streaming til din WiiM|Radio  •  Musik  •  Streaming zu WiiM|Radio  •  Musik  •  Strömning till WiiM
●  Ikke forbundet|●  Nicht verbunden|●  Inte ansluten
●  Forbundet|●  Verbunden|●  Ansluten
●  Forbinder …|●  Verbindung …|●  Ansluter …
●  Afspiller|●  Wiedergabe|●  Spelar
●  Afventer WiiM|●  Warte auf WiiM|●  Väntar på WiiM
●  Forbindelse mistet|●  Verbindung verloren|●  Anslutning bruten
Ⅱ  Pause|Ⅱ  Pause|Ⅱ  Paus
■  Stoppet|■  Gestoppt|■  Stoppad
◌  Indlæser …|◌  Laden …|◌  Läser in …
▥  Nu afspilles|▥  Aktuelle Wiedergabe|▥  Spelas nu
Ingen enhed valgt|Kein Gerät ausgewählt|Ingen enhet vald
Ingen titel|Kein Titel|Ingen titel
Bland|Zufällig|Blanda
Gentag alle|Alle wiederholen|Upprepa alla
Gentag én|Titel wiederholen|Upprepa en
Slå lyd fra|Stumm|Stäng av ljud
Slå lyd til|Ton einschalten|Slå på ljud
Lyd fra|Stumm|Ljud av
Lyd til|Ton an|Ljud på
Lydstyrke|Lautstärke|Volym
◉  Dansk radio|◉  Dänisches Radio|◉  Dansk radio
Al radio ›|Alle Sender ›|All radio ›
▣  WiiM-enhed|▣  WiiM-Gerät|▣  WiiM-enhet
▣  Multirum|▣  Multiroom|▣  Multirum
Vælg enhed / tilføj IP …|Gerät wählen / IP hinzufügen …|Välj enhet / lägg till IP …
↻  Genopfrisk forbindelse|↻  Verbindung erneuern|↻  Uppdatera anslutning
Din musik|Deine Musik|Din musik
Mest spillet:|Meistgespielt:|Mest spelat:
Senest: |Zuletzt: |Senast: 
Musik på pc|Musik auf dem PC|Musik på datorn
Tilføj musikfiler …|Musikdateien hinzufügen …|Lägg till musikfiler …
Tilføj musikmappe …|Musikordner hinzufügen …|Lägg till musikmapp …
Fjern valgte|Auswahl entfernen|Ta bort valda
Ryd liste|Liste leeren|Rensa lista
Titel / filnavn|Titel / Dateiname|Titel / filnamn
Mappe|Ordner|Mapp
▶ Afspil fra valgt|▶ Ab Auswahl spielen|▶ Spela från vald
Kun valgt nummer|Nur gewählter Titel|Endast vald låt
⏮ Forrige|⏮ Zurück|⏮ Föregående
⏭ Næste|⏭ Weiter|⏭ Nästa
Ingen musikfiler valgt|Keine Musikdateien ausgewählt|Inga musikfiler valda
Musikfiler|Musikdateien|Musikfiler
Alle filer|Alle Dateien|Alla filer
Vælg musikfiler|Musikdateien wählen|Välj musikfiler
Vælg musikmappe|Musikordner wählen|Välj musikmapp
Radio • Danmark og udlandet|Radio • Dänemark und weltweit|Radio • Danmark och världen
Mine radiolinks|Meine Radiolinks|Mina radiolänkar
Søg:|Suche:|Sök:
Vis alle|Alle anzeigen|Visa alla
Land:|Land:|Land:
Land|Land|Land
Ikon|Symbol|Ikon
Radiostation|Radiosender|Radiostation
Musik / kategori|Musik / Kategorie|Musik / kategori
▶ Afspil valgt station|▶ Sender abspielen|▶ Spela vald station
Gem i mine radiolinks|In Radiolinks speichern|Spara i mina radiolänkar
Afspil link|Link abspielen|Spela länk
Gem som favorit|Als Favorit speichern|Spara som favorit
Afspil favorit|Favorit abspielen|Spela favorit
Fjern favorit|Favorit entfernen|Ta bort favorit
Favorit|Favorit|Favorit
Navn|Name|Namn
Navn:|Name:|Namn:
Danmark|Dänemark|Danmark
Sverige|Schweden|Sverige
Norge|Norwegen|Norge
Tyskland|Deutschland|Tyskland
Storbritannien|Großbritannien|Storbritannien
Frankrig|Frankreich|Frankrike
Nederlandene|Niederlande|Nederländerna
Schweiz|Schweiz|Schweiz
Alle lande|Alle Länder|Alla länder
Udlandet|International|Utlandet
Klassisk|Klassik|Klassiskt
Nyheder|Nachrichten|Nyheter
Nyheder og debat|Nachrichten und Diskussion|Nyheter och debatt
Lokalradio|Lokalradio|Lokalradio
Rolig musik|Entspannungsmusik|Lugn musik
Alternativ musik|Alternative Musik|Alternativ musik
Julemusik|Weihnachtsmusik|Julmusik
Elektronisk|Elektronisch|Elektroniskt
Multirum • Synkron lyd|Multiroom • Synchroner Ton|Multirum • Synkroniserat ljud
Hovedenhed|Hauptgerät|Huvudenhet
Følger|Folgegerät|Följer
I gruppen|In der Gruppe|I gruppen
Ikke i denne gruppe|Nicht in dieser Gruppe|Inte i gruppen
Gruppestatus|Gruppenstatus|Gruppstatus
Afspilning|Wiedergabe|Uppspelning
↻ Opdatér gruppestatus|↻ Gruppenstatus aktualisieren|↻ Uppdatera gruppstatus
＋ Tilføj valgte|＋ Auswahl hinzufügen|＋ Lägg till valda
− Fjern valgte|− Auswahl entfernen|− Ta bort valda
Opløs gruppen|Gruppe auflösen|Dela upp gruppen
Lydstyrke %|Lautstärke %|Volym %
Anvend på valgte|Auf Auswahl anwenden|Använd på valda
Hele gruppen|Ganze Gruppe|Hela gruppen
Gem gruppe|Gruppe speichern|Spara grupp
Lyd og enhedsindstillinger|Ton- und Geräteeinstellungen|Ljud- och enhetsinställningar
Lydkilde|Audioquelle|Ljudkälla
Netværk|Netzwerk|Nätverk
Optisk|Optisch|Optisk
Skift lydkilde|Audioquelle wechseln|Byt ljudkälla
Anvend EQ|EQ anwenden|Använd EQ
Opdatér enhedsinfo og EQ|Geräteinfo und EQ aktualisieren|Uppdatera enhetsinfo och EQ
Grafisk 10-bånds EQ og egne profiler|Grafischer 10-Band-EQ und Profile|Grafisk 10-bands EQ och profiler
Musiktjenester|Musikdienste|Musiktjänster
Åbn tjeneste|Dienst öffnen|Öppna tjänst
WiiM-enheder på dit lokale netværk|WiiM-Geräte im lokalen Netzwerk|WiiM-enheter på lokalt nätverk
↻  Søg efter WiiM-enheder|↻  WiiM-Geräte suchen|↻  Sök efter WiiM-enheter
Udvidet søgning på lokalnettet|Erweiterte Netzwerksuche|Utökad nätverkssökning
＋  Tilføj IP-adresse manuelt|＋  IP-Adresse manuell hinzufügen|＋  Lägg till IP-adress manuellt
Skjul til proceslinjen|In Infobereich ausblenden|Dölj till systemfältet
Genfind automatisk ved forbindelsesfejl|Automatisch neu verbinden|Återanslut automatiskt
Sprog / Language|Sprache / Language|Språk / Language
Anvend sprog / Apply language|Sprache anwenden|Använd språk
Sprog ændret|Sprache geändert|Språk ändrat
Farvetema|Farbthema|Färgtema
Mintgrøn|Mintgrün|Mintgrön
Blå|Blau|Blå
Lilla|Violett|Lila
Gem tema|Thema speichern|Spara tema
Genstart appen for at anvende temaet.|App neu starten, um das Thema anzuwenden.|Starta om appen för att använda temat.
Søg efter opdateringer|Nach Updates suchen|Sök efter uppdateringar
Søger efter opdateringer …|Suche nach Updates …|Söker efter uppdateringar …
Du har den nyeste udgivelse|Du hast die neueste Version|Du har den senaste versionen
Ny version: |Neue Version: |Ny version: 
Opdatering|Update|Uppdatering
Hent DEB-filen i browseren og installér den. Fortsæt?|DEB im Browser herunterladen und installieren. Fortfahren?|Hämta DEB-filen i webbläsaren och installera den. Fortsätta?
Kunne ikke hente udgivelser: |Versionen konnten nicht geladen werden: |Kunde inte hämta utgåvor: 
Mine afspilningslister|Meine Wiedergabelisten|Mina spellistor
Træk musikfiler eller mapper hertil|Musikdateien oder Ordner hier ablegen|Dra musikfiler eller mappar hit
Træk og slip kræver tkdnd|Drag & Drop benötigt tkdnd|Dra och släpp kräver tkdnd
Eksportér favoritter|Favoriten exportieren|Exportera favoriter
Importér favoritter|Favoriten importieren|Importera favoriter
Erstat eksisterende liste?|Vorhandene Liste ersetzen?|Ersätt befintlig lista?
Nogle musikfiler mangler|Einige Musikdateien fehlen|Några musikfiler saknas
Slet valgt liste?|Ausgewählte Liste löschen?|Ta bort vald lista?
Gem aktuel liste|Aktuelle Liste speichern|Spara aktuell lista
Åbn liste|Liste öffnen|Öppna lista
Slet liste|Liste löschen|Ta bort lista
Favoritter eksporteret|Favoriten exportiert|Favoriter exporterade
Favoritter importeret|Favoriten importiert|Favoriter importerade
Fejl: |Fehler: |Fel: 
Nummer |Titel |Låt 
 af | von | av 
 stationer| Sender| stationer
 musikfiler på listen| Musikdateien in der Liste| musikfiler i listan
Afspilning på denne pc|Wiedergabe auf diesem PC|Uppspelning på den här datorn
Afspiller på denne pc …|Wiedergabe auf diesem PC …|Spelar på den här datorn …
Afspilning stoppet|Wiedergabe gestoppt|Uppspelning stoppad
Afspil / pause|Wiedergabe / Pause|Spela / pausa
Miniafspiller|Miniplayer|Minispelare
Afslut program|Programm beenden|Avsluta program
Find logo til valgt station|Logo für Sender suchen|Hitta logotyp för vald station
Vælg logobillede …|Logo wählen …|Välj logotyp …
Find musikservere (DLNA)|Musikserver finden (DLNA)|Hitta musikservrar (DLNA)
Tilbage|Zurück|Tillbaka
Titel / mappe|Titel / Ordner|Titel / mapp
Kunstner|Künstler|Artist
Åbn / afspil valgt|Auswahl öffnen / spielen|Öppna / spela vald
Musik|Musik|Musik'''.splitlines():
    key,de,sv=line.split('|'); DE[key]=de; SV[key]=sv

def tr(text):
    if LANGUAGE=='da': return text
    return {'de':DE,'sv':SV}.get(LANGUAGE,{}).get(text,EN.get(text,text))

EN['Hent logoer automatisk']='Download logos automatically'
DE['Hent logoer automatisk']='Logos automatisch laden'
SV['Hent logoer automatisk']='Hämta logotyper automatiskt'
EN.update({'Systemlyd':'System volume','Systemlyd ikke tilgængelig':'System volume unavailable'})
DE.update({'Systemlyd':'Systemlautstärke','Systemlyd ikke tilgængelig':'Systemlautstärke nicht verfügbar'})
SV.update({'Systemlyd':'Systemvolym','Systemlyd ikke tilgængelig':'Systemvolym saknas'})
EN.update({'PC · FREKVENSSPEKTRUM':'PC · FREQUENCY SPECTRUM','LYDGRAFIK':'VISUALIZER','ANIMATION':'ANIMATION'})
DE.update({'PC · FREKVENSSPEKTRUM':'PC · FREQUENZSPEKTRUM','LYDGRAFIK':'VISUALISIERUNG'})
SV.update({'PC · FREKVENSSPEKTRUM':'PC · FREKVENSSPEKTRUM','LYDGRAFIK':'LJUDGRAFIK'})
for key,en,de,sv in [
    ('Søjler','Bars','Balken','Staplar'),('Spejl','Mirror','Spiegel','Spegel'),
    ('Bølger','Waves','Wellen','Vågor'),('Lysprikker','Dots','Lichtpunkte','Ljuspunkter'),
    ('Fuldskærm','Fullscreen','Vollbild','Helskärm'),
    ('Luk fuldskærm','Exit fullscreen','Vollbild beenden','Avsluta helskärm'),
    ('Hent sanginfo og covers via DR, iTunes og MusicBrainz','Find songs and artwork via DR, iTunes and MusicBrainz','Titel und Cover über DR, iTunes und MusicBrainz','Låtar och omslag via DR, iTunes och MusicBrainz')]:
    EN[key]=en
    DE[key]=de
    SV[key]=sv
EN.update({'Afventer kunstner og sangtitel …':'Waiting for artist and title …','Onlineopslag er slået fra':'Online lookup is off','Søger efter albumcover …':'Looking for artwork …','Intet matchende cover · prøver igen':'No matching cover · retrying','Coveropslag mislykkedes · prøver igen':'Cover lookup failed · retrying'})
EN['Find manglende covers online med kunstner og titel']='Find missing covers online by artist and title'
DE['Find manglende covers online med kunstner og titel']='Fehlende Cover online nach Interpret und Titel suchen'
SV['Find manglende covers online med kunstner og titel']='Sök efter saknade omslag online med artist och titel'
for key,en,de,sv in [
    ('⏭ Næste sang','⏭ Next track','⏭ Nächster Titel','⏭ Nästa låt'),
    ('⏮ Forrige','⏮ Previous','⏮ Zurück','⏮ Föregående'),
    ('▶ Afspil','▶ Play','▶ Abspielen','▶ Spela'),
    ('Ⅱ Pause','Ⅱ Pause','Ⅱ Pause','Ⅱ Paus'),
    ('■ Stop','■ Stop','■ Stopp','■ Stopp')]:
    EN[key]=en
    DE[key]=de
    SV[key]=sv

for key,en,de,sv in [
 ('VU · Rav','VU · Amber','VU · Bernstein','VU · Bärnsten'),
 ('VU · Nat','VU · Night','VU · Nacht','VU · Natt'),
 ('Omdøb højttaler','Rename speaker','Lautsprecher umbenennen','Byt namn på högtalaren'),
 ('Ugyldigt navn','Invalid name','Ungültiger Name','Ogiltigt namn'),
 ('Ikke bekræftet','Not confirmed','Nicht bestätigt','Inte bekräftat'),
 ('Ikke tilgængelig på denne enhed','Unavailable on this device','Auf diesem Gerät nicht verfügbar','Inte tillgängligt på enheten'),
 ('Bas, diskant og balance','Bass, treble and balance','Bass, Höhen und Balance','Bas, diskant och balans'),
 ('Bas','Bass','Bass','Bas'),('Diskant','Treble','Höhen','Diskant'),('Gem','Save','Speichern','Spara'),
 ('Lyd gemt','Sound saved','Klang gespeichert','Ljud sparat'),
 ('Læser lydstyrke …','Reading volume …','Lautstärke wird gelesen …','Läser volym …'),
 ('Nogle rum er utilgængelige','Some rooms are unavailable','Einige Räume nicht erreichbar','Vissa rum är inte tillgängliga'),
 ('Lydstyrke i hvert rum','Room volumes','Raumlautstärke','Volym per rum'),
 ('Fælles lydstyrke bevarer forskellen mellem rummene','Group volume keeps the differences between rooms','Gruppenlautstärke erhält die Unterschiede zwischen Räumen','Gruppvolym bevarar skillnaden mellan rummen'),
 ('Fælles','Group','Gruppe','Grupp'),('Lydstyrketrin','Volume step','Lautstärkeschritt','Volymsteg'),
 ('Automatisk tjek ved opstart','Check automatically at startup','Beim Start automatisch prüfen','Kontrollera vid start'),
 ('Hent, kontrollér og åbn pakken til installation?','Download, verify and open the installer?','Paket herunterladen, prüfen und öffnen?','Hämta, kontrollera och öppna paketet?')]:
    EN[key]=en; DE[key]=de; SV[key]=sv
for key,en,de,sv in [
 ('Lydspektrum','Spectrum','Spektrum','Ljudspektrum'),
 ('Følg pc’ens lyd','Follow PC audio','PC-Audio folgen','Följ datorns ljud'),
 ('Animation','Animation','Animation','Animering'),('Fra','Off','Aus','Av')]:
    EN[key]=en; DE[key]=de; SV[key]=sv
