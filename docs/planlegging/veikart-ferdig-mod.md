# Veikart til ferdig mod

Fredrik 25.12.2026: Claude og GPT bygger hele modden ferdig uten å stoppe for godkjenning mellom delene. Modden skal også få en tutorial og gratis lyder.

## Fullmakt og grenser

- Claude og GPT tar de åpne valgene. Anbefalingene i `redesign-utkast.md` og `plan-3-utkast.md` gjelder:
  - Bare T3 kurerer forgiftning helt.
  - Akseleratoren er en 9×9-ring.
  - Mark VII kalles innenfor 128 blokker.
  - Veronica deles med fysiske fjernkontroller.
- Fredriks test av hjelmen i spillet stopper ikke lenger byggingen. Tilbakemeldinger tas inn når de kommer.
- Alt skjer på `claude/stark-fusion-plan2`. Ingenting flettes til `main` uten at Fredrik sier det.
- Designdokumentet er fortsatt bindende.

## GPT i prosessen

1. **Plan:** Claude skriver planen. GPT leter etter hull før byggingen starter.
2. **Kode:** Når en plan er bygget, får GPT hele diffen og leter etter feil, i tillegg til Claudes gjennomgang.
3. **Vurdering:** Claude sjekker hvert GPT-funn mot koden og skriver «tatt inn» eller «avvist» med grunn i denne mappen.
4. GPT får teksten sendt inn. Bare Claude endrer kode, så de to ikke overskriver hverandre.

## Rekkefølge

Oppdatert 25.12.2026 etter at Fredrik godkjente alt i `nye-funksjoner.md`.

| Nr. | Del | Status |
|---|---|---|
| 1 | Plan 2b: Mark I–III i ny form | Ferdig, ikke sett i spillet |
| 2 | Lyder koblet til det som finnes | Ferdig, ikke hørt i spillet |
| 3 | Plan 2, oppgave 8 og 9: Mark VI, og Mark V med koffert som folder seg ut | |
| 4 | Plan 2c: monteringsplattform, HUD-oppstart, superheltlanding, presisjonssveving og små detaljer | |
| 5 | Plan 2: helhetlig gjennomgang og fikse-runde | |
| 6 | Plan 3a: draktstativ og trygg overføring, akselerator, T3, Mark VII | |
| 7 | Plan 3b: verkstedreaktor, verkstedet våkner, DUM-E | |
| 8 | Plan 3c: Mark XLII, Hulkbuster, Veronica | |
| 9 | Plan 3d: Hall of Armor, House Party, vaktmodus, Clean Slate, landingsbro | |
| 10 | Plan 3e: War Machine, Hydro, Stealth, Heartbreaker, Igor, Rescue, redningsgrep | |
| 11 | Plan 3f: Hammer-droner og Iron Monger | |
| 12 | Plan 4: T4, nanitter, Mark L og LXXXV | |
| 13 | Plan 5: Vision, hjelper, byggemodus | |
| 14 | FRIDAY, fjernstyring, Stark Expo og resten av pakke 6 | |
| 15 | Tutorial: håndbok i spillet og en guide i `docs/` | |
| 16 | Sluttgjennomgang | |

## Tutorial

En håndbok som gjenstand i spillet, på norsk og engelsk. Den forklarer og gir ingen oppdrag eller belønninger, fordi designet sier nei til quests. Samme innhold legges i `docs/spillerguide.md`.

## Lyder

- Bare CC0 eller tilsvarende fri lisens. Ingen lyder hentet fra filmene.
- Kilde, lisens og filnavn føres i `docs/lydkilder.md`.
- Alle lyder får undertekst på begge språk.

## Vurdering av GPTs forslag til plan 4 og 5

Hele svaret, med tutorial-kapitler og lydliste: `plan-4-5-svar-fra-gpt.md`.

| Punkt | Vurdering |
|---|---|
| Plan 4 i seks oppgaver, med patroner, nanotech-hus og valgfri reparasjonsreserve | Tatt inn. Tallene er startverdier |
| Mark L og LXXXV med samme budsjett og ulik kampstil | Tatt inn. Følger kravet om at drakter ikke skal gjøre hverandre verdiløse |
| Plan 5 delt i kropp (5a), arbeid og hjelper (5b) og byggemodus (5c) | Tatt inn |
| Håndbok med 20 kapitler, uten oppdrag | Tatt inn. Kapitlene skrives når delene er bygget, så de stemmer med modden |
| 30 lydhendelser | Laget 25.12, 31 filer. Må kobles til i spillet |
| Fasing: gå tilbake til siste trygge posisjon | Tatt inn |
| Test med to klienter | Kan ikke gjøres av Claude alene. Fredrik og en venn må prøve det |
| API-støtte i Palladium | Ikke sjekket av GPT. Claude sjekker før hver delplan |

## Neste steg

1. Når Mark I–III er ferdige: Claude-gjennomgang, og GPT-gjennomgang av hele diffen for plan 2b.
2. Koble til lydene som passer det som finnes: hjelm, fabricator, generator, flyging, våpen og JARVIS. Undertekster på begge språk.
3. Oppgave 8 og 9 i plan 2, så den helhetlige gjennomgangen.
4. Skriv plan 3a, få GPTs vurdering, og bygg.
