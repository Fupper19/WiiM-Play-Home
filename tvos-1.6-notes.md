# Home Audio Player 1.6 for Apple TV

**Free, independent WiiM controller · tvOS 17 or newer.** This stable distribution uses the exact IPA tested by HDUUS on Apple TV with tvOS 18.6. No new app code or rebuild. The app itself may still show “1.6 Beta”; the release is version 1.6. No automatic app update checks.

## Dansk

- Internet-radio, favoritter, sangtitel, kunstner og albumcover, når oplysninger er tilgængelige.
- Fuldskærm med næste/forrige radiokanal og flere lydvisualiseringer.
- WiiM-visning med automatisk valg af aktivt rum eller manuelt valg. Multirum, EQ, lydbalance og enhedsnavne afhænger af WiiM-firmware.
- Musik fra DLNA og SMB (SMB-filer afspilles på Apple TV), kø, spillelister, shuffle og gentagelse.
- Lydkvalitet og indgang vises, når enheden leverer oplysninger. Lydgrafik er markeret LIVE eller DEMO.

### Installation med Sideloadly

1. Hent [IPA-filen](https://github.com/Fupper19/WiiM-Play-Home/releases/download/tvos-1.6/Home-Audio-Player-tvOS-1.6-unsigned.ipa) på din Mac.
2. Hent [Sideloadly](https://sideloadly.io/) fra det officielle websted. Par Apple TV med Mac på samme netværk, og vælg Apple TV i Sideloadly.
3. Vælg IPA-filen, log ind med din Apple-konto i Sideloadly, og gennemfør signering og installation. Følg værktøjets eventuelle anvisninger om udviklertilstand.
4. Start Home Audio Player, og vælg Find enheder. Vælg din WiiM.

Testet af HDUUS på tvOS 18.6. En gratis Apple-udviklersignatur kan have kort gyldighed og kræve ny signering; afhænger af Apple-konto og installation.

### Installation med KodiTVBox

Jeg har tidligere brugt KodiTVBox til at signere og installere appen på Apple TV. **KodiTVBox koster penge**. Se [opsætningsvejledningen](https://www.koditvbox.tv/setup-guide/) og kontrollér understøttelse af egne IPA-filer og din tvOS-version før køb. Brug den direkte HTTPS-adresse til IPA-filen i tjenestens installation af egne apps:

```
https://github.com/Fupper19/WiiM-Play-Home/releases/download/tvos-1.6/Home-Audio-Player-tvOS-1.6-unsigned.ipa
```

Selve appen er gratis. IPA-filen er usigneret og kræver signering. Dette er ikke en App Store-udgivelse. Version 1.6 er brugertestet på tvOS 18.6; alle modeller, firmwarevarianter og funktioner er ikke særskilt verificeret.

## English

Radio, favorites, artwork and track information, fullscreen previous/next station controls, visualizers, WiiM room display, compatible multiroom controls, EQ, balance, rename, LAN music, shuffle and repeat. Availability of artwork, audio measurements, audio quality and device settings depends on the stream and receiver.

**Sideloadly:** Download the IPA to your Mac, install Sideloadly from its official website, pair your Apple TV on the same network, select your Apple TV and the IPA, and sign/install using your Apple account. Follow any developer-mode prompts. Free account signing may expire and require renewal.

**KodiTVBox:** A paid third-party service. Check current compatibility and support for custom IPA files before subscribing. Paste the direct HTTPS IPA link above into the custom-app installation workflow and follow its signing instructions.

This is an unsigned IPA, not an App Store release. No automatic app updates. Report issues with Apple TV model, tvOS version and WiiM firmware. The previous beta remains available.

## Credits and source

Original WiiM Play: Scott Shumate (ShumaTech). Further development: HDUUS in collaboration with ChatGPT. GPL-3.0-or-later; unofficial and independent of WiiM/Linkplay. Corresponding source: [tested commit](https://github.com/Fupper19/WiiM-Play-Home/tree/947579dcc78ddb89a8e8bfc789f15e06054d8467/tvos). SHA256SUMS included. SMB dependency notices are included in the IPA.
