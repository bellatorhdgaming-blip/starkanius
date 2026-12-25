# Stark Fusion – forslag til plan 4 og 5

Jeg ville gitt de to nivåene hver sin tydelige identitet. **T4 handler om å disponere begrensede nanitter i kamp. Vision handler om å bygge en kropp som også kan arbeide for deg.** Begge skal gi grunn til å fortsette å utvikle verkstedet.

Alle tall nedenfor er startverdier for testing. Jeg legger designdokumentet til grunn, inkludert at bare T3 kurerer palladiumforgiftning. Ingen foreslåtte designavvik.

## 1. PLAN 4 – Nanotech (T4)

### 4.1 – Nanittproduksjon

**Spilleren får:** En nanofabrikk som gir partikkelakseleratoren en fortsatt viktig rolle.

**Regler**
- Fabricatoren lager nanittsubstrat av gull, redstone og metall.
- Nanofabrikken bruker ett nytt grunnstoff, åtte substrater og 2,4 millioner FE til å lage 1 000 nanitter på minst fem minutter.
- Nanitter lagres i patroner på 1 000 enheter. Delvis brukte patroner beholder innholdet.
- Maskinen kan automatiseres og pauser ved strømmangel.

**Fare:** Automatisering gir uendelig billige nanitter, eller produksjonen blir så treg at ingen tør bruke våpnene.

**Tester:** Avbrutt produksjon, full utgang, omstart, samtidig automatisering og korrekt materialregnskap.

### 4.2 – Nanotech-hus og T4-strøm

**Spilleren får:** En utvendig brystenhet med egen reaktor, batteri og nanittlager.

**Regler**
- Krever én T3-reaktor, fire nye grunnstoffer og 2 000 nanitter.
- Batteri på 6,4 millioner FE. Ladetakt på 1,5 ganger T3. Lager på 4 000 nanitter.
- Huset fungerer uten implantat. Et eksisterende implantat bidrar ikke med ekstra lading.
- Ladebenken fyller batteriet. Patroner fyller nanittlageret. FE kan aldri erstatte nanitter.

**Fare:** Dobbel lading, gratis påfyll ved utstyrsbytte eller tap av lagrede ressurser.

**Tester:** Bytte mellom hus, implantat og vanlige drakter, EMP, død, utlogging og overføring til en venn.

### 4.3 – Mark L og deployering

**Spilleren får:** Den første nanodrakten, som vokser frem fra brystet over kroppen på omtrent ett sekund.

**Regler**
- Mark L-chassiset krever ytterligere 3 000 nanitter.
- Aktivering koster 5 000 FE. Inntrekking er gratis.
- Vanlig deployering bruker ingen nanitter. Den ferdige draktens materiale finnes allerede i huset.
- Krever ledige rustningsplasser. Huset kan ikke fjernes mens drakten er aktiv.
- Drakten beholder farger, moduler, batteri og skade mellom aktiveringer.

**Fare:** Duplisering ved avbrutt animasjon eller at spilleren mister eksisterende rustning.

**Tester:** Død og utlogging under begge animasjoner, spam av aktivering, opptatte plasser, dimensjonsbytte og samtidig Veronica-kall. Kontroller animasjonen med to klienter.

### 4.4 – Selvreparasjon og nanittstyring

**Spilleren får:** Automatisk reparasjon med valg mellom avslått, normal og prioritert reparasjon.

**Regler**
- Ett holdbarhetspoeng koster fem nanitter og 500 FE.
- Normal reparerer to poeng per sekund etter fem sekunder uten skade.
- Prioritert reparerer fire per sekund også i kamp.
- Spilleren kan reservere 0, 10 eller 25 % av lageret til reparasjon.
- JARVIS varsler ved 25 %, 10 % og tomt lager.
- Tomt lager stopper reparasjon og nanittvåpen. Grunnrustning, flyging og vanlige repulsorer fungerer fortsatt med strøm.

**Fare:** Udødelighet gjennom reparasjon eller utilsiktet tømming av hele lageret.

**Tester:** Vedvarende skade, nesten tomt batteri, reservegrense, fullt reparert drakt og samtidige våpenkostnader.

### 4.5 – Formbare våpen

**Spilleren får:** Tre nye moduler som former synlige våpen ved bruk.

| Våpen | Startverdier |
|---|---|
| Nanoblad | 10 skade, 4 nanitter og 2 000 FE per treff |
| Nanokanon | 18 skade, 25 nanitter og 25 000 FE, 2 sekunders nedkjøling |
| Nanomissiler | Fire missiler à 6 skade, 60 nanitter og 45 000 FE, 6 sekunders nedkjøling |

**Regler:** Vanlig modulbudsjett gjelder. Ingen blokkødeleggelse som standard. JARVIS låser våpnene under 5 % strøm. Avbrutt sikting er gratis frem til avfyring.

**Fare:** Missiler gir serverlagg, eller nanokanon gjør uni-beam overflødig.

**Tester:** Ressurstrekk én gang per angrep, bomskudd, PvP-innstillinger, manglende mål, treff gjennom vegger og sammenligning med T3-våpen.

### 4.6 – Mark LXXXV og ferdig T4-balanse

**Spilleren får:** En alternativ toppdrakt med eget utseende og kampstil.

- **Mark L:** Nanoblad, missiler og mobilitet.
- **Mark LXXXV:** Nanokanon, energi­skjold og uni-beam.
- Skjoldet reduserer frontal skade med 75 %, koster 1 000 FE per sekund og to nanitter per absorbert skadepoeng.
- Begge har samme modulbudsjett. Alle signaturmoduler kan monteres i tilpassede T4-drakter.
- Begge modellene og teksturene genereres med prosjektets eksisterende generatorer.

**Fare:** LXXXV blir en direkte oppgradering som gjør L verdiløs.

**Tester:** Identiske oppsett på begge chassis, skjoldretning, skjold mot store treff, tilpasning og sammenlignende kamptest mot samme fiender.

---

## 2. PLAN 5 – Vision og syntezoider

Jeg ville delt planen i **5a – kropp og krefter**, **5b – arbeid og hjelpere** og **5c – byggemodus**.

### 5.1 – Kokong og syntezoid-kjerne

**Spilleren får:** En ny endgame-maskin som fremstiller kunstige kropper.

**Regler**
- Kjerne krever ett T4-hus, åtte nye grunnstoffer, 12 000 nanitter og 32 millioner FE.
- Minst 30 minutters behandling.
- Kokongen viser fremdrift og manglende materialer. Den kan pauses.
- Et T4-hus må tømmes for drakt og moduler før det brukes som ingrediens.

**Fare:** Verdifullt utstyr forsvinner, eller produksjonen kan fullføres flere ganger.

**Tester:** Strømbrudd, demontering, omstart, samtidige brukere og avvisning av hus med innhold.

### 5.2 – Kropp, overføring og reversering

**Spilleren får:** Valget mellom å bli syntezoid og å aktivere kroppen som hjelper.

**Regler**
- Kroppen krever én kjerne og 4 000 nanitter.
- Overføring tar 30 sekunder og 4 millioner FE i kokongen.
- Syntezoider kan ikke bruke drakter, implantater eller nanotech-hus. Disse må legges bort først.
- Ny menneskekropp krever 2 000 nanitter, biologisk materiale og 8 millioner FE.
- Den forlatte syntezoiden blir et tomt skall som beholder kjernen og oppgraderingene.
- Død beholder valgt kroppstype. Reversering skjer i kokongen.

**Fare:** Dupliserte kropper, permanent fastlåst spiller eller gratis reversering gjennom død.

**Tester:** Avbrutt overføring på hvert stadium, død, full ryggsekk, to spillere ved samme kokong og aktivering av allerede brukt skall.

### 5.3 – Flyging, solenergi og pannestråle

**Spilleren får:** En selvstendig kropp med egen energimåler og synlige krefter.

**Regler**
- Kjernekapasitet på 3,2 millioner FE.
- Passiv produksjon på 20 FE/t, ytterligere 100 FE/t i direkte dagslys.
- Flyging koster 80 FE/t, hurtigflyging 240 FE/t.
- Pannestråle gir 16 skade for 20 000 FE med 1,5 sekunders nedkjøling.
- Kokongen kan lade kroppen. Tom kjerne gir kontrollert landing og vanlig gange.

**Fare:** Vision blir bedre enn alle drakter i enhver situasjon.

**Tester:** Dag, natt, tak, Nether, tom kjerne i luften, PvP og sammenligning med T4 i langvarig kamp.

### 5.4 – Tetthet og fasing

**Spilleren får:** Mulighet til å passere gjennom vegger og gjøre kroppen tung.

**Regler**
- Fasing varer maksimalt fire sekunder, koster 1 000 FE/t og har åtte sekunders nedkjøling.
- Ingen angrep, blokkbruk eller graving under fasing.
- Lagre siste sikre posisjon fortløpende. Avslutt der hvis spilleren står inne i en blokk.
- Ingen passering av verdensgrense, bedrock eller områder serveren har sperret.
- Tung form gir 40 % skadereduksjon, halv fart og ingen flyging.

**Fare:** Kvelning, gjennomfall gjennom verden og omgåelse av beskyttelse.

**Tester:** Tykke vegger, strømtap inni stein, lava, utlogging, dimensjonsgrenser og manglende lastede områder.

### 5.5 – Vision-hjelper

**Spilleren får:** En fysisk hjelper med modusene følg, vent, forsvar og returner.

**Regler**
- Bruker samme kjernekostnader og evneregler som spillerkroppen.
- Følger innenfor 4–8 blokker. Forsvarer innenfor 16 blokker.
- Angriper ikke spillere som standard.
- Kan parkeres i kokongen og overføres til en annen spiller gjennom en bevisst handling.
- Ved nederlag blir den en skadet kjerne som kan gjenoppbygges for 2 000 nanitter. Oppgraderinger beholdes.

**Fare:** Forsvunnet hjelper, duplisering, uønsket kamp eller dyr navigasjon.

**Tester:** Eier logger ut, portaler, fastkjøring, nederlag, omstart, eierskifte og flere hjelpere samtidig.

### 5.6 – Autopilot og kroppsoppgraderinger

**Spilleren får:** AFK-graving og videre utvikling av kroppen.

**Regler**
- Spilleren markerer et område på maksimalt 16 × 16 × 16 blokker og en mottakskiste.
- Starter etter 60 sekunder uten aktivitet og eksplisitt aktivering.
- Maksimalt én blokk per sekund, 5 000 FE per blokk.
- Respekterer nødvendig verktøy, vanlige drops og beskyttelse.
- Stopper ved spilleraktivitet, skade, utlogging, full kiste eller fare.
- Første oppgraderinger er malmsyn innenfor åtte blokker og forbedret solcelle.

**Fare:** Gratis ressursfarm, ødelagte baser og bortkastede drops.

**Tester:** Full kiste, fallende grus, lava, uknuselige blokker, beholdere, avbrudd og blokkendringer fra andre spillere.

### 5.7 – Schematic-import og forhåndsvisning

**Spilleren får:** Valg av byggefil, plassering, rotasjon og materialliste.

**Regler**
- Serveren tilbyr godkjente `.nbt`-filer fra en egen mappe.
- Støtt vanilla structure først, deretter Create-filer gjennom testing mot faktiske eksempelfiler uten Create installert.
- Maksimalt 64 × 64 × 64 i utstrekning og 20 000 blokker per bygg.
- Vis en gjennomsiktig forhåndsvisning med konflikter og manglende materialer.
- Avvis ukjente blokker, farlige data og ugyldige filer med forståelig forklaring. Ingen kopiering av beholdningsinnhold.

**Fare:** Feil formatantakelser, serverkrasj eller kopiering av verdifulle gjenstander.

**Tester:** Reelle filer fra begge kilder, ødelagte filer, overdreven datamengde, rotasjoner, manglende moder og fylte kister.

### 5.8 – Felles byggemodus

**Spilleren får:** Både egen Vision-kropp og hjelperen kan oppføre bygninger.

**Regler**
- Marker materialkiste eller inventar og velg byggepunkt.
- To blokker per sekund, 2 000 FE per blokk.
- Bygg nedenfra. Håndter støtteblokker før fakler, dører og lignende.
- Hopp over identiske blokker. Pause ved konflikt, manglende materiale eller utilgjengelig område.
- Trekk materialet én gang ved vellykket plassering.
- Lagre fremdrift. Ingen tvangslasting av områder.

**Fare:** Gratis blokker, feilvendte trapper, halve dører og overskriving av eksisterende bygg.

**Tester:** Omstart midt i bygging, konkurrerende uttak fra kisten, doble blokker, trapper, vann, beskyttede områder og identisk resultat med begge kroppstypene.

### Minste gode versjon

- **Første spillbare milepæl:** 5.1–5.5. Begge veiene fungerer, inkludert reversering.
- **Minste komplette plan 5:** Alle åtte oppgavene, med trygg støtte for vanlige byggeblokker og begge filtypene.
- **Senere utvidelser:** Flere kroppsoppgraderinger, avanserte redstone-konstruksjoner, spesialblokker fra andre moder, flere arbeidsordrer og mer avansert hjelper-AI.

Byggemodus og AFK-graving skal være med før plan 5 regnes som ferdig.

---

## 3. TUTORIAL – Stark Industries-håndboken

Håndboken er en fritt tilgjengelig oppslagsbok med søk, illustrasjoner og oppskrifter. Alle kapitler kan leses fra starten.

| Kapittel | Innhold |
|---|---|
| 1. Velkommen til verkstedet | Teknologistigen, samarbeid og hva du trenger for å komme i gang. |
| 2. Din første strøm | Tidlig generator, FE, ladebenk og strømtilkobling. |
| 3. Fabricatoren | Oppskrifter, materialer, produksjon og automatisering. |
| 4. Arc reactor | Forskjellen mellom reaktor og batteri. Implantat eller draktmontering. |
| 5. Mark I | Første drakt, flammekaster og korte raketthopp. |
| 6. Palladiumforgiftning | Symptomer, lindring og den permanente kuren. |
| 7. Første flytur | Mark II og III, styring, ising og sikker landing. |
| 8. JARVIS | HUD, strømvarsler, nødreserve og siste kraftskudd. |
| 9. Bygg din egen drakt | Moduler, budsjetter, farger, mønstre og Mark-maler. |
| 10. Drakter i felt | Mark V-kofferten og Mark VI-laseren. |
| 11. Et nytt grunnstoff | Illustrert monteringsveiledning for akseleratoren og T3-reaktoren. |
| 12. Tilkall drakten | Mark VII, XLII, stativer, sendere og rekkevidde. |
| 13. Strøm til hele basen | Verkstedreaktor, kjøling, kalibrering, EMP og bypass. |
| 14. Veronica | Oppskytning, lager, Hulkbuster og reservedeler. |
| 15. Nanoteknologi | Nanofabrikk, patroner, brysthus og deployering. |
| 16. Kamp med nanitter | Mark L, LXXXV, våpen, skjold og reparasjonsreserve. |
| 17. Kokongen | Syntezoid-kjernen, valget mellom kropp og hjelper og reversering. |
| 18. Livet som syntezoid | Fasing, tetthet, solenergi, oppgraderinger og autopilot. |
| 19. Din Vision-hjelper | Kommandoer, lading, eierskap og gjenoppbygging. |
| 20. Bygg fra tegninger | Filvalg, materialkiste, forhåndsvisning og feilretting. |

Vis spillerens faktiske tastebindinger og gjeldende serververdier. Lag hele håndboken på bokmål og engelsk.

---

## 4. LYDER

Forslag til 30 lydhendelser for hele modden. Bruk utelukkende dokumenterte CC0-opptak og lag egne kombinasjoner av disse. Oppbevar kilde, opphavsperson og lisens sammen med lydoversikten.

| # | Hendelse og tidspunkt | Karakter | Lengde | Sløyfe |
|---:|---|---|---:|:---:|
| 1 | Reaktor starter | Stigende elektrisk puls | 1,5 s | Nei |
| 2 | Reaktor i drift | Lav, varm resonans | 5 s | Ja |
| 3 | Reaktor stanser | Fallende summing | 0,8 s | Nei |
| 4 | Fabricator arbeider | Servoer og metallklikk | 4 s | Ja |
| 5 | Produksjon ferdig | Mekanisk lås og pling | 0,6 s | Nei |
| 6 | Draktdel monteres | Presist metallklakk | 0,3 s | Nei |
| 7 | Hjelm åpnes/lukkes | Lufttrykk og servo | 0,5 s | Nei |
| 8 | Mark V foldes ut | Raske metallsegmenter | 2 s | Nei |
| 9 | Flymotor starter | Kort trykkstøt | 0,5 s | Nei |
| 10 | Flyging | Kontrollert jetbrus | 4 s | Ja |
| 11 | Kraftig landing | Metallisk basslag | 0,7 s | Nei |
| 12 | Repulsorskudd | Skarp elektrisk impuls | 0,4 s | Nei |
| 13 | Uni-beam lades | Tiltakende resonans | 1,2 s | Nei |
| 14 | Uni-beam avfyres | Bredt energidrønn | 1 s | Nei |
| 15 | Laser aktiv | Høy, jevn summing | 2 s | Ja |
| 16 | Flammekaster aktiv | Trykksatt flamme | 3 s | Ja |
| 17 | Missil avfyres | Tenningsknepp og sus | 0,8 s | Nei |
| 18 | JARVIS-melding | Dempet digitalt pling | 0,2 s | Nei |
| 19 | JARVIS-advarsel | To tydelige pulser | 0,5 s | Nei |
| 20 | Kritisk strøm | Lav, rytmisk alarm | 2 s | Ja |
| 21 | Akselerator i drift | Roterende magnetlyd | 6 s | Ja |
| 22 | Reaktor ustabil | Ujevn industriell alarm | 3 s | Ja |
| 23 | Overbelastning og EMP | Dyp utladning med etterklang | 3 s | Nei |
| 24 | Draktdeler ankommer | Raskt luftsus | 0,8 s | Nei |
| 25 | Veronica-kapsel lander | Tungt sammenstøt og damp | 2 s | Nei |
| 26 | Hulkbuster beveger seg | Hydraulisk fottrinn | 0,6 s | Nei |
| 27 | Nanodrakt formes/trekkes inn | Metallisk kornstrøm | 1 s | Nei |
| 28 | Nanovåpen formes | Kort krystallinsk rasling | 0,3 s | Nei |
| 29 | Kokong gjennomfører overføring | Dyp puls som klarner | 3 s | Nei |
| 30 | Vision endrer tetthet | Myk, vibrerende resonans | 0,7 s | Nei |

Gjenbruk laserlyden til pannestrålen og vanlige blokklyder under bygging. Alle sløyfer må stoppe ved tilstandsbytte, utlogging og dimensjonsbytte. Begrens gjentatte varsler og gi lydhendelsene undertekster.

---

## 5. De fem største risikoene

| Risiko | Hva vi gjør |
|---|---|
| **1. Fremgangen blir enten for kort eller ren venting.** | Mål faktisk spilletid fra nytt verksted til T4 og Vision. Test med én og tre spillere. Juster materialbehov, produksjonskapasitet og aktive arbeidsoppgaver før vi øker ventetider. |
| **2. T4 og Vision gjør resten irrelevant.** | Sammenlign flyrekkevidde, skade, overlevelsesevne, ressursbruk og arbeidsnytte i faste scenarioer. Hulkbuster skal fortsatt være best til tunge slag, T4 til fleksibel kamp og Vision til spesialevner og arbeid. |
| **3. Utstyr eller kropper dupliseres og forsvinner.** | Gjenbruk overføringsprinsippet fra plan 3. Serveren har alltid én autoritativ plassering for hver verdifulle enhet. Test avbrudd, samtidige handlinger, død og omstart systematisk. |
| **4. Autopilot, fasing og bygging ødelegger verden.** | Bruk felles regler for tillatelser, områdegrenser, blokkendringer og ressursregnskap. Stopp ved usikkerhet. Test på en kopi av en bebygd serververden før funksjonene tas i vanlig bruk. |
| **5. To byggere lager inkompatible systemer og oppdager det sent.** | Avtal felles lagringsformat, energiregler og ansvar før hver delplan. Én endrer kode om gangen, den andre gjennomgår. Bekreft Palladium-muligheter mot installert versjon før detaljplanlegging. Mål serverytelse med flere samtidige spillere og hjelpere. |

**Felles ferdigkrav:** Hver oppgave skal ha relevante JUnit-tester for ren logikk, GameTests for verdensoppførsel og grønn samlet testkjøring. Visuelle funksjoner og samspill mellom spillere må i tillegg prøves med to klienter. Oppdater fremdriftsnotatet med avgjørelser og kjente begrensninger før neste oppgave.

Dette er et planforslag basert på det innlimte materialet. Ingen kode, API-støtte, lydfiler eller testresultater er verifisert i denne runden.