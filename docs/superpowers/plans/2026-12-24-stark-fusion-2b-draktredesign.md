# Stark Fusion – Plan 2b: Redesign av draktene

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Mark I, II og III får egne former med skråflater, rene farger og en maske som vipper opp. Mark VI og V lages deretter i samme stil (oppgave 8 og 9 i plan 2).

**Architecture:** `tools/textures/gen_suits.py` er fortsatt kilden. Den utvides med roterte bokser, underdeler med dreiepunkt og geometri per Mark. Masken er en egen del som dreies av en MoLang-spørring, og de fire malelagene er uendret.

**Tech Stack:** Python 3.12 + Pillow (`unittest`), Java 25, NeoForge 26.1.2, Palladium 5.0.1 (Bedrock-geometri, `overrides`, MoLang).

**Spec:** `docs/planlegging/redesign-utkast.md`. Mål og vinkler: `docs/planlegging/redesign-svar-fra-gpt.md`, punkt 3.

**Bekreftet av Fredrik 24.12.2026:** filmenes formspråk tilpasset Minecraft, og skriptet er kilden.

## Global Constraints

- Bare utseende. Evner, tall, moduler, oppskrifter og lagring endres ikke.
- Målet er 40 bokser per drakt, og 55 er taket.
- Én piksel er én enhet: hele tall i boksstørrelser, `inflate` høyst 0,5.
- Skråflater er roterte deler, aldri trapper. Bolter og nagler males.
- Malbare flater (`primary`, `secondary`) har tre nøytrale lyshetstrinn: lys 1,0, mellom 0,9 og skygge 0,62 ganger standardfargen / 0,9. Fargeskift brukes bare i `detail`.
- Ingen tilfeldig støy, og ingen automatisk lys/mørk kant rundt hver boks.
- Lag-id-ene i `SuitStyles` beholdes: `stark_fusion:suit/<mark>_<piece>_{primary,secondary,detail,glow}`.
- Ingen håndtegnede filer. All kunst kommer fra skriptet.
- `CLAUDE.md`, `AGENTS.md` og 27 pikselidentiske PNG-er fra `gen_textures.py` committes ikke sammen med dette.

## Review Focus

- **Hjelmen åpnes og lukkes raskt igjen:** masken skal snu fra der den er, eller hoppe til riktig endestilling. Den skal aldri bli stående halvåpen. → oppgave 1
- **Åpen hjelm på stativ, eller på en skapning uten spiller:** spørringen skal gi 0 eller 1, ikke feile. → oppgave 1
- **Malt drakt:** blå maling skal gi blå flater i alle tre lyshetstrinn, ikke grått eller svart. → oppgave 1
- **Blandede deler, for eksempel Mark I-bryst med Mark III-hjelm:** ingen hull i hals, midje eller ankler. → oppgave 3
- **Spiller med smale armer:** ingen glipe mellom arm og panser. → oppgave 2

---

### Task 1: Prøvestykke – Mark III-hjelmen

**Files:**
- Create: `tools/textures/test_gen_suits.py`, `src/main/java/net/starkfusion/client/SuitMoLangQueries.java`, `src/main/java/net/starkfusion/logic/HelmetOpenProgress.java`, `src/test/java/net/starkfusion/logic/HelmetOpenProgressTest.java`
- Modify: `tools/textures/gen_suits.py`, `suit_set/mark_3.json` og ressursene for `mark_3_helmet` (genereres), `StarkFusion`-klientregistreringen, `SuitSetGameTests.java`

**Interfaces:**
- Produces, Python:
  - `Cube(bone, origin, size, inflate, part, pivot=None, rotation=(0, 0, 0))`, der rotasjonen er grader som i Bedrock.
  - `SUB_BONES = {"visor": ("head", (0, 30, -4))}`: underdel → forelder og dreiepunkt. Skrives som `parent` og `pivot` i modellen.
  - `GEOMETRY = {mark: funksjon -> slots}` i stedet for `suit_geometry(bulky)`. Mark I og II, og resten av Mark III, beholder dagens bokser.
  - `RAMP = {"light": 1.0, "mid": 0.9, "shadow": 0.62}` for Mark III-hjelmen.
- Produces, Java:
  - `HelmetOpenProgress.of(int timer, int duration, boolean opened) -> float`, 0–1. Med varighet ≤ 0 gir den 0 eller 1.
  - MoLang-spørringen `stark_fusion.helmet_open()`, 0–1, registrert med `RegisterMoLangQueriesEvent`. Leser hodeplaggets `palladium:openable`.
- `palladium:openable` på Mark III-hjelmen får en varighet på 8 ticks. Lydene og animasjonen beholdes.
- De fire render-lagene for `mark_3_helmet` får `overrides` som vipper `head.visor` omtrent 90° opp og skyver den bakover, så masken ligger flatt oppå hjelmen med gullsiden opp når hjelmen er helt åpen. (Endret 24.12 etter at Fredrik så bildene: 100° uten forskyvning stakk ut som en skyggelue.) Teksturbyttet `_open` fjernes for Mark III.

**Form:** hjelmskall 8×8×8 (`inflate` 0,5) med åpning foran. På `visor`: panneplate 6×2×1, midtplate 4×5×1, to kinnplater på omtrent 2×4×1 innenfor åpningens bredde (x −3 til 3), smalere mot haken og hakeplate 4×2×1. Øreplater 1×3×3 sitter på skallet. Øynene er to lysende piksler hver i en mørk fordypning.

- [ ] **Step 1:** Skriv Python-tester:
  - `test_rotated_cube_is_written`: en rotert boks får `pivot` og `rotation` i modellen.
  - `test_visor_bone_has_head_parent`.
  - `test_whole_pixel_sizes`: alle størrelser i Mark III-hjelmen er heltall og `inflate` ≤ 0,5.
  - `test_paint_keeps_hue`: hver `primary`-piksel i Mark III-hjelmen ganget med `#3C44AA` har blått som største kanal.
  - `test_mark_1_and_2_unchanged`: modellfilene for Mark I og II er like før og etter kjøring.
- [ ] **Step 2:** Skriv JUnit `HelmetOpenProgressTest`: halvveis (4 av 8) gir 0,5, over varigheten gir 1, varighet 0 gir 0 eller 1 etter `opened`, og negativ timer gir 0.
- [ ] **Step 3:** Skriv GameTest `mark_three_helmet_opens_over_time` i `SuitSetGameTests`: hjelmen har varighet 8, `setOpened` slår om, og på nytt tilbake gir lukket.
- [ ] **Step 4:** Kjør testene → FAIL.
- [ ] **Step 5:** Implementer. Forhåndsvisningen må tegne roterte bokser og underdeler, og vise masken ved 0, 50 og 100 %. Legg til et ark med 32, 64 og 128 piksler høye bilder.
- [ ] **Step 6:** Se på forhåndsvisningen med standardfarger og med `--tint primary=#3C44AA`. Sammenlign med bildet i `docs/textures/`.
- [ ] **Step 7:** Kjør `python tools/textures/test_gen_suits.py` og `./gradlew test runGameTestServer` → PASS. Commit: «Mark III-hjelm: skråflater og maske som vipper».

**Godkjenning:** Fredrik ser hjelmen i spillet før oppgave 2: maling, åpning, flimring og eget hode med ytre hudlag.

---

### Task 2: Hele Mark III

**Files:**
- Modify: `tools/textures/gen_suits.py`, `tools/textures/test_gen_suits.py`, Mark III-ressursene (genereres)

**Interfaces:**
- Consumes: `Cube`, `GEOMETRY`, `RAMP` fra oppgave 1.
- Produces: `JOINTS`, felles grenser for hals (y 24), midje (y 12), håndledd (y 12) og ankel (y 5). `slim`-modell for brystplaten, 3 brede armer.

**Form:** delte brystplater 4×5×2 rotert 12° med midten lengst frem, skulderpanser 5×4×6 med 15° helling ut, reaktor med mørk innfatning og lyst sentrum, hansker, knær og støveltupper med egen dybde. Gull følger platekantene, ikke hele lemmer. Dreiepunkter for ryggflapper legges inn, uten bevegelse.

- [ ] **Step 1:** Skriv tester: `test_box_budget` (≤ 55), `test_pieces_meet_at_joints`, `test_slim_arms_are_three_wide`, og `test_no_coplanar_faces` (ingen synlige flater i samme plan mellom ulike bokser på samme bein).
- [ ] **Step 2:** Kjør → FAIL. Implementer. Se på forhåndsvisningen.
- [ ] **Step 3:** Kjør alt → PASS. Commit: «Mark III i ny form».

**Godkjenning:** Fredrik ser drakten i spillet: gå, snik, fly, bue, skjold og førsteperson.

---

### Task 3: Mark I og Mark II

**Files:** som oppgave 2, for `mark_1` og `mark_2`.

**Interfaces:**
- Consumes: `JOINTS`, `RAMP`, `SUB_BONES`.
- Produces: `suit_geometry`, `style_modern`, `BULKY` og `_open`-teksturene er borte. Alle Mark-er har egen geometri- og malefunksjon.

**Form:** etter tabellene i GPT-svaret, punkt 3. Mark I: skuldre 6×4×6 (10°) og 5×4×6 (5°), ansiktsplate 7×6×1 (10°), flammekaster 2×7×3 på høyre underarm, og rust på faste steder. Mark II: toppflate 4×2×5 og sideplate 2×3×5 (20°), ryggflapper 3×6×1 (5°), mansjetter 5×4×5 (8°).

- [ ] **Step 1:** Utvid testene fra oppgave 2 til alle tre. Legg til `test_silhouettes_differ`: silhuettene forfra og fra siden skiller seg med minst 5 % av pikslene for hvert par, og `test_mixed_pieces_meet` for alle par av Mark-er.
- [ ] **Step 2:** Kjør → FAIL. Implementer. Lag et fellesark der alle tre er malt grå.
- [ ] **Step 3:** Kjør alt → PASS. Oppdater `docs/textures/forhandsvisning-3d-drakter.png`. Commit: «Mark I og II i ny form».

---

## Etter siste oppgave

- Fortsett med oppgave 8 og 9 i plan 2. Mark VI og Mark V får egen funksjon i `GEOMETRY`, med former fra GPT-svaret, punkt 3.
- Ruling G i fremdriftsnotatet for plan 2 gjelder fortsatt.
- Flapper, dyseflammer og blokkene planlegges for seg.
