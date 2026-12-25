# Planlegging med Claude og GPT

Claude og GPT deler ikke minne. Alt de skal vite om hverandre, må stå i denne mappen.

## Hvem gjør hva

| Rolle | Ansvar |
|---|---|
| Fredrik | Bestemmer. Bare hans valg flyttes til «Avgjort». |
| GPT | Finner hull, foreslår alternativer og utfordrer utkastet. |
| Claude | Skriver utkastet, sjekker det mot koden og lager den endelige planen. |

## Arbeidsgang

1. Claude skriver et utkast: `plan-3-utkast.md`.
2. GPT får `GPT-brief.md` og svarer i formatet som står der.
3. Svaret lagres som `plan-3-svar-fra-gpt.md`. Codex kan skrive filen selv. Fra ChatGPT limes svaret inn til Claude.
4. Claude går gjennom hvert punkt og skriver «tatt inn» eller «avvist» med grunn i utkastet.
5. Fredrik svarer på det som står igjen under «Åpne spørsmål».
6. Claude skriver den endelige planen i `docs/superpowers/plans/`.

## Regler

- Designdokumentet (`docs/superpowers/specs/2026-12-14-stark-fusion-design.md`) er bindende. Forslag som bryter med det, merkes «ENDRER DESIGNET» og må godkjennes av Fredrik.
- Bare én av dem endrer kode om gangen. Under planlegging endres bare filer i denne mappen.
- Ingen finner på API-er. Er noe usikkert i Palladium eller NeoForge 26.1.2, skrives det som «må sjekkes i koden».

## Status 25.12.2026

- **Fredrik har gitt fullmakt til å bygge hele modden ferdig.** Se `veikart-ferdig-mod.md`. Den går foran rekkefølgen under.

## Status 24.12.2026

- Plan 1 er ferdig. I plan 2 er oppgave 1–6 ferdige.
- **Oppgave 7 (draktverkstedet) er påbegynt, men ikke committet.** Java-klassene, skjermen, testfilen, blokkmodellen og teksturene finnes. Språktekster, blockstate, oppskrift og loot-tabell mangler, og skjermen er ikke registrert i klienten. Den er ikke bygget eller testet i denne gjennomgangen.
- `gen_textures.py` har også skrevet mange eksisterende teksturer på nytt. Alle 27 er sjekket 24.12: pikslene er like, så de skal ikke committes.
- Oppgave 8 (Mark VI), oppgave 9 (Mark V-kofferten) og sluttgjennomgangen gjenstår.
- **Redesign av draktene:** utkastet (`redesign-utkast.md`) er vurdert av GPT og venter på Fredriks valg. Forslaget er å bygge det mellom oppgave 7 og 8.
- **Plan 3:** GPT har svart, og svaret er vurdert i `plan-3-utkast.md`. Venter på Fredriks valg.
- Plan 3 kan planlegges nå, men bygges først når plan 2 er ferdig og spilt.
