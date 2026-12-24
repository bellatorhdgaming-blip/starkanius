# Redesign av draktene – utkast til diskusjon

Utkast fra Claude, 24.12.2026. Ikke godkjent. Bilde av dagens drakter: `docs/textures/forhandsvisning-3d-drakter.png`.

**Tolkning:** «Redesign» gjelder her utseendet på draktene og blokkene, fordi Fredrik viste til Blockbench-wikien. Evner, tall og fremgang endres ikke.

## Hva som er galt i dag

Sjekket i `tools/textures/gen_suits.py` og på bildet.

| Problem | Årsak | Rådet i Blockbench-wikien |
|---|---|---|
| Draktene ser ut som malte klosser | 21 bokser per drakt, og ingen er skråstilt | Formen skal komme fra modellen. Skråflater lages ved å rotere én boks, ikke med trappetrinn |
| Mark II og III er samme drakt i to farger | Felles geometri og felles malefunksjon | Omrisset må kunne kjennes igjen |
| Ansiktet er en flat plate med øyne og strek | Hele masken er én boks på 6×6 | Få elementer, men de viktige formene må med |
| Pikslene har ulik størrelse | Hjelmen blåses opp med 0,65, så 8 piksler dekker 9,3 enheter. Skulder og hanske ligger på skjeve mål (0,6) | Unngå blandet pikselstørrelse. Svak oppblåsing er greit |
| Flatene virker skitne | Tilfeldig støy på hver piksel, og lys/mørk kant på alle bokser | Unngå støy og «pillow shading». Hver piksel skal ha en grunn |
| Fargene er flate | Skyggene er samme farge, bare mørkere | Skift også fargetone mellom lys og skygge |
| Hjelmen åpnes ved at masken forsvinner | Bytter til en tekstur med hull | Egen del med dreiepunkt, så den kan vippes |
| Maskinene er rene kuber | Vanlige blokkmodeller uten egne former | Samme prinsipper som over |

## Hva Palladium 5.0.1 støtter

Lest ut av jar-filen. Ikke prøvd i spillet ennå.

- Modell-lagene er vanlig Bedrock-geometri. Filene i `palladium/model_layers/suit/` skal derfor kunne åpnes i Blockbench.
- Bein kan ha forelder, dreiepunkt og rotasjon. Bokser har også felt for rotasjon, speiling og UV per flate.
- `overrides` på et render-lag flytter, roterer eller skalerer navngitte deler med MoLang.
- `thruster` er et eget render-lag med flammer på armer og bein. Vi bruker det ikke.
- Render-lag kan ha betingelser og overganger.
- Render-laget får selve draktdelen i konteksten, så fargene fra oppgave 6 bør virke. Må bekreftes i spillet.

## Forslag

### Arbeidsmåte

Skriptet er fortsatt kilden. Blockbench brukes til å se på modellen, måle og prøve ideer, og endringene føres tilbake til skriptet. Da virker fargekanalene, stilene og Mark-variantene som før, og regelen i `CLAUDE.md` holder.

Alternativet er å modellere i Blockbench og la skriptet lese filene. Det gir friere former, men noen må tegne hver drakt for hånd, og regelen må endres.

### Regler for alle drakter

1. Omrisset skal kjennes igjen i svart silhuett, forfra og fra siden.
2. Målet er 40 bokser per drakt, og 55 er taket. Skråflater er roterte deler, aldri trapper. Bolter og nagler males.
3. Én piksel er én enhet. Hele tall i størrelsene, og oppblåsing på høyst 0,5.
4. Tre nyanser per farge: lys, mellom og skygge. Malbare flater får nøytrale lyshetstrinn, og bare detaljlaget får skiftet fargetone (se vurderingen under). Ingen tilfeldig støy. Mark I får rust på faste steder.
5. Ingen flater i samme plan, så de ikke flimrer.
6. Felles grenser for hals, håndledd, midje og ankler, så deler fra ulike drakter kan blandes.
7. De fire malelagene og navnene i `SuitStyles` beholdes. Verkstedet og oppgraderinger påvirkes ikke.

### Kjennetegn per drakt

Målene og vinklene i `redesign-svar-fra-gpt.md`, punkt 3, er startverdier. Testen er å male alle draktene grå: de skal fortsatt kunne skilles.

| Drakt | Form |
|---|---|
| Mark I | Hjemmesveiset og skjev. Ulike skuldre, skrå ansiktsplate, tung rygg, flammekaster på høyre underarm |
| Mark II | Blank flyprototype. Runde skuldre, flapper på ryggen, mansjetter og mange synlige skjøter |
| Mark III | Referansedrakten. Delt bryst som stikker frem på midten, skrå skulderpanser, kinnplater og gullmaske |
| Mark V | Foldbare segmenter: tre overlappende brystbånd, sideplater på underarmene, delte legger, ingen skulderplater |
| Mark VI | Skarpere enn Mark III: V-formet bryst, doble skulderplater, ryggpaneler og trekantet reaktor |

Hjelmen får flest bokser: panne, midtplate, kinn, hake og ører, med øynene i en mørk fordypning.

### Bevegelse

- **Første runde:** masken vipper opp over pannen når hjelmen åpnes.
- **Senere:** flapper på ryggen og dyseflammer under flyging. Dreiepunktene legges inn med en gang.

### Blokker

Fabricator, generator, ladebenk og draktverksted får egne former i stedet for kuber. Dette blir en egen delplan når draktene er godkjent.

## Rekkefølge

1. **Fullfør oppgave 7** i plan 2. Den ligger halvferdig og uten commit.
2. **Prøvestykke: Mark III-hjelmen.** Skråflater, maling, spillerhud og åpning testes i spillet.
3. **Hele Mark III** som referansedrakt. Godkjennes av Fredrik i spillet, også i førsteperson og med maling.
4. **Mark I og II.**
5. **Mark VI og V** (oppgave 8 og 9) lages rett i ny stil.
6. **Samlet kontroll** av alle fem.
7. **Flapper og dyseflammer**, så blokkene som egen delplan. Deretter plan 3.

## Sjekket i koden (Palladium 5.0.1)

Lest ut av jar-filen. Virkningen i spillet må fortsatt bekreftes med prøvestykket.

| Spørsmål | Svar |
|---|---|
| Kan enkeltbokser roteres? | Ja. Palladium lager en egen del for hver rotert boks |
| Vises drakten i førsteperson? | Ja, render-laget har egen tegning av armen |
| Støttes smale armer? | Ja. Modell og tekstur kan angis separat for brede og smale armer. Vi har bare én i dag |
| Kan masken bevege seg gradvis? | Ja, men det trengs litt Java. Palladium har en åpningstimer på itemet, men ingen ferdig MoLang-spørring for den. En egen kan registreres. I dag er åpningen uten varighet |
| Flimrer malelagene? | Ikke avklart. Må ses i spillet |

`gen_suits.py` tegner bare rette bokser i forhåndsvisningen. Den må utvides med roterte deler, og med små bilder på 32, 64 og 128 piksler.

## Vurdering av GPT-svaret

Hele svaret: `redesign-svar-fra-gpt.md`.

| Punkt | Vurdering |
|---|---|
| Skriptet er kilden, Blockbench er arbeidsverktøy | Tatt inn, likt utkastet |
| Tak på 55 i stedet for 40 bokser | Tatt inn. 40 er fortsatt målet |
| Hel Mark III godkjennes før de andre | Tatt inn. Feil i kropp og maling oppdages før de kopieres |
| Større forskjell på Mark V og Mark VI | Tatt inn. Utkastet var for forsiktig |
| Bare masken beveger seg i første runde | Tatt inn |
| Felles grenser mellom deler, bevegelsestest og førsteperson | Tatt inn |
| Små forhåndsvisninger | Tatt inn |
| Fargerampene med kraftig fargeskift | **Avvist på malbare flater.** Spillerens farge ganges med teksturen. Regnet ut med blå maling blir gullrampen `#3c44aa` → `#363136` → `#231826`, altså nesten svart. Rampene kan brukes i detaljlaget, og mellomtonene kan bli nye standardfarger |
| Ikke bygge en avansert egen 3D-viser | Tatt inn. Bare rotasjon legges til |
| Blokkene som egen delplan | Tatt inn |

## Fredrik må velge

1. Gjelder redesignet utseendet på draktene, slik det er tolket her, eller også noe annet?
2. Skal draktene følge filmenes formspråk, oversatt til Minecraft? Claude og GPT anbefaler det.
3. Skal redesignet komme før Mark VI og Mark V? Claude og GPT anbefaler det.
4. Er det greit at skriptet fortsatt er kilden, og at Blockbench brukes til å se og prøve?

## Avgjort

Ingenting ennå.
