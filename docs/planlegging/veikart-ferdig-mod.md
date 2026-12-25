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

| Nr. | Del | Status |
|---|---|---|
| 1 | Plan 2b: hele Mark III, så Mark I og II | Hjelmen ferdig |
| 2 | Lyder med fri lisens | |
| 3 | Plan 2, oppgave 8 og 9: Mark VI og Mark V | |
| 4 | Plan 2: helhetlig gjennomgang og fikse-runde | |
| 5 | Plan 3a: draktoverføring, akselerator, T3, Mark VII | |
| 6 | Plan 3b: verkstedreaktor | |
| 7 | Plan 3c: Mark XLII, Hulkbuster, Veronica | |
| 8 | Plan 4: T4, nanitter, Mark L og LXXXV | |
| 9 | Plan 5: Vision, hjelper, byggemodus | |
| 10 | Tutorial: håndbok i spillet og en guide i `docs/` | |
| 11 | Former på blokkene, flapper og dyseflammer | |
| 12 | Sluttgjennomgang | |

## Tutorial

En håndbok som gjenstand i spillet, på norsk og engelsk. Den forklarer og gir ingen oppdrag eller belønninger, fordi designet sier nei til quests. Samme innhold legges i `docs/spillerguide.md`.

## Lyder

- Bare CC0 eller tilsvarende fri lisens. Ingen lyder hentet fra filmene.
- Kilde, lisens og filnavn føres i `docs/lydkilder.md`.
- Alle lyder får undertekst på begge språk.
