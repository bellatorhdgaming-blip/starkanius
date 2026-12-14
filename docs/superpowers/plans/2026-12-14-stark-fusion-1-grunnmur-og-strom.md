# Stark Fusion – Plan 1: Grunnmur, arc reactor og draktstrøm

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** En spillbar første versjon av Stark Fusion: Mark I–III-drakter som går på strøm fra en arc reactor (T1/T2, implantert eller montert i drakten), palladiumforgiftning, en ladebenk som tar imot FE, og JARVIS-strømvarsler i HUD-en.

**Architecture:** NeoForge-mod (mod-id `stark_fusion`) med Palladium 5 som påkrevd avhengighet, bygget etter samme mønster som ThreeTAGs *Worlds' Finest*: drakter, evner og energistolper er Palladium-JSON; alt unikt (reaktorer, batteri, forgiftning, JARVIS, ladebenk) er Java. Spilllogikk som kan regnes uten Minecraft ligger i rene klasser under `logic/` med JUnit-tester; det som trenger en verden testes med NeoForge GameTests.

**Tech Stack:** Java 25, Minecraft 26.1.2, NeoForge 26.1.2.109+, ModDevGradle `net.neoforged.moddev` 2.0.141, Palladium `maven.modrinth:threetag-palladium:5.0.1+26.1.2`, JUnit 5, NeoForge GameTest.

**Spec:** `docs/superpowers/specs/2026-12-14-stark-fusion-design.md` (les den først). Lore-tall: `docs/research/Arc reactorer i film og tegneserier.md`.

## Veikart (separate planer, i rekkefølge)

Specen har fem uavhengige delsystemer. Denne planen er nr. 1; hver av de neste får sin egen plan når forrige er ferdig og spilt.

1. **Grunnmur og strøm** (denne): reaktor T1/T2, draktbatteri, forgiftning, ladebenk/FE, Mark I–III, JARVIS-varsler.
2. **Fabricator og tilpasning:** fabricator-blokk, modulsystem med budsjett, utseende per drakt-item, Mark V (koffert) og Mark VI.
3. **Partikkelakselerator og T3:** multiblokk, nytt grunnstoff (kurerer forgiftning), verkstedreaktor (stabilitet, overbelastning, EMP, master bypass, serverinnstillinger), Mark VII med armbånd, XLII, Hulkbuster (Mark XLIV) med Veronica-satellitt (kapsel fra himmelen, montering del for del, reservedeler midt i kampen).
4. **Nanotech T4:** nanohus båret utenpå brystet, Mark L / LXXXV, nanitt-ressurs og selvreparasjon.
5. **Syntezoider:** kokong, bli Vision, reversering via ny kropp, Vision-hjelper, AFK-autopilot, byggemodus fra schematic.

## Global Constraints

- Minecraft `26.1.2`, versjonsområde `[26.1.2,26.2)`; NeoForge `[26.1.2.109,)`; Java toolchain `25`.
- Palladium påkrevd: `modId="palladium"`, `versionRange="[5.0.1,)"`, `ordering="AFTER"`.
- Mod-id `stark_fusion`, Java-pakke `net.starkfusion`, visningsnavn «Stark Fusion».
- Ingen påkrevd avhengighet til Create eller Mekanism. FE går via NeoForges energy capability.
- Grunnstoffet heter alltid med prefiks i kode: `stark_fusion:palladium_*` (aldri bare `palladium`, som er bibliotekets navnerom).
- Kun implanterte T1/T2-reaktorer gir forgiftning. Reaktor montert i drakt gir aldri forgiftning.
- Fremgang er låst av gjenstander, ikke av spiller: ingen per-spiller-opplåsing.
- Ekstern FE kan lade draktbatteriet, men batteriets kapasitet bestemmes av reaktornivået.
- Unngå KubeJS og tunge per-tick-operasjoner over alle entiteter (anti-mål: lagg).

## Review Focus

- **Spiller logger ut/inn eller dør med implantert reaktor:** implantat, toksisitet og batteri skal overleve utlogging; ved død beholdes implantatet (det sitter i kroppen) og toksisitet nullstilles ikke. → test i Task 4 og Task 5.
- **Bytter drakt midt i flyging / tar av brystplaten:** batteriet følger drakt-item-et, ikke spilleren; flyging stopper uten strøm. → test i Task 6.
- **Både implantert og montert reaktor samtidig:** implantatet vinner, montert reaktor ignoreres (ingen dobbel lading). → test i Task 4.
- **Ekstern FE over kapasitet / ladebenk med drakt uten reaktor:** lader aldri over `capacity` for reaktornivået; drakt uten reaktor (verken implantat eller montert) får kapasitet 0 og lades ikke. → test i Task 7.
- **JARVIS-spam ved strøm som svinger rundt en grense:** hver grense varsler én gang til ladningen har steget 5 prosentpoeng over den igjen. → test i Task 9.

---

## Filstruktur

```
build.gradle, settings.gradle, gradle.properties
src/main/java/net/starkfusion/
  StarkFusion.java                     # @Mod-inngang, registrerer alt
  SFConfig.java                        # serverinnstillinger
  logic/                               # ren Java, JUnit-testet
    ReactorTier.java
    SuitBatteryMath.java
    ToxicityModel.java
    PowerDrainModel.java
    JarvisAlertTracker.java
  component/                           # item data components
    ArcReactorData.java
    SuitBattery.java
    SFDataComponents.java
  attachment/                          # spillerdata
    ImplantData.java                   # implantert reaktor-stack
    ToxicityData.java
    SFAttachments.java
  power/
    ReactorResolver.java               # finner «effektiv» reaktor for en entitet
    SuitPowerTicker.java               # lading + forbruk hvert tick (server)
    SuitPowerCost.java (+Serializer)   # Palladium-kost «stark_fusion:suit_power»
    SuitPowerValue.java (+Serializer)  # Palladium-verdier for energistolpe
    SFPalladiumRegistries.java
  item/  SFItems.java, ArcReactorItem.java, PalladiumCoreItem.java, RemedyItem.java, ImplantKitItem.java
  block/ SFBlocks.java, ChargingBenchBlock.java, ChargingBenchBlockEntity.java
  effect/ ToxicityEffects.java
  client/ JarvisHudOverlay.java, JarvisMessages.java
  network/ JarvisAlertPayload.java
src/main/resources/
  META-INF/neoforge.mods.toml
  addon/stark_fusion/suit_set/{mark_1,mark_2,mark_3}.json
  data/stark_fusion/palladium/power/suit/{mark_1,mark_2,mark_3}.json
  data/stark_fusion/recipe/*.json, worldgen (palladium-malm), assets/stark_fusion/lang/{en_us,nb_no}.json
src/test/java/net/starkfusion/logic/*Test.java
src/main/java/net/starkfusion/gametest/*GameTests.java
```

Mal for Palladium-JSON: se `addon/worldsfinest/suit_set/pym_suit.json` og `data/worldsfinest/palladium/power/suit/pym_suit.json` i Worlds' Finest-jar-en (`worlds-finest` 1.0.2+26.1.2 på Modrinth). Pym-tanken er direkte modell for `SuitBattery` + `SuitPowerCost`.

---

### Task 1: Prosjektoppsett som laster sammen med Palladium

**Files:**
- Create: `build.gradle`, `settings.gradle`, `gradle.properties`, `src/main/resources/META-INF/neoforge.mods.toml`, `src/main/java/net/starkfusion/StarkFusion.java`, `src/test/java/net/starkfusion/SmokeTest.java`

**Interfaces:**
- Produces: `StarkFusion.MOD_ID = "stark_fusion"`, `StarkFusion.id(String path) -> Identifier` (bruk 26.1-navnet på ResourceLocation-typen), `StarkFusion(IEventBus modBus, ModContainer container)`.

- [ ] **Step 1:** Sett opp ModDevGradle-prosjekt. Kopier repositories fra Palladiums `build.gradle` på grenen `26.1/dev` (NeoForged, Redlance, Illusive Soulworks, GeckoLib, Jared's maven, Modrinth-maven med `includeGroup "maven.modrinth"`). `gradle.properties`: `minecraft_version=26.1.2`, `neo_version=26.1.2.109`, `mod_id=stark_fusion`. Avhengigheter: `implementation "maven.modrinth:threetag-palladium:5.0.1+26.1.2"` pluss Palladiums egne runtime-krav (`player_animation_lib 1.2.6+mc.26.1`, `curios 15.0.0+26.1.2`, `geckolib 5.5.2`) som `runtimeOnly` fra samme repoer. JUnit 5 for `test`. Legg til foojay-toolchain-resolver i `settings.gradle` så Java 25 lastes ned automatisk.
- [ ] **Step 2:** `neoforge.mods.toml` med avhengighetene fra Global Constraints (Palladium `ordering="AFTER"`).
- [ ] **Step 3:** `SmokeTest.modIdIsStable()` – `assertEquals("stark_fusion", StarkFusion.MOD_ID)`.
- [ ] **Step 4:** Kjør `./gradlew test` → PASS. Kjør `./gradlew runClient` → spillet når hovedmenyen, modlisten viser både «Stark Fusion» og «Palladium».
- [ ] **Step 5:** `git init` (om nødvendig), commit «prosjektoppsett med Palladium».

---

### Task 2: Reaktornivåer og reaktor-item

**Files:**
- Create: `logic/ReactorTier.java`, `component/ArcReactorData.java`, `component/SFDataComponents.java`, `item/ArcReactorItem.java`, `item/PalladiumCoreItem.java`, `item/SFItems.java`
- Test: `src/test/java/net/starkfusion/logic/ReactorTierTest.java`

**Interfaces:**
- Produces:
  - `enum ReactorTier { NONE, T1_CAVE, T2_PALLADIUM }` (T3/T4 legges til i plan 3/4) med `long capacity()`, `int chargePerTick()`, `boolean usesPalladium()`, `int maxContinuousFlightTicks()` (`-1` = ubegrenset), `int flightCooldownTicks()`.
  - `record ArcReactorData(ReactorTier tier, int coreTicksLeft)` med `CODEC`, `STREAM_CODEC`; `boolean isDepleted()` (T2 med `coreTicksLeft == 0`); `ArcReactorData tick()` (trekker 1 fra `coreTicksLeft` for T2, aldri under 0).
  - Data component `SFDataComponents.ARC_REACTOR`.
  - Items: `stark_fusion:arc_reactor_mk1` (T1), `stark_fusion:arc_reactor_mk2` (T2, starter tom), `stark_fusion:palladium_core` (setter `coreTicksLeft = 24000` når den kombineres inn i mk2 via shapeless-oppskrift som returnerer reaktoren).

Verdier (fra spec/rapport, startpunkt for balansering):

| Tier | capacity (FE) | chargePerTick | usesPalladium | maxContinuousFlightTicks | flightCooldownTicks |
|---|---|---|---|---|---|
| NONE | 0 | 0 | false | 0 | 0 |
| T1_CAVE | 100 000 | 20 | true | 200 | 100 |
| T2_PALLADIUM | 400 000 | 80 | true | -1 | 0 |

- [ ] **Step 1:** Skriv `ReactorTierTest`: `t1HasShortFlight()` (`assertEquals(200, T1_CAVE.maxContinuousFlightTicks())`), `capacitiesMatchSpec()` (100 000 / 400 000), `noneCannotCharge()` (`0` kapasitet og lading), `depletedCoreStopsAtZero()` (`new ArcReactorData(T2_PALLADIUM, 1).tick().tick().coreTicksLeft() == 0` og `isDepleted()`), `t1NeverDepletes()`.
- [ ] **Step 2:** `./gradlew test --tests '*ReactorTierTest'` → FAIL (klasser mangler).
- [ ] **Step 3:** Implementer enum, record med codecs og items. T1 sin palladium er «innebygd» og tømmes ikke (filmen: 1,6 g fra missiler); T2 bruker kjerner.
- [ ] **Step 4:** Test → PASS.
- [ ] **Step 5:** Commit «reaktornivåer og reaktor-items».

---

### Task 3: Draktbatteri (komponent på brystplaten)

**Files:**
- Create: `logic/SuitBatteryMath.java`, `component/SuitBattery.java`
- Test: `src/test/java/net/starkfusion/logic/SuitBatteryMathTest.java`

**Interfaces:**
- Consumes: `ReactorTier.capacity()`.
- Produces:
  - `record SuitBattery(long stored, long reserve)` med `CODEC`, `STREAM_CODEC`, `SuitBattery.EMPTY`; komponent `SFDataComponents.SUIT_BATTERY`.
  - `SuitBatteryMath.charge(SuitBattery b, long amount, long capacity) -> SuitBattery` – fyller `stored` opp til `capacity - reserveSize(capacity)`, deretter `reserve` opp til `reserveSize(capacity)`.
  - `SuitBatteryMath.drain(SuitBattery b, long amount, boolean allowReserve) -> SuitBattery` – trekker fra `stored`; fra `reserve` bare når `allowReserve`.
  - `SuitBatteryMath.reserveSize(long capacity) -> long` = 2 % av capacity.
  - `SuitBatteryMath.percent(SuitBattery b, long capacity) -> int` – 0–100 basert på `stored + reserve`.
  - `SuitBatteryMath.clampToCapacity(SuitBattery b, long capacity) -> SuitBattery` – brukes når reaktornivå synker (f.eks. ny drakt/implantat fjernet).

- [ ] **Step 1:** Tester: `chargeNeverExceedsCapacity()` (charge 1 000 000 inn i capacity 400 000 → `stored == 392 000`, `reserve == 8 000`), `drainSkipsReserveUnlessAllowed()` (stored 0, reserve 8 000, drain 100 uten tillatelse → uendret), `reserveUsableWhenAllowed()`, `percentIncludesReserve()`, `clampWhenCapacityDrops()` (400 000-full batteri, clamp til 100 000 → stored 98 000, reserve 2 000), `zeroCapacityHoldsNothing()`.
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer.
- [ ] **Step 4:** Kjør → PASS.
- [ ] **Step 5:** Commit «draktbatteri».

---

### Task 4: Implantat vs. montert reaktor (ReactorResolver)

**Files:**
- Create: `attachment/ImplantData.java`, `attachment/SFAttachments.java`, `power/ReactorResolver.java`, `item/ImplantKitItem.java`, `gametest/ReactorResolverGameTests.java`

**Interfaces:**
- Consumes: `ArcReactorData`, `SFDataComponents.ARC_REACTOR`.
- Produces:
  - Attachment `SFAttachments.IMPLANT` (`ImplantData(ItemStack reactor)`, serialiseres, `copyOnDeath()` = true).
  - `enum ReactorSource { IMPLANT, SUIT, NONE }`.
  - `record ResolvedReactor(ReactorSource source, ArcReactorData data)`.
  - `ReactorResolver.resolve(LivingEntity e) -> ResolvedReactor` – implantat først; ellers `ARC_REACTOR`-komponent på brystplaten; ellers `NONE`.
  - `ReactorResolver.setImplant(Player p, ItemStack reactor)` / `removeImplant(Player p) -> ItemStack`.
- Implantering: `stark_fusion:implant_kit` – høyreklikk med reaktor i andre hånd implanterer den (spiller får 4 skade, «operasjon»); shift-høyreklikk med tomt sett fjerner implantat til inventar. Montering i drakt: shapeless-oppskrift brystplate + reaktor → brystplate med komponent (og omvendt for å ta ut, i plan 2 erstattes dette av fabricatoren).

- [ ] **Step 1:** GameTests: `implantWinsOverSuit` (spiller med implantert T1 og brystplate med T2 → `resolve().source() == IMPLANT`, tier T1), `suitUsedWithoutImplant`, `noneWithoutEither`, `implantSurvivesDeath` (sett implantat, `player.kill()` + respawn-kopi → implantat fortsatt der), `removeImplantReturnsItem`.
- [ ] **Step 2:** `./gradlew runGameTestServer` → FAIL.
- [ ] **Step 3:** Implementer attachment, resolver og implantasjonssett.
- [ ] **Step 4:** `./gradlew runGameTestServer` → alle PASS.
- [ ] **Step 5:** Commit «implantert eller montert reaktor».

---

### Task 5: Palladiumforgiftning

**Files:**
- Create: `logic/ToxicityModel.java`, `attachment/ToxicityData.java`, `effect/ToxicityEffects.java`, `item/RemedyItem.java`, `gametest/ToxicityGameTests.java`
- Test: `src/test/java/net/starkfusion/logic/ToxicityModelTest.java`

**Interfaces:**
- Consumes: `ReactorResolver.resolve`, `ReactorTier.usesPalladium()`.
- Produces:
  - `ToxicityModel.gainPerTick(boolean implantedPalladium, long suitDrainPerTick, boolean chlorophyllActive) -> double` – 0 når ikke implantert palladium; ellers `1.0/1200`; ×3 når `suitDrainPerTick > 100`; ×0,5 når klorofyll er aktiv.
  - `ToxicityModel.applyRemedy(double toxicity, double amount, boolean implantedPalladium) -> double` – senker med `amount`, men aldri under `10.0` mens implantert palladium (lindrer, kurerer ikke); aldri under 0.
  - `ToxicityModel.stage(double toxicity) -> int` – 0 (<25), 1 (≥25), 2 (≥50), 3 (≥75), 4 (≥100). Verdi klemmes til 0–200.
  - Attachment `SFAttachments.TOXICITY` (`double value`, `int chlorophyllTicks`, `copyOnDeath()` = true).
  - Items: `stark_fusion:chlorophyll_drink` (−5 og 6000 ticks halvert økning), `stark_fusion:lithium_dioxide` (−20).
- Effekter per stage (påføres hvert 20. tick på server): 1 svakhet I; 2 i tillegg −4 maks-helse (attributtmodifikator `stark_fusion:toxicity_health`); 3 i tillegg klientoverlegg med mørke årer (enkel skjermtint i JARVIS-overlay holder); 4 i tillegg 1 skade hvert 200. tick (egen damage type `stark_fusion:palladium_poisoning`).
- Uten implantert palladium står verdien stille (kuren kommer med T3 i plan 3).

- [ ] **Step 1:** Unit-tester: `noGainWithSuitMountedReactor()` (`gainPerTick(false, 500, false) == 0`), `heavyUseTriples()`, `chlorophyllHalves()`, `remedyFloorsAtTenWhileImplanted()` (`applyRemedy(15, 20, true) == 10`), `remedyCanReachZeroWithoutImplant()`, `stagesAtThresholds()` (24.9→0, 25→1, 50→2, 75→3, 100→4), `clampsAt200()`.
- [ ] **Step 2:** GameTests: `poisonedOnlyWhenImplanted` (implantert T2 i 2400 ticks → toksisitet ≈ 2; montert T2 → 0), `stage2ReducesMaxHealth`, `toxicitySurvivesDeath`.
- [ ] **Step 3:** Kjør begge → FAIL.
- [ ] **Step 4:** Implementer modell, attachment, server-tick-hook (`PlayerTickEvent.Post`), effekter og remedier.
- [ ] **Step 5:** Kjør begge → PASS.
- [ ] **Step 6:** Commit «palladiumforgiftning».

---

### Task 6: Lading, forbruk og flygegrense (SuitPowerTicker + Palladium-kost)

**Files:**
- Create: `logic/PowerDrainModel.java`, `power/SuitPowerTicker.java`, `power/SuitPowerCost.java`, `power/SuitPowerValue.java`, `power/SFPalladiumRegistries.java`, `gametest/SuitPowerGameTests.java`
- Test: `src/test/java/net/starkfusion/logic/PowerDrainModelTest.java`

**Interfaces:**
- Consumes: `ReactorResolver.resolve`, `SuitBatteryMath.*`, `ArcReactorData.tick()`.
- Produces:
  - `PowerDrainModel.baseDrainPerTick(int totalArmorPoints) -> long` = `totalArmorPoints / 4` (Mark I tyngst → dyrest å gå i).
  - `PowerDrainModel.flightDrainPerTick(boolean ascending) -> long` = 120, eller 200 ved stigning.
  - `record FlightLimiter(int flownTicks, int cooldownLeft)` med `FlightLimiter next(boolean flying, ReactorTier tier)` og `boolean canFly(ReactorTier tier)` – T1: etter 200 sammenhengende ticks tvinges 100 ticks nedkjøling; T2: alltid ok.
  - Palladium-kost `stark_fusion:suit_power` (`SuitPowerCost(int amount)`, sjekker/trekker fra brystplatens `SuitBattery`, aldri fra reserve). Registreres via `DeferredRegister` på `PalladiumRegistryKeys.COST_SERIALIZER` (mønster: `WFCostSerializers`).
  - Palladium-verdier `stark_fusion:suit_power` og `stark_fusion:suit_power_capacity` (`PalladiumRegistryKeys.VALUE_SERIALIZER`) for energistolpen i power-JSON.
  - `SuitPowerTicker` (server, `PlayerTickEvent.Post`): hvert tick – lad batteri med `tier.chargePerTick()` (0 hvis T2-kjerne tom), trekk `baseDrain` + evt. flygeforbruk, tick reaktorkjerne, `clampToCapacity` når kapasitet endres. Tom batteri (uten reserve) → slå av Palladium-flyging; ved 0 % totalt → flygetype byttes til glideflyging (reserve brukes kun til glid + HUD).
- Kapasitet = `resolve(entity).data().tier().capacity()`; batteriet ligger på brystplaten.

- [ ] **Step 1:** Unit-tester: `heavierArmorDrainsMore()`, `ascendingCostsMore()`, `t1ForcesCooldownAfter200Ticks()` (simuler 200 `next(true, T1)` → `canFly == false`; 100 `next(false, T1)` → `true`), `t2NeverLimited()`.
- [ ] **Step 2:** GameTests: `chargesFromImplant` (implantert T1, Mark II på, 100 ticks stille → `stored > 0`), `emptyCoreStopsCharging`, `removingChestplateKeepsBatteryOnItem` (ta av brystplaten → batteriverdien ligger på item-et), `costBlocksAbilityWhenEmpty`.
- [ ] **Step 3:** Kjør → FAIL.
- [ ] **Step 4:** Implementer.
- [ ] **Step 5:** Kjør → PASS.
- [ ] **Step 6:** Commit «draktstrøm, forbruk og flygegrense».

---

### Task 7: Ladebenk med FE

**Files:**
- Create: `block/SFBlocks.java`, `block/ChargingBenchBlock.java`, `block/ChargingBenchBlockEntity.java`, `gametest/ChargingBenchGameTests.java`, blockstate/modell/loot/oppskrift-JSON

**Interfaces:**
- Consumes: `SuitBatteryMath.charge`, `ReactorResolver` (via brystplatens egen komponent).
- Produces: blokk `stark_fusion:charging_bench` med ett item-slot (brystplate) og intern FE-buffer 100 000 FE; eksponerer NeoForge `Capabilities.Energy.BLOCK` (tar imot, gir ikke ut). Overfører opptil 1 000 FE/tick til brystplatens batteri.
- Kapasitet for en brystplate i benken = tier til reaktoren *montert* i den. Brystplate uten montert reaktor lades ikke (spilleren med implantat lader fra brystet sitt).

- [ ] **Step 1:** GameTests: `benchAcceptsFe` (sett inn 50 000 FE via capability → buffer 50 000), `benchChargesMountedSuit` (Mark II med montert T2 → batteri øker), `benchNeverOverfills` (stort FE-overskudd → `stored + reserve == 400 000`), `benchIgnoresSuitWithoutReactor`.
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer blokk, block entity, enkel GUI (slot + FE-stolpe) og oppskrift (jern + redstone + `stark_fusion:palladium_ingot`).
- [ ] **Step 4:** Kjør → PASS. Manuell sjekk hvis Mekanism finnes i dev-miljøet er valgfri.
- [ ] **Step 5:** Commit «ladebenk med FE».

---

### Task 8: Palladium-malm og Mark I–III-drakter

**Files:**
- Create: `addon/stark_fusion/suit_set/{mark_1,mark_2,mark_3}.json`, `data/stark_fusion/palladium/power/suit/{mark_1,mark_2,mark_3}.json`, worldgen for `stark_fusion:palladium_ore` / `deepslate_palladium_ore`, oppskrifter, `lang/en_us.json`, `lang/nb_no.json`, placeholder-teksturer
- Test: `gametest/SuitSetGameTests.java`

**Interfaces:**
- Consumes: kost `stark_fusion:suit_power`, verdier `stark_fusion:suit_power` / `stark_fusion:suit_power_capacity`, `SFDataComponents.SUIT_BATTERY`.
- Produces: drakter som Palladium gir krefter når hele settet er på.

Innhold (følg Pym-draktens JSON-oppsett; energistolpe «suit_power» med farge `F2C94C`):

| Drakt | Rustning (hode/bryst/bein/sko) | Evner (kost i FE per bruk eller per tick) |
|---|---|---|
| Mark I | 3/8/6/3, treg (-15 % fart) | flammekaster (150/tick), rakettbooster: kort hopp oppover (5 000), ingen flyging |
| Mark II | 2/6/5/2 | flyging (via ticker), repulsor (2 000), uni-beam (10 000); ising: over y=200 i 100 ticks → flyging av til under y=180, JARVIS-melding |
| Mark III | 3/7/6/3 | som Mark II uten ising |

Mark II og III får også «Reroute everything»: tømmer hele `stored` i ett repulsorskudd med skade = `stored / 10 000` (maks 40), krever minst 25 % og har 600 ticks nedkjøling. Legg til GameTest `rerouteEmptiesBattery` i Step 1.

Malm: genereres i overworld y −32 til 32, som kobber-sjeldenhet; smeltes til `stark_fusion:palladium_ingot`; 9 `palladium_nugget` = 1 ingot. Oppskrifter (vanlig crafting til fabricatoren kommer i plan 2): Mark I av jern + skrap (jernblokker), Mark II krever Mark I-brystplate + palladiumbarrer, Mark III krever Mark II-del + gull (gull-titan-legering fikser ising). `arc_reactor_mk1`: 16 palladium nuggets + kobber + redstone; `arc_reactor_mk2`: `arc_reactor_mk1` + palladiumbarrer + glass; `palladium_core`: 4 palladiumbarrer + redstone.

- [ ] **Step 1:** GameTests: `fullMark2GrantsPower` (hele settet på → Palladium-power `stark_fusion:suit/mark_2` aktiv), `partialSetGrantsNothing`, `mark2IcesAboveY200`, `mark3DoesNotIce`.
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Skriv JSON, worldgen, oppskrifter, lang (norsk og engelsk).
- [ ] **Step 4:** Kjør → PASS. `./gradlew runClient`: lag Mark II i overlevelse, fly, se energistolpen synke.
- [ ] **Step 5:** Commit «Mark I–III og palladium-malm».

---

### Task 9: JARVIS-varsler i HUD

**Files:**
- Create: `logic/JarvisAlertTracker.java`, `network/JarvisAlertPayload.java`, `client/JarvisHudOverlay.java`, `client/JarvisMessages.java`, lydfiler/`sounds.json`
- Test: `src/test/java/net/starkfusion/logic/JarvisAlertTrackerTest.java`

**Interfaces:**
- Consumes: `SuitBatteryMath.percent`, `SuitPowerTicker` (kaller tracker hvert 10. tick for spillere med drakt Mark II+).
- Produces:
  - `enum JarvisAlert { POWER_40, POWER_20, POWER_15, COUNTDOWN, POWER_CRITICAL_5, BACKUP_POWER, ICING, TOXICITY_STAGE }`.
  - `record JarvisAlertTracker(Set<JarvisAlert> fired, int lastPercent)` med `Result update(int percent)` → `record Result(JarvisAlertTracker next, List<JarvisEvent> events)`; `record JarvisEvent(JarvisAlert alert, int percent)`. Grenser: 40, 20, 15; `COUNTDOWN` for hver av 13, 11, 7; `POWER_CRITICAL_5` under 5; `BACKUP_POWER` ved 0. Hver grense re-armeres først når prosent ≥ grense + 5.
  - Payload server→klient `JarvisAlertPayload(JarvisAlert alert, int percent)`.
  - Klient: HUD-overlay (strømprosent, farge gul ≤40, rød ≤10), tekstlinje fra JARVIS i 3 s med lyd. Under 5 % låses repulsor/uni-beam (betingelse i power-JSON: `palladium:energy_bar` / egen condition på `suit_power` ≥ 5 %).

Tekster (nb_no; en_us bruker filmreplikkene): 40 % «Strøm på 40 prosent, sir.» · 20 % «Strøm redusert til 19 prosent.» · 15 % «Med bare 15 prosent strøm anbefaler jeg å lande.» · nedtelling «13 %… 11 %… 7 %…» · 5 % «Strømnivå kritisk. Våpen deaktivert.» · 0 % «Kjører på nødstrøm.» · ising «Isdannelse oppdaget.» · forgiftning «Blodtoksisitet: {n} %.»

- [ ] **Step 1:** Unit-tester: `firesEachThresholdOnce()` (100→39 gir POWER_40; 39→38 gir ingenting), `rearmsAfterFivePoints()` (39→45→39 gir POWER_40 igjen; 39→43→39 gir ikke), `bigDropFiresAllCrossed()` (50→14 gir POWER_40, POWER_20, POWER_15 i den rekkefølgen), `countdownAt13_11_7()`, `backupAtZero()`.
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer tracker, payload, overlay, meldinger og lyd; send også ICING (Task 8) og TOXICITY_STAGE (Task 5) gjennom samme kanal.
- [ ] **Step 4:** Kjør → PASS. `./gradlew runClient`: fly Mark II til tomt batteri, se alle varsler i rekkefølge og at våpen låses under 5 %.
- [ ] **Step 5:** Commit «JARVIS-varsler i HUD».

---

### Task 10: Serverinnstillinger og hardcore-modus

**Files:**
- Create: `SFConfig.java`
- Modify: `power/SuitPowerTicker.java`, `effect/ToxicityEffects.java`
- Test: `gametest/ConfigGameTests.java`

**Interfaces:**
- Produces: `SFConfig.SERVER` (`ModConfigSpec`, type SERVER) med `hardcoreImplant` (bool, standard `false`), `toxicityGainMultiplier` (double, 1.0), `reactorCapacityMultiplier` (double, 1.0). Flere innstillinger (PvP, EMP, ødeleggelse) kommer i plan 3.
- Hardcore av: implantert reaktor tom/fjernet → treghet II + svakhet II til den er i gang igjen. Hardcore på: i tillegg 1 skade hvert 40. tick.

- [ ] **Step 1:** GameTests: `emptyImplantSlowsByDefault`, `hardcoreImplantDamages`, `capacityMultiplierScales`.
- [ ] **Step 2:** Kjør → FAIL.
- [ ] **Step 3:** Implementer.
- [ ] **Step 4:** Kjør → PASS. Full kjøring: `./gradlew test runGameTestServer` → alt grønt.
- [ ] **Step 5:** Commit «serverinnstillinger».
