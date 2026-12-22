# Udgivelse af Home Audio Player 0.13.1

Repository: `Fupper19/WiiM-Play-Home` (navnet er indbygget i appens opdateringsfunktion).

## Før offentliggørelse

Det gamle WiiM-logo er erstattet af appens nye logo. Kontroller fortsat rettighederne til eventuelle tredjepartsbilleder. GPL-licensen omfatter ikke automatisk varemærker eller tredjepartslogoer. Appen er uofficiel. Bevar LICENSE, den oprindelige kildekode, kreditering og ændringshistorik. Skærmbillederne viser simuleret afspilning.

## 1. Repository (oprettet)

Repositoryet er https://github.com/Fupper19/WiiM-Play-Home. Beskrivelse: `Unofficial WiiM controller for Linux Mint with radio, local music, multiroom and PC playback.` README og licens er inkluderet.

## 2. Upload filerne

Udpak GitHub-ZIP-filen. Upload indholdet af mappen (ikke selve ZIP-filen), så README.md og LICENSE ligger i roden. Mapper som home, docs, packages og ui skal beholde deres struktur. Via web: åbn [Upload files](https://github.com/Fupper19/WiiM-Play-Home/upload/main), træk alle udpakkede filer og mapper ind, og vælg Commit changes. Med Git: klon det eksisterende repository, kopiér alle udpakkede filer (inklusive .gitignore) ind i klonen uden at overskrive .git, og kør `git add .`, `git commit -m "Publish Home Audio Player 0.13.1"`, `git push`.

## 3. Opret en release

Gå til Releases → Draft a new release. Opret tag `v0.13.1` fra main. Titel: `Home Audio Player 0.13.1`. Indsæt releasebeskrivelsen fra RELEASE-NOTES.md og vedhæft disse tre filer fra packages:

- `wiimplay-home_0.13.1-1_all.deb`
- `wiimplay-home-0.13.1.tar.gz`
- `SHA256SUMS`

Markér den som en almindelig stabil release (ikke prerelease), og tryk Publish release, når rettighederne til billederne er afklaret.

## 4. Opdateringsfunktionen

Fremtidige stabile releases skal følge samme navngivning: eksempelvis tag `v0.14.0` og vedhæftet `wiimplay-home_0.14.0-1_all.deb`. Det er ikke tilstrækkeligt at lægge en DEB i repositoryet; den skal være vedhæftet en GitHub Release. Under Indstillinger → Søg efter opdateringer åbner appen den nyere DEB til download. Installationen sker med pakkeinstallationsprogrammet. Version 0.13.1 vil ikke foreslå sig selv som opdatering.

