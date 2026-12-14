# Stark Fusion – designdokument

*Dato: 2026-12-14. Status: utkast til godkjenning.*

## 1. Hva og hvorfor

Stark Fusion er en Minecraft-mod for **NeoForge 26.1.2** som gir hele «Tony Stark-fantasien»: bygge et verksted, lage arc reactorer og Iron Man-drakter, fly med en AI (JARVIS) som snakker til deg i HUD-en, og helt til slutt bli – eller bygge – en syntezoid som Vision.

Den er laget for **eieren og vennene hans**, på egen server, ikke for publisering. Inspirasjonen er Lucrafts gamle Iron Man-mod for 1.12.2, men med mye mer fra filmene og tegneseriene.

**Hvorfor den finnes:** vennegjengen vil ha et langsiktig mål ved siden av basebygging (Create, Mekanism) – noe som ikke er «ferdig og kjedelig etter to uker». Fremgangen er selve poenget.

**Navn:** «Stark Fusion», mod-id `stark_fusion`. Marvel-navn (Iron Man, JARVIS, Vision) kan brukes internt siden modden er privat, men navnet på modden er eget.

## 2. Mål, ikke-mål, anti-mål

**Mål**
- Lang, trinnvis fremgang drevet av å **bygge** teknologi, ikke av quests.
- Iron Man-drakter fra film og tegneserie som maler, pluss full tilpasning av utseende **og** evner.
- Arc reactor som rød tråd og flaskehals for fremgangen.
- JARVIS som en levende del av flyopplevelsen (HUD-meldinger, strømvarsler).
- Valgfritt endgame: bli Vision selv, eller bygge en Vision-hjelper.
- Spillbar alene og i lag (verksted kan bygges sammen eller hver for seg).

**Ikke-mål**
- Ingen quest-kjeder eller historie-oppdrag (Expo-modell-questen fra researchen er droppet).
- Ingen avhengighet av Create eller Mekanism. Basen påvirker ikke draktene.
- Ikke publisering/balansering for et stort publikum.
- Ingen andre Marvel-helter enn det som hører til Iron Man/Stark-teknologi og Vision/syntezoider.

**Anti-mål (ville vært en fiasko selv om det virker)**
- Spillerne er «ferdige» etter to uker.
- Verkstedreaktoren blir en gratis, uendelig strømkilde som gjør alt annet meningsløst.
- Ferdige Mark-drakter blir verdiløse fordi tilpassede drakter alltid er bedre – eller omvendt.
- Laggy server (unngå tunge KubeJS-løsninger).

## 3. Rammer

- **Minecraft 26.1.2, NeoForge** (krever Java 25).
- **Palladium 5.x for 26.1.2** (finnes: 5.0.1+26.1.2, NeoForge) som påkrevd avhengighet.
- Ingen påkrevde andre moder. Valgfri kompatibilitet: FE (NeoForge energy capability) slik at Mekanism/Create-addons kan levere eller motta strøm. JEI/Curios kan støttes valgfritt slik Worlds' Finest gjør.
- Modpack-oppsett hos brukeren: modene ligger i en TAGVA-mappe med AutoModpack.

## 4. Tilnærminger (valgt: A)

| | Tilnærming | Avveining |
|---|---|---|
| **A (valgt)** | Java-mod på toppen av Palladium, samme oppskrift som ThreeTAGs egen *Worlds' Finest* | Palladium gjør drakter, evner, energistolper, flyging og tilpasning via JSON; egen Java-kode for det unike. Avhengig av at Palladium oppdateres ved versjonsbytte. |
| B | Ren Palladium-addonpakke + KubeJS | Ingen Java, men multiblokker, FE og Vision-AI blir vanskelig/umulig, og KubeJS-addons kan gi lagg. |
| C | Egen NeoForge-mod uten Palladium | Full kontroll, men måneder med ekstra arbeid på drakt-/evne-/tilpasningssystem som Palladium allerede har. |

Brukeren valgte A.

**Referansemodell:** *Worlds' Finest* (ThreeTAG, `worlds-finest` 1.0.2+26.1.2). Struktur funnet i jar-filen:
- `addon/<modid>/suit_set/*.json` – draktsett (rustningsmateriale, slots, komponenter per del, f.eks. en «tank» i brystplaten med kapasitet).
- `data/<modid>/palladium/power/...` – krefter med `energy_bars`, `abilities` (tastebinding, kostnad), ikoner.
- Egne Java-pakker: `power/ability` (egne evnetyper), `entity/flight` (egne flytyper), `component`, `block/entity`, `menu`, `client/renderer`, `logic/{value,condition,action,cost}`, `datagen`.
- Palladium-datatyper brukt: `customization`, `customization_category`, `flight_type`, `item_upgrade`, `transformation`, `power`.

Pym-draktens partikkeltank i brystplaten (komponent + energistolpe + kostnad per evne) er direkte malen for draktbatteriet.

## 5. Fremgang (teknologistige)

Ingen quests. Fremgangen er **låst av gjenstander, ikke av spilleren** (brukerens beslutning): oppskriftene på et nivå krever materialer/komponenter fra forrige nivå, men det finnes ingen personlig «opplåsing». En venn kan lage og gi eller selge drakter, reaktorer og deler til andre – noen liker å bygge, andre å samle og automatisere.

```
Fabricator → T1 Mark I → T2 palladiumreaktor (Mark II/III)
→ partikkelakselerator (multiblokk) → nytt grunnstoff → T3 (Mark VII, XLII, Hulkbuster)
→ nanotech → T4 (Mark L / LXXXV) → syntezoid-kjerne → Vision (endgame, valgfritt)
```

Verkstedreaktoren (blokk) kommer på T3-nivå.

## 6. Arc reactorer og strøm

Bygger på researchrapporten `docs/research/Arc reactorer i film og tegneserier.md`.

**To ressurser:** brystreaktoren **lader** draktbatteriet. Drakten har eget batteri (Palladium energistolpe), slik draktene i filmene etter IM3 har.

**Hvor reaktoren sitter – spilleren velger (brukerens beslutning):**
- **Implantert i brystet** (eget kropps-slot, f.eks. data attachment): én reaktor lader den drakten man har på. **Bare implanterte T1/T2-reaktorer (palladium) gir forgiftning** – gassene går inn i blodet gjennom brystkassen.
- **Montert i drakten** (komponent i brystplaten, som Pym-tanken i Worlds' Finest): hver drakt har sin egen reaktor. **Ingen forgiftning.**
- **T4 nanotech-huset (brukerens beslutning):** en enhet som sitter *utenpå* brystet (eget bære-slot, ikke implantat). Krever ikke implantert reaktor. *Claudes valg:* Mark VII-deler som flyr til deg styres av armbånd/sender (som i Avengers), ikke av implantat. En implantert reaktor som går tom eller fjernes gir svakhet/treghet, ikke død (valgfri hardcore-innstilling kan gjøre det dødelig).

| Nivå | Reaktor | Mekanikk | Ulempe |
|---|---|---|---|
| T1 | Hulereaktor (Mark I) | Lages av skrap + palladium. Lav kapasitet. | Kan ikke fly lenge («never designed for sustained flight»): grense for sammenhengende flyging. |
| T2 | Palladiumreaktor | Høy effekt, utskiftbare palladiumkjerner som brukes opp. | Palladiumforgiftning (se under). |
| T3 | Nytt grunnstoff | Ingen forgiftning, høyere kapasitet/ladetakt. Grunnstoffet lages i partikkelakseleratoren. | Dyr å nå (multiblokk). |
| T4 | Nanotech-hus | Drakten deployeres fra brystenheten, selvreparasjon. | Nanitter brukes av reparasjon og våpen. |

**Palladiumforgiftning (implantert T1/T2):** toksisitetsverdi som stiger mens en implantert palladiumkjerne er i bruk, raskere ved høyt draktforbruk. Trinnvise effekter (svakhet → redusert maks-helse → periodisk skade). Klorofylldrikk og «lithium dioxide» lindrer, men kurerer ikke. Eneste kur: oppgrader til T3.

**Ekstern strøm (Claudes valg):** FE fra Mekanism/Create kan drive Stark Fusion-maskiner og lade draktbatteriet på en ladebenk. Reaktornivået bestemmer fortsatt batteristørrelse og flygetid, så ekstern strøm gjør ikke drakten sterkere.

**Batteri og mindre reaktor:** et batteri kuttes aldri ned når reaktoren er mindre enn den drakten sist ble ladet med; det lades bare ikke over reaktorens kapasitet.

**Strømforbruk i drakt:** grunnforbruk som skalerer med draktens tyngde/rustning, pluss flyging (stigning dyrere), repulsorer, og uni-beam (dyreste våpen).

**Verkstedreaktoren (blokk):**
- **Dyr multiblokk**, krever T3-kjerne. Produserer FE.
- **Stabilitet synker over tid** og må vedlikeholdes (kjølevæske/kalibrering). Lav stabilitet → lavere FE-produksjon først; kritisk → nedtelling til overbelastning (kan stoppes manuelt).
- **Overbelastning:** energistråle opp, EMP som tømmer draktbatterier i en radius, kjernen ødelegges; rammen står igjen og kan bygges opp på nytt.
- **Master bypass-knapp:** utløser overbelastningen med vilje som våpen (Tony vs. Stane).
- FE ut til andre moder er tillatt; Stark Fusion-maskiner tar også imot FE fra andre moder.
- Modden har egen strøm-vei før verkstedreaktoren (lavere-tier generator, f.eks. en enkel reaktor/ladebenk) slik at den står på egne bein. *Byggers valg:* nøyaktig hvilken tidlig generator.

## 7. JARVIS

- Snakker til spilleren i HUD-en mens han flyr, som tekstmeldinger (med lyd/pling). *Byggers valg:* om ekte stemmelinjer legges til senere.
- Strømvarsler hentet fra filmene: 40 % (gul, rolig) → ~19/15 % (muntlig varsel) → 13–11–7 % (nedtelling, rød HUD) → under 5 % (alarm, våpen låses) → 0 % (nødreserve: kun HUD, livsopphold, glideflyging for å lande).
- Andre varsler: ising i stor høyde for drakter uten oppgradert legering (Mark II), forgiftningsnivå, reaktorstabilitet hjemme.
- Evne «Reroute everything»: tømmer resten av strømmen i ett kraftig skudd.
- JARVIS er knyttet til drakten (finnes fra Mark II og oppover). *Byggers valg:* om JARVIS også finnes i verkstedet (f.eks. en terminal), så lenge det ikke blir en quest-giver.

## 8. Drakter og tilpasning

**Utseende:** draktene er 3D-modeller (Palladium model layers), med teksturer i vanlig Minecraft-oppløsning (1 piksel per modellenhet, ikke høyoppløst). Generatoren `tools/textures/gen_suits.py` lager modellene og teksturene. Mark II og III har hjelm som kan åpnes.

**Ferdige Mark-drakter som maler** (startliste – kan utvides):

| Nivå | Drakter | Signaturevner |
|---|---|---|
| T1 | Mark I | Tung, flammekaster, korte hopp/rakettbooster, ingen ekte flyging |
| T2 | Mark II, Mark III | Flyging, repulsorer, uni-beam; Mark II har ising |
| T2+ | Mark V (koffert), Mark VI | Mark V bæres som item og tas på i felt; Mark VI har laser |
| T3 | Mark VII, Mark XLII, Hulkbuster (Mark XLIV) | Draktdeler kommer flyvende til deg; Hulkbuster: se under |
| T4 | Mark L, Mark LXXXV | Nanotech: våpen formes etter behov, selvreparasjon |

**Hulkbuster (Mark XLIV) og Veronica-satellitten** (T3, ønsket av brukeren):
- **Drakten:** en stor, tung drakt utenpå spilleren. Spilleren skaleres opp, ca. 1,6×, med Palladiums størrelsesevne. Modellen er klumpete, med store skuldre, tykke armer og en stor reaktor. Den gir mye rustning og stor slagkraft og kan knuse blokker med slag, men er treg. Den bruker mye strøm og kan bare gjøre korte flyhopp, ingen vanlig flyging.
- **Veronica:** en satellitt-blokk som bygges i verkstedet og skytes opp. Etterpå finnes den bare som "Veronica i bane" for spilleren eller laget.
  - **Utløsing:** du kaller drakten med en Veronica-fjernkontroll eller med JARVIS-kommandoen "Send Veronica". En kapsel faller ned fra himmelen med lyd og røyk og lander der du sikter.
  - **Montering:** kapselen åpnes, og Hulkbusteren settes på deg del for del, slik som i Age of Ultron.
  - **Deler:** du kan be om nye deler midt i kampen. En ødelagt arm erstattes av en ny kapsel, som koster materialer fra Veronica-lageret.
  - **Lager og nedkjøling:** Veronica har sitt eget lager. Du fyller det med deler og strøm fra verkstedet. Etter hvert kall må Veronica kjøle seg ned.
  - **Retur:** når du tar av drakten, flyr den tilbake til Veronica.
- **Krav:** T3-reaktor, en ferdig partikkelakselerator og en Veronica-oppskytningsrampe (multiblokk). Veronica er dyr, men ikke endgame.

**Tilpasning (utseende + evner):**
- Utseende: farger, mønster, hjelm, plater, lysfarge på reaktor/øyne – via Palladiums customization-system.
- Evner: moduler (repulsor, uni-beam, flammekaster, laser, rakett, ekstra rustning …) settes inn i en drakt innenfor en grense satt av draktens chassis og reaktornivå.
- Mark-draktene er ferdige oppsett av utseende + moduler. Spilleren kan bruke dem 100 % filmriktig, eller ta en Mark som utgangspunkt og endre.
- Krav: tilpassede drakter skal ikke alltid slå Mark-draktene – samme modulbudsjett gjelder.
- Lages/endres i fabricatoren (eller en egen armor station). *Byggers valg:* om tilpasning skjer i fabricatoren eller i en egen blokk.

## 9. Syntezoider og Vision (endgame, valgfritt)

- Krever T4 + nanotech; en syntezoid-kjerne bygges (erstatter Mind Stone) i en egen «kokong»-blokk.
- Spilleren velger **enten** å bli syntezoid selv **eller** å bygge en Vision som hjelper. Ingen er påkrevd.
- **Bli Vision:** fasing gjennom vegger (tetthet), flyging uten drakt, strålevåpen fra pannejuvelen (solenergi/kjerne), **autopilot** der kroppen miner selv mens spilleren er AFK. Kroppen kan oppgraderes videre (f.eks. se malm gjennom stein).
- **Ulempe (bekreftet av brukeren):** som syntezoid kan du ikke bruke drakter – Vision kan allerede alt en drakt kan; kroppen oppgraderes i stedet.
- **Reversering (brukerens ønske):** spilleren kan gå tilbake ved å lage en ny menneskekropp og overføre bevisstheten sin dit. *Claudes forslag:* den forlatte Vision-kroppen blir stående som et tomt skall (entity/blokk) som spilleren senere kan overføre seg tilbake til – eller aktivere som Vision-hjelper. Overføringen er dyr, så det er et reelt valg.
- **Vision som hjelper:** egen entity med AI som følger/hjelper spilleren. *Byggers valg:* nøyaktig oppførsel; samme evnefamilie som over.
- **Byggemodus (brukerens ønske), både som Vision selv og Vision-hjelper:** spilleren gir Vision en schematic-fil (Create-schematic `.nbt` eller vanlig vanilla structure `.nbt`), sier **hvor materialene skal hentes fra** (kiste/inventar, markert) og **hvor bygget skal plasseres**. Vision bygger den blokk for blokk, som en Create Schematicannon. Create er ikke påkrevd: vanilla `.nbt` skal virke uten Create; Create-schematics leses når filene finnes. *Byggers valg:* hvordan fil velges (f.eks. item som «lastes» med schematic, eller liste fra schematics-mappen), byggetakt, og hva som skjer ved manglende materialer (pause + JARVIS/Vision-melding).

## 10. Andre avklarte valg (Claudes valg, kan endres)

- **Autopilot:** kun mens spilleren er innlogget og AFK, innenfor et begrenset område; stopper ved utlogging (unngår lagg og graving i andres baser).
- **Utseende og moduler lagres per drakt-item**, ikke per spiller, så man kan eie flere ulike drakter og gi dem bort. Palladiums customization brukes der det passer; resten lagres som item-komponenter.
- **PvP og ødeleggelse:** serverinnstillinger. Standard: overbelastning/EMP ødelegger ikke blokker, men tømmer drakter i radius (også andres).

## 11. Hva som er overlatt til den som bygger

- Alle tall: FE-kapasitet, ladetakt, forbruk, toksisitetsterskler, stabilitetstap, eksplosjonsradius. (Rapporten foreslår f.eks. 100k/400k/1,6M/6,4M FE per nivå som utgangspunkt.)
- Oppskrifter og materialer per Mark og reaktor, inkl. hvor palladium kommer fra (malm/drop).
- Modeller, teksturer, lyd.
- Partikkelakseleratorens form og drift.
- Navngivning i kode: unngå kollisjon med Palladium-biblioteket, f.eks. `stark_fusion:palladium_core`.
- Rekkefølge å bygge i (forslag: drakt + reaktor-kjernen først, JARVIS-HUD, så verkstedreaktor, så tilpasning, så syntezoider).
