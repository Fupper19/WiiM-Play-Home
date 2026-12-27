# Home Audio Player 0.16.6 på GitHub

Linux-koden ligger under [linux](https://github.com/Fupper19/WiiM-Play-Home/tree/main/linux). Installationspakken og kildearkivet ligger i [packages](packages/). Udgivelsen har tagget [v0.16.6](https://github.com/Fupper19/WiiM-Play-Home/releases/tag/v0.16.6).

## Kontrol af pakken

Kør i linux/packages på den version, filerne stammer fra.

```bash
sha256sum -c SHA256SUMS
dpkg-deb -f wiimplay-home_0.16.6-1_all.deb Package Version Architecture
```

Appens opdateringsfunktion leder efter en stabil GitHub-udgivelse med et versionsnummer som v0.16.6 og den tilhørende DEB-fil. Versionsnummeret i pakken skal passe til tagget. Bevar projektets licens, logooplysninger og kreditering ved nye udgivelser.
