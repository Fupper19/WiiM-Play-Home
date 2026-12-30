**[Hent Home Audio Player 1.5 Beta til Apple TV](https://github.com/Fupper19/WiiM-Play-Home/releases/download/tvos-1.5-beta/Home-Audio-Player-tvOS-1.5-beta-unsigned.ipa)** · tvOS 17 eller nyere · Usigneret IPA

## Sådan får jeg appen på mit Apple TV

**KodiTVBox koster penge.** Tjenesten kræver et [betalt abonnement pr. enhed](https://www.koditvbox.tv/setup-guide/). Selve IPA-filen er gratis at hente fra GitHub.

Jeg bruger selv **KodiTVBox** til at få Home Audio Player på mit Apple TV. Jeg bruger det direkte HTTPS-link til IPA-filen fra GitHub og følger trinnene i min KodiTVBox-opsætning for at signere og installere appen.

Hvis din opsætning understøtter installation fra et link, kan du kopiere denne adresse direkte. Du behøver ikke logge ind på GitHub.

```text
https://github.com/Fupper19/WiiM-Play-Home/releases/download/tvos-1.5-beta/Home-Audio-Player-tvOS-1.5-beta-unsigned.ipa
```

IPA-filen skal signeres, før Apple TV kan installere den. KodiTVBox’ tidligere offentlige signeringsside er lukket. Tjek, at din opsætning understøtter egne IPA-filer, før du køber et abonnement.

## Nyt i 1.5 Beta

- Hjem har fået stort cover, sangtitel og kunstner ved siden af afspilningsknapperne.
- Vælg mellem seks lydgrafikker, herunder analoge VU-metre i ravfarver eller nattema. LIVE viser målt lyd, mens DEMO viser en animation.
- I fuldskærm kan du skifte nummer, sætte på pause og stoppe.
- Ved DLNA-afspilning fortsætter musikken automatisk gennem de indlæste numre i mappen. Du kan også vælge en kompatibel DLNA-afspiller som lydudgang.
- Appen søger dagligt efter opdateringer på GitHub, når den er aktiv. QR-koden åbner den nye udgivelse på din telefon. Du skal stadig signere og installere den nye IPA.

[Bygget og startet i tvOS-simulatoren](https://github.com/Fupper19/WiiM-Play-Home/actions/runs/52777607122). Denne beta mangler afprøvning på fysisk Apple TV med WiiM og DLNA.

![Startskærm i tvOS-simulatoren](https://github.com/Fupper19/WiiM-Play-Home/releases/download/tvos-1.5-beta/Home-Audio-Player-tvOS-1.5.png)
