# Stark Fusion – Plan 2: Fabricator, moduler, utseende, Mark V og Mark VI

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Draktene lages i en fabricator som går på egen strøm (generator) eller FE. Hver drakt har moduler innenfor et budsjett og eget utseende (farger og stil per del) som endres i et draktverksted. To nye drakter: Mark V (koffert) og Mark VI (laser).

**Architecture:** Bygger videre på plan 1. Tellelogikk som ikke trenger Minecraft (modulbudsjett, oppskriftsmatching) ligger i `logic/` med JUnit. Alt med blokker, items og spillere testes med GameTests. Moduler gir evner gjennom én felles Palladium-kraft der hver evne er låst av betingelsen `stark_fusion:has_module`. Fargene leses av en egen Palladium-verdi `stark_fusion:suit_paint` som render-lagene bruker som `tint`.

**Tech Stack:** som plan 1 (Java 25, Minecraft 26.1.2, NeoForge 26.1.2.109+, Palladium 5.0.1+26.1.2, JUnit 5, NeoForge GameTest), pluss Python 3 + Pillow for genererte teksturer (`tools/textures/`).

**Spec:** `docs/superpowers/specs/2026-12-14-stark-fusion-design.md` (§5 fremgang, §6 ekstern strøm, §8 drakter og tilpasning, §10 lagring per item). Plan 1 og notatene `docs/superpowers/plans/2026-12-14-stark-fusion-1-notater.md` beskriver koden som finnes.

## Global Constraints

- Alt fra plan 1 sine Global Constraints gjelder fortsatt (versjoner, mod-id `stark_fusion`, pakke `net.starkfusion`, `stark_fusion:palladium_*`-prefiks, ingen KubeJS, ingen tunge per-tick-løkker).
- «Ingen avhengighet av Create eller Mekanism.» Fabricatoren må kunne drives av moddens egen generator alene.
- «Fremgangen er låst av gjenstander, ikke av spilleren»: ingen per-spiller-opplåsing av oppskrifter, moduler eller stiler.
- «Utseende og moduler lagres per drakt-item, ikke per spiller.»
- «Tilpassede drakter skal ikke alltid slå Mark-draktene – samme modulbudsjett gjelder.» En Mark-drakt fra fabricatoren har standardmodulene sine, og de fyller budsjettet.
- «Reaktornivået bestemmer fortsatt batteristørrelse og flygetid, så ekstern strøm gjør ikke drakten sterkere.»
- Teksturer i vanlig oppløsning (1 piksel per modellenhet), tegnet av `tools/textures/gen_textures.py` (items/blokker) og `tools/textures/gen_suits.py` (drakter). Ingen håndtegnede eller høyoppløste filer.
- All tekst for spilleren finnes i både `en_us.json` og `nb_no.json`.

## Review Focus

- **Input tas ut eller byttes midt i en fabrikering:** fremdriften nullstilles, og ingenting dupliseres eller forsvinner. Går strømmen tom, pauser maskinen og beholder fremdriften. → `fabricatorResetsWhenInputChanges` og `fabricatorPausesWithoutPower` i Task 4.
- **Oppgradering Mark II → III eller Mark III → VI i fabricatoren:** reaktor, batteri, moduler og farger følger med til den nye brystplaten. → `upgradeKeepsComponents` i Task 4.
- **Mark V-kofferten brukes mens spilleren har på seg annen rustning:** rustningen havner i inventaret, og hvis det er fullt, droppes den på bakken. Den slettes aldri. Pakking med fullt inventar dropper kofferten. → `caseMovesWornArmorToInventory` og `packWithFullInventoryDropsCase` i Task 9.
- **Draktverkstedet:** en modul over budsjettet eller en dobbel modul blir avvist uten at modul-itemet brukes opp. Fjerning gir itemet tilbake. Tar man brystplaten ut, følger modulene med itemet. → Task 7.
- **Trakter på fabricatoren:** trakter kan legge i input-slotene, men kan bare hente ut fra output-slotet. → `hopperCannotPullInputs` i Task 4.

---

## Filstruktur (nytt og endret)

```
src/main/java/net/starkfusion/
  logic/  FabricatorMatcher.java, SuitModule.java, ModuleBudget.java, PaintPalette.java
  component/  SuitModules.java, SuitPaint.java, SFDataComponents.java (endret)
  recipe/  FabricatingRecipe.java (+Serializer, +Type), SFRecipeSerializers.java (endret)
  block/  StarkGeneratorBlock(+Entity, +Menu).java, FabricatorBlock(+Entity, +Menu).java,
          SuitWorkbenchBlock(+Entity, +Menu).java, ChargingBenchBlockEntity.java (endret), SFBlocks.java (endret)
  power/  HasModuleCondition.java, SuitPaintValue.java, PackSuitcaseAbility.java, SFPalladiumRegistries.java (endret)
  item/  SuitModuleItem.java, SuitcaseItem.java, SFItems.java (endret)
  client/  StarkGeneratorScreen.java, FabricatorScreen.java, SuitWorkbenchScreen.java
  gametest/  GeneratorGameTests, FabricatorGameTests, ModuleGameTests, PaintGameTests, WorkbenchGameTests,
             SuitcaseGameTests, MarkSixGameTests (.java)
src/main/resources/
  addon/stark_fusion/suit_set/{mark_1,mark_2,mark_3,mark_5,mark_6}.json
  data/stark_fusion/palladium/power/suit/{mark_1,mark_2,mark_3,mark_5,mark_6,modules}.json
  data/palladium/data_maps/palladium/suit_set/powers.json
  data/stark_fusion/recipe/fabricating/*.json
  assets/stark_fusion/palladium/{model_layers,render_layers}/suit/*   (genereres)
tools/textures/gen_suits.py, gen_textures.py (endret)
```

---

### Task 1: Rester fra plan 1

**Files:**
- Modify: `block/ChargingBenchBlockEntity.java`, `power/SuitPowerBuffer.java`, `gametest/ChargingBenchGameTests.java`, `gametest/SuitPowerGameTests.java`, `docs/superpowers/specs/2026-12-14-stark-fusion-design.md`

**Interfaces:**
- Produces: ladebenken eksponerer NeoForges item-capability for blokker (`Capabilities.Item.BLOCK` i 26.1). Den tar bare imot brystplater med `SUIT_BATTERY` og en løs `palladium_core`, og den lar ingenting hentes ut med trakt.

- [ ] **Step 1:** Skriv GameTests:
  - `hopperInsertsChestplate`: en trakt over benken med en Mark II-brystplate → brystplaten havner i benkens slot.
  - `hopperRejectsDirt`
  - `benchKeepsCoreWhenReactorFull`: full reaktor + løs kjerne → kjernen ligger urørt etter 40 tick.
  - `equipmentChangeFlushesBuffer`: ta av brystplaten samme tick som drakten trekker strøm → itemets lagrede verdi tar med trekket fra det ticket.
- [ ] **Step 2:** Kjør `./gradlew runGameTestServer --offline` → disse feiler.
- [ ] **Step 3:** Implementer:
  - Item-capability på benken.
  - Kjernen brukes bare når reaktorens kjerne trenger påfyll.
  - `SuitPowerBuffer` tømmes til itemet ved `LivingEquipmentChangeEvent` for brystslotet.
- [ ] **Step 4:** Rett specen §6: et batteri kuttes aldri ned når reaktoren er mindre; det lades bare ikke over reaktorens kapasitet (Ruling 11).
- [ ] **Step 5:** Kjør → PASS. Commit: «plan 1-rester: trakt på ladebenk, kjerne bare ved behov, flush ved draktbytte».

---

### Task 2: Stark-generator (egen strøm)

**Files:**
- Create: `block/StarkGeneratorBlock.java`, `block/StarkGeneratorBlockEntity.java`, `block/StarkGeneratorMenu.java`, `client/StarkGeneratorScreen.java`, `gametest/GeneratorGameTests.java`, blockstate/modell/loot/oppskrift-JSON
- Modify: `block/SFBlocks.java`, `tools/textures/gen_textures.py` (topp/side/front), lang

**Interfaces:**
- Produces: blokken `stark_fusion:stark_generator` med:
  - ett brenselslot som tar alt som er vanlig ovnsbrensel, med brennetid fra `level.fuelValues().burnDuration(stack)`;
  - en buffer på `20_000` FE;
  - produksjon på `40` FE/tick mens den brenner;
  - opptil `200` FE/tick dyttet ut per tick til naboblokker som har `Capabilities.Energy.BLOCK` og tar imot strøm.
  - Den eksponerer selv `Capabilities.Energy.BLOCK` (kan bare tømmes, ikke fylles) og item-capability for brenselsslotet.
  - Den brenner ikke når bufferen er full.

- [ ] **Step 1:** Skriv GameTests:
  - `generatorBurnsCoal`: 1 kull → 1 600 tick × 40 FE, klippet ved 20 000.
  - `generatorPushesToBench`: generator ved siden av ladebenk → benkens buffer øker.
  - `generatorIdleWhenFull`: full buffer → brenselet brukes ikke.
  - `generatorRejectsNonFuel`.
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer blokken, GUI med brenselsflamme og FE-stolpe, og oppskrift (8 kobberbarrer rundt en ovn, 1 redstone-blokk i bunnen; formet etter ladebenk-oppskriften). Teksturer via `gen_textures.py`.
- [ ] **Step 4:** Kjør → PASS. Commit: «stark-generator: brensel til FE».

---

### Task 3: Fabricator-oppskrifter (`stark_fusion:fabricating`)

**Files:**
- Create: `logic/FabricatorMatcher.java`, `src/test/java/net/starkfusion/logic/FabricatorMatcherTest.java`, `recipe/FabricatingRecipe.java`
- Modify: `recipe/SFRecipeSerializers.java` (ny `RecipeType` + serializer)

**Interfaces:**
- Produces, i `FabricatorMatcher`:
  - `static int[][] match(int[] slotCounts, boolean[][] slotMatches, int[] needed)`: returnerer `take[slot][ingredient]`, eller `null` ved ingen treff.
  - `slotMatches[slot][ingredient]` sier om stacken i et slot passer en ingrediens.
  - Hver ingrediens må få nøyaktig `needed[i]` til sammen. Et slot kan bare dekke én ingrediens, og alle ikke-tomme slots må brukes (streng, som formløse oppskrifter).
  - Grådig i ingrediensenes rekkefølge. Oppskriftsforfattere unngår overlappende ingredienser.
- Produces, `FabricatingRecipe implements Recipe<FabricatorInput>`:
  - Felt: `List<SizedIngredient> ingredients`, `ItemStackTemplate result` (26.1-typen vanilla bruker for resultater), `int energy` (FE totalt), `int time` (tick), `Optional<Integer> keepComponentsFrom` (indeks i `ingredients`).
  - Metoder: `assemble`, som kopierer komponent-patchen fra den første stacken som dekket ingrediens `keepComponentsFrom` til resultatet, slik plan 1 sin `SuitUpgradeRecipe` gjør; `int[][] take(FabricatorInput)` (delegerer til `FabricatorMatcher`).
- Produces, `FabricatorInput implements RecipeInput` med 9 stacks.
- JSON:
  ```json
  {"type":"stark_fusion:fabricating",
   "ingredients":[{"ingredient":"stark_fusion:mark_2_chestplate","count":1},{"ingredient":"minecraft:gold_ingot","count":4}],
   "keep_components_from":0, "energy":30000, "time":200,
   "result":{"id":"stark_fusion:mark_3_chestplate"}}
  ```

- [ ] **Step 1:** Skriv JUnit `FabricatorMatcherTest`:
  - `exactCountsAcrossTwoSlots` (8 jern fordelt 5 + 3 → match)
  - `tooFewFails`
  - `extraUnmatchedSlotFails`
  - `slotServesOnlyOneIngredient`
  - `takeNeverExceedsSlotCount` (16 i ett slot, trenger 8 → take 8)
- [ ] **Step 2:** Kjør `./gradlew test` → FAIL.
- [ ] **Step 3:** Implementer `FabricatorMatcher`, oppskriften, input-klassen og serializeren (MapCodec + StreamCodec).
- [ ] **Step 4:** Kjør → PASS. Commit: «fabricating-oppskrift med antall og komponent-arv».

---

### Task 4: Fabricator-blokken, og Mark-oppskriftene flyttes dit

**Files:**
- Create: `block/FabricatorBlock.java`, `block/FabricatorBlockEntity.java`, `block/FabricatorMenu.java`, `client/FabricatorScreen.java`, `gametest/FabricatorGameTests.java`, `data/stark_fusion/recipe/fabricating/*.json`, blokk-JSON
- Modify: `block/SFBlocks.java`, `gen_textures.py`, lang
- Delete: crafting-oppskriftene for alle Mark-deler og `arc_reactor_mk2`; `recipe/SuitUpgradeRecipe.java` og serializeren hvis ingenting annet bruker dem

**Interfaces:**
- Consumes: `FabricatingRecipe`, `FabricatorInput` (Task 3).
- Produces: blokken `stark_fusion:fabricator` med:
  - 9 input-slots og 1 output-slot;
  - en buffer på `100_000` FE, som tar imot opptil `2_000` FE/tick;
  - kostnad `energy / time` FE per tick (avrundet opp).
  - Når fremdriften når `time`: input trekkes etter `take(...)`, og resultatet legges i output.
  - Den starter ikke hvis output ikke får plass.
  - Uten nok strøm til et tick pauser den og beholder fremdriften.
  - Hvis oppskriften som matcher endrer seg eller blir borte: fremdriften blir 0.
  - Item-capability: innsetting bare i input-slots, uttak bare fra output.
- Oppskrifter: alle Mark I–III-deler, med samme materialer som crafting-oppskriftene fra plan 1. Energi og tid:

  | Oppskrift | Energi (FE) | Tid (tick) |
  |---|---|---|
  | Mark I-deler | 5 000 | 100 |
  | Mark II-deler | 20 000 | 200 |
  | Mark II → III (`keep_components_from` brystplaten/delen) | 30 000 | 200 |
  | `arc_reactor_mk2` | 40 000 | 200 |

  - Fabricatoren lages selv i vanlig crafting-bord: jern, redstone, kobber, ett `palladium_ingot`.
  - `arc_reactor_mk1`, `palladium_core` og mount/unmount blir værende som crafting.

- [ ] **Step 1:** Skriv GameTests:
  - `fabricatesMarkOneHelmet`
  - `fabricatorPausesWithoutPower`
  - `fabricatorResetsWhenInputChanges`
  - `fabricatorWaitsForOutputSpace`
  - `upgradeKeepsComponents`: Mark II-brystplate med montert reaktor, batteri, `SUIT_MODULES` og `SUIT_PAINT` gir en Mark III-brystplate med de samme komponentene. Til Task 5/6 finnes er det nok å sjekke reaktor + batteri; utvid testen i Task 6.
  - `hopperCannotPullInputs`
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer blokken, GUI (9 + 1 slots, fremdriftspil, FE-stolpe), oppskrift-JSON og teksturer.
- [ ] **Step 4:** Kjør hele GameTest-pakken → PASS. Rett eldre tester som brukte crafting-oppskriftene, slik at de bruker fabricatoren. Commit: «fabricator: Mark-drakter og Mk II-reaktor lages her».

---

### Task 5: Moduler og budsjett

**Files:**
- Create:
  - `logic/SuitModule.java`, `logic/ModuleBudget.java`, `src/test/java/net/starkfusion/logic/ModuleBudgetTest.java`
  - `component/SuitModules.java`, `item/SuitModuleItem.java`, `power/HasModuleCondition.java`
  - `data/stark_fusion/palladium/power/suit/modules.json`, `gametest/ModuleGameTests.java`
- Modify:
  - `SFDataComponents.java`, `SFItems.java`, `SFPalladiumRegistries.java`
  - suit_set mark_1..3, power mark_1..3
  - `data_maps/.../suit_set/powers.json`, fabricating-oppskrifter, `gen_textures.py`, lang

**Interfaces:**
- Produces, `enum SuitModule` (id i små bokstaver = `getSerializedName`):

  | Modul | Kostnad | Minste reaktornivå | Evne (i `modules.json`) |
  |---|---|---|---|
  | `flamethrower` | 1 | T1 | flammekasteren fra Mark I |
  | `rocket_booster` | 1 | T1 | `launch` fra Mark I |
  | `armor_plating` | 2 | NONE | `palladium:attribute_modifier` armor +3, armor_toughness +1 |
  | `repulsor` | 2 | T1 | repulsor + strømhjelper fra Mark II/III |
  | `laser` | 2 | T2 | ny: `palladium:beam`, damage 3, max_distance 16, holdt, 300 FE/tick via hjelpe-evne + `has_suit_power` 300, beam-renderer `stark_fusion:laser` (rød) |
  | `unibeam` | 3 | T2 | uni-beam + hjelper fra Mark II/III |

  `SuitModule` har feltene `int cost()` og `ReactorTier minTier()`.
- Produces, `ModuleBudget`:
  - `static boolean canInstall(List<SuitModule> installed, SuitModule add, int capacity)`: usann ved duplikat eller hvis summen > capacity.
  - `static int used(List<SuitModule> modules)`.
- Produces, data-komponentene `stark_fusion:suit_modules` (`SuitModules(List<SuitModule> modules)`) og `stark_fusion:module_capacity` (`Integer`), begge på brystplaten.
- Mark-standarder, satt i suit_set på brystplaten. Modulene fyller budsjettet nøyaktig:

  | Drakt | Budsjett | Standardmoduler |
  |---|---|---|
  | Mark I | 4 | flamethrower, rocket_booster, armor_plating |
  | Mark II | 5 | repulsor, unibeam |
  | Mark III | 7 | repulsor, unibeam, armor_plating |
  | Mark V (Task 9) | 4 | repulsor, laser |
  | Mark VI (Task 8) | 7 | repulsor, unibeam, laser |

- Betingelsen `stark_fusion:has_module {"module":"repulsor"}` er sann når brystplaten har modulen i `SUIT_MODULES` **og** `ReactorResolver.resolve(entity).data().tier()` ≥ `minTier`.
- Data map: hver Mark får to krefter, f.eks. `"stark_fusion:mark_3": ["stark_fusion:suit/mark_3", "stark_fusion:suit/modules"]`.
- Mark-kreftene beholder bare det som hører til chassiset: energistolpe, flyging/glide, tyngde, Reroute.
- Modul-items: `stark_fusion:module_<id>`, laget i fabricatoren for 10 000 FE / 100 tick av jern, redstone og palladium. Unibeam og laser krever også `palladium_ingot` og diamant.

- [ ] **Step 1:** Skriv JUnit:
  - `duplicateRejected`
  - `overBudgetRejected`
  - `exactBudgetAccepted`
  - `markPresetsFillBudget`: for hver rad i tabellen er `used == capacity`.
- [ ] **Step 2:** Skriv GameTests:
  - `markThreeHasRepulsorModule`
  - `unibeamOfflineOnTierOneReactor`: Mark III med T1-implantat → `has_module unibeam` er usann, repulsor sann.
  - `customModuleListDrivesCondition`: fjern repulsor fra komponenten → betingelsen er usann.
- [ ] **Step 3:** Kjør → FAIL.
- [ ] **Step 4:** Implementer. Flytt evne-JSON fra mark_1..3 inn i `modules.json`, hver evne låst med `has_module` i tillegg til betingelsene den hadde. Legg til `assets/.../palladium/beams/laser.json`.
- [ ] **Step 5:** Kjør alt → PASS. Commit: «moduler med budsjett og reaktorkrav».

---

### Task 6: Farger og stil per drakt-item

**Files:**
- Create: `component/SuitPaint.java`, `logic/PaintPalette.java`, `src/test/java/net/starkfusion/logic/PaintPaletteTest.java`, `power/SuitPaintValue.java`, `gametest/PaintGameTests.java`
- Modify: `SFDataComponents.java`, `SFPalladiumRegistries.java`, `tools/textures/gen_suits.py`, suit_set mark_1..3 (genereres)

**Interfaces:**
- Produces, `SuitPaint(OptionalInt primary, OptionalInt secondary, OptionalInt glow)`: komponenten `stark_fusion:suit_paint` (RGB), lagret på hver drakt-del for seg. En tom kanal betyr Mark-standarden.
- Produces, `PaintPalette`:
  - `static final List<Integer> COLORS`: de 16 `DyeColor.getTextureDiffuseColor()`-verdiene i `DyeColor`-rekkefølge.
  - `static int next(OptionalInt current, int defaultColor)`: blar standard → farge 0 → … → farge 15 → standard. Brukes av verkstedet.
- Produces, Palladium-verdien `stark_fusion:suit_paint {"channel":"primary|secondary|glow","default":"#RRGGBB"}`. Den leser `DataContextKeys.ITEM` og gir kanalens farge, eller `default` når kanalen er tom eller item mangler.
- `gen_suits.py` endres slik at hver del har fire render-lag på samme modell:

  | Lag | Innhold | Tint | Render-type |
  |---|---|---|---|
  | `_primary` | nøklene R/r (Mark II/III/V/VI) eller M/m (Mark I), i gråtone | `suit_paint primary` med Markens standard | vanlig |
  | `_secondary` | G/g i gråtone | `suit_paint secondary` | vanlig |
  | `_detail` | alt annet, med egne farger | ingen | vanlig |
  | `_glow` | E/C/T i hvitt | `suit_paint glow` | `palladium:glow` |

  - Gråtonen er `base × skygge × 0,9`, og standard-tint er `base / 0,9`, slik at Markens standardfarger blir som før (±2 per kanal).
  - Stilen til en del er `palladium:render_layers` på itemet. Generatoren skriver også `stark_fusion/suit_styles.json`: Mark-id → lag-id-er per del, til bruk i verkstedet.

- [ ] **Step 1:** Skriv JUnit `paletteCyclesThroughDefault`.
- [ ] **Step 2:** Skriv GameTests:
  - `paintValueDefaultsWithoutComponent`
  - `paintValueReadsChannel`
  - utvid `upgradeKeepsComponents` med `SUIT_PAINT` og `SUIT_MODULES`.
- [ ] **Step 3:** Kjør → FAIL.
- [ ] **Step 4:** Implementer. Kjør `python3 tools/textures/gen_suits.py --preview <dir>`. Sjekk at forhåndsvisningen med standardfarger ser ut som før, og at en blå `primary`-tint farger Mark III blå. Legg en `--tint`-mulighet i forhåndsvisningen for dette.
- [ ] **Step 5:** Kjør alt → PASS. Commit: «farger og stil per drakt-del».

---

### Task 7: Draktverkstedet (moduler, farger, stil)

**Files:**
- Create: `block/SuitWorkbenchBlock.java`, `block/SuitWorkbenchBlockEntity.java`, `block/SuitWorkbenchMenu.java`, `client/SuitWorkbenchScreen.java`, `gametest/WorkbenchGameTests.java`, blokk-JSON
- Modify: `SFBlocks.java`, `gen_textures.py`, lang

**Interfaces:**
- Consumes: `ModuleBudget.canInstall`, `SuitModules`, `SuitPaint`, `PaintPalette.next`, `suit_styles.json` (Task 5–6).
- Produces: blokken `stark_fusion:suit_workbench` med:
  - 4 drakt-slots: hjelm, bryst, bein, støvler. Bare items med en suit_set-del passer i hvert slot.
  - 1 modul-slot for innsetting.
  - en modulliste som viser brystplatens moduler, med en fjern-knapp per modul.
- Alle endringer skjer på serveren via `AbstractContainerMenu.clickMenuButton(Player, int id)`. Knapp-id-er:

  | Id | Handling |
  |---|---|
  | 0 | installer modulen i modul-slotet |
  | 10–15 | fjern modul nummer *n* og legg itemet i modul-slotet, eller i inventaret, eller dropp det |
  | 20–22 | neste farge for kanal primary/secondary/glow på alle delene i benken |
  | 30–33 | neste stil (neste Mark i `suit_styles.json`) for hjelm/bryst/bein/støvler |

  - Installering bruker opp modul-itemet bare når `canInstall` er sann.
  - Stil er bare utseende. Den endrer verken moduler, rustning eller evner.
- Oppskrift i crafting-bord: 3 jern, 1 `palladium_ingot` og 1 smithing table.

- [ ] **Step 1:** Skriv GameTests (kall menyens `clickMenuButton` direkte med en mock-spiller fra `GameTestSupport`):
  - `installModuleConsumesItem`
  - `overBudgetKeepsItem`
  - `duplicateKeepsItem`
  - `removeModuleReturnsItem`
  - `paintAppliesToAllPieces`
  - `styleChangesRenderLayersOnly`: modul- og batterikomponenter er uendret.
  - `modulesStayOnItemWhenTakenOut`
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer blokken, menyen og skjermen. Skjermen viser budsjett «brukt/kapasitet», fargeprøver for de tre kanalene og stilnavn per del.
- [ ] **Step 4:** Kjør → PASS. Commit: «draktverksted: moduler, farger og stil».

---

### Task 8: Mark VI

**Files:**
- Create: `addon/.../suit_set/mark_6.json`, `data/.../power/suit/mark_6.json`, fabricating-oppskrifter, `gametest/MarkSixGameTests.java`
- Modify: `gen_suits.py` (Mark VI), `gen_textures.py` (ikoner), data map, tags `has_jarvis` og `repairs_mark_suit`, lang

**Interfaces:**
- Mark VI har:
  - rustning 3/8/6/3, toughness 2.5, `module_capacity` 7, standardmoduler repulsor/unibeam/laser;
  - flyging som Mark III, ingen ising, JARVIS.
- Utseende: Mark III-geometri, mørkere rød (`#9e1d17`), gull, og trekantet reaktor. Reaktorboksens front er en trekant med spissen ned, og det som ligger utenfor trekanten er draktfarge.
- Oppskrift: Mark III-del + 2 diamanter + 2 `palladium_ingot` i fabricatoren, `keep_components_from` 0, 60 000 FE, 300 tick.

- [ ] **Step 1:** Skriv GameTests:
  - `markSixFromMarkThreeKeepsModules`: modulene fra Mark III følger med, Mark VI sine standardmoduler legges ikke til.
  - `freshMarkSixHasLaser`
  - `markSixDoesNotIce`
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer og generer modeller og ikoner, og se på forhåndsvisningen.
- [ ] **Step 4:** Kjør → PASS. Commit: «Mark VI med laser og trekantreaktor».

---

### Task 9: Mark V (kofferten)

**Files:**
- Create: `item/SuitcaseItem.java`, `power/PackSuitcaseAbility.java`, `addon/.../suit_set/mark_5.json`, `data/.../power/suit/mark_5.json`, fabricating-oppskrift, `gametest/SuitcaseGameTests.java`
- Modify: `SFItems.java`, `SFPalladiumRegistries.java`, `gen_suits.py` (Mark V: sølv `#c3c9d2` + rød `#a8231c`, slank: ingen skulderplater), `gen_textures.py` (koffert-ikon), data map, tags, lang

**Interfaces:**
- Produces, itemet `stark_fusion:mark_5_case` (stabel 1). Brukes det:
  - hentes de 4 Mark V-delene fra koffertens `minecraft:container`, eller nye deler hvis kofferten ikke har komponenten;
  - rustning spilleren allerede har på legges i inventaret, eller droppes hvis det er fullt;
  - delene tas på, kofferten forsvinner, og lyden `minecraft:item.armor.equip_netherite` spilles.
- Produces, evnen `stark_fusion:pack_suitcase` (tastebinding i Mark V-kraften). Når spilleren har alle 4 Mark V-delene på:
  - fjernes de, og en koffert med delene (komponenter beholdt) legges i hovedhånden hvis den er tom;
  - ellers legges den i inventaret, ellers droppes den.
- Mark V har:
  - rustning 2/5/4/2, `module_capacity` 4, standardmoduler repulsor/laser;
  - ingen flyging og ingen glide, JARVIS.
- Oppskrift: bare kofferten lages i fabricatoren (8 jern + 4 `palladium_ingot` + 1 skinn + 1 `arc_reactor_mk2`, 80 000 FE, 400 tick). Mark V-delene har ingen egen oppskrift.

- [ ] **Step 1:** Skriv GameTests:
  - `freshCaseDeploysFourPieces`
  - `caseMovesWornArmorToInventory`
  - `caseDropsArmorWhenInventoryFull`
  - `packKeepsBatteryAndModules`: pakk, så bruk kofferten igjen → samme komponenter.
  - `packWithFullInventoryDropsCase`
  - `packNeedsAllFourPieces`
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer og generer modell og ikoner.
- [ ] **Step 4:** Kjør `./gradlew test runGameTestServer --offline` → alle PASS. Commit: «Mark V-koffert».

---

## Etter siste task

- Hele pakken skal være grønn: `./gradlew test runGameTestServer --offline`.
- Oppdater `docs/superpowers/plans/2026-12-14-stark-fusion-2-notater.md` med avgjørelser og utsatte småting, som for plan 1.
- Brukeren må teste i spillet: GUI-ene, fargene, stilbytte, Mark V-utrulling og laseren.
