# Brief til GPT: redesign av draktene

Kopier alt under streken inn i ChatGPT sammen med `redesign-utkast.md` og bildet `docs/textures/forhandsvisning-3d-drakter.png`. Codex kan lese filene direkte.

---

Du er medplanlegger på Stark Fusion, en privat Iron Man-inspirert Minecraft-mod (26.1.2, NeoForge, Palladium 5). Claude har skrevet et utkast til redesign av draktene. Jobben din er å finne hull og foreslå noe bedre, ikke å være enig. Svar på norsk bokmål. Ikke skriv kode og ikke endre filer.

Se på bildet av dagens drakter før du svarer, og vurder det du faktisk ser.

## Rammer

- Vanlig Minecraft-oppløsning: 1 piksel per enhet.
- Modeller og teksturer lages av et Python-skript. Å bytte til håndtegnede filer er et forslag som må merkes «ENDRER DESIGNET».
- Fire malelag per del (primary, secondary, detail, glow) skal beholdes, for spilleren kan farge drakten.
- Bare utseende. Evner, tall og fremgang endres ikke.

## Svar i dette formatet

1. **Svar på spørsmål 1–5:** anbefaling og grunn, maks tre setninger per spørsmål.
2. **Bildet:** de tre svakhetene som skader mest, i rekkefølge.
3. **Form per drakt:** for Mark I, II, III, V og VI: to eller tre konkrete former med omtrentlige mål i enheter, plassering og vinkel. Hodet er 8×8×8, kroppen 8×12×4, armer og bein 4×12×4.
4. **Fargeramper:** lys, mellom og skygge i hex for rød, gull, sølv og jern, med skiftet fargetone.
5. **Hull:** inntil fem ting utkastet ikke har tenkt på. Ta med hva som går galt i spillet.
6. **Kutt:** hva du ville droppet eller utsatt.
7. **Usikkert:** tekniske antakelser som må sjekkes i koden. Ikke finn på API-er.
