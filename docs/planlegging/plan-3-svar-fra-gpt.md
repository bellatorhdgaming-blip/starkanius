# Plan 3 – gjennomgang og anbefalinger fra GPT

## 1. Svar på spørsmål 1–7

### 1. Er det riktig å dele plan 3 i 3a, 3b og 3c?

Ja, behold tredelingen, men del 3c internt i to spillbare milepæler. Bygg Mark XLII og Hulkbuster først, deretter Veronica med oppskyting, levering og reservedeler. Da kan selve draktene testes uavhengig av satellittsystemet.

### 2. Hvor stor skal akseleratoren være?

Jeg anbefaler **9×9 med én blokk høy ring**, et åpent sentrum og en kontrollblokk som inngår i ringen. La kostnaden ligge i spesialiserte magneter, kjøleenheter og komponenter fra T2, slik at maskinen krever et ordentlig verksted uten å bli upraktisk å plassere. En større ring gir ikke nødvendigvis mer interessant spilling.

### 3. Hva skal grunnstoffet koste?

Jeg foreslår følgende utgangspunkt for én produksjon av nytt grunnstoff, med ett grunnstoff per T3-reaktor.

| Ressurs | Forslag |
|---|---:|
| Palladiumbarrer | 16 |
| Diamanter | 4 |
| Netherite-skrap | 2 |
| Avanserte komponenter laget i fabricatoren | 4 |
| Strøm | 4 800 000 FE |
| Maksimalt strømforbruk | 400 FE/t |
| Korteste produksjonstid | 10 minutter |

Med dagens generator på 40 FE/t tar dette 100 minutter med én generator, 25 minutter med fire og 10 minutter med ti, forutsatt kontinuerlig drift ved 20 TPS. La selve akseleratoren være den største engangsinvesteringen, og behold materialkostnaden per produksjon slik at venner med store eksterne strømanlegg fortsatt må bygge og samle ressurser.

### 4. Hvor er Mark VII når den ikke er på deg?

Bruk et fysisk draktstativ som armbåndet kobles til, med **128 blokkers rekkevidde** i samme dimensjon som utgangspunkt. Stativet oppbevarer de faktiske draktdelene og kan lade drakten fra basens strømnett. Både stativet og mottakeren må være i lastede områder, ellers får spilleren en forståelig feilmelding fra JARVIS eller armbåndet.

### 5. Hva holder verkstedreaktoren stabil?

Begge deler, men med forskjellige oppgaver. Kjølevæske skal kunne automatiseres og redusere stabilitetstapet, mens manuell kalibrering gjenoppretter stabiliteten og krever en utskiftbar komponent. Vedlikeholdsbehovet bør følge faktisk strømproduksjon, slik at en ubrukt reaktor ikke ødelegger basen mens eieren er borte.

### 6. Skal Mark XLII bare skille seg på utseende?

Gi Mark XLII muligheten til å sende enkeltdeler til deg selv og, etter hvert, til en venn som godtar leveringen. Mark VII skal være best på rask påkledning av en komplett drakt, mens XLII skal være best på fleksibel påkledning og utskifting av deler. Bruk samme modulbudsjett som andre drakter på tilsvarende nivå.

### 7. Hvem eier Veronica?

Jeg anbefaler **en delt Veronica med tilgang gjennom fysiske fjernkontroller** som kobles til satellitten ved oppskytningsrampen. Flere venner kan dermed bruke samme satellitt, lager og nedkjøling uten permanente spilleropplåsinger eller krav om et eget lagsystem. Hver satellitt må ha sin egen identitet, slik at flere vennegjenger kan bygge hver sin.

## 2. Hull

### 1. T3 må faktisk kurere eksisterende forgiftning

Utkastet sier at T3 ikke gir forgiftning, men designet sier også at T3 er den eneste kuren.

Dagens kode har en viktig forskjell her. `ToxicityModel` har en nedre grense for forgiftning mens palladium er implantert, men `ToxicityGameTests` forventer at lindrende behandling kan få verdien helt ned til null etter at implantatet er fjernet.

**Hva går galt i spillet:** Spilleren kan omgå hele behovet for T3 som kur ved å ta ut reaktoren og bruke behandling. Alternativt kan spilleren bygge T3 og fortsatt sitte igjen med gammel forgiftning.

**Anbefaling:**

- En implantert T3 fjerner eksisterende forgiftning og tilhørende negative effekter.
- Fjerning av T1/T2 stopper ny forgiftning, men kurerer ikke eksisterende forgiftning fullstendig.
- En T3 montert i drakten kurerer ikke automatisk en spiller som fortsatt har et palladiumimplantat.
- Oppdater de eksisterende testene slik at de følger designets §6.

Dette er en eksisterende konflikt mellom kode og design som bør avklares før 3a bygges.

### 2. Flyvende draktdeler trenger én sikker overføringsmekanisme

Utkastet nevner død, utlogging og dimensjonsbytte, men mangler regler for samtidige kall og endringer underveis.

**Hva går galt i spillet:** To spillere kan kalle samme drakt samtidig, en spiller kan ta en del ut av stativet under levering, eller mottakeren kan rekke å ta på annen rustning. En serveromstart kan etterlate drakten både i stativet og hos spilleren.

**Anbefaling:** La serveren holde oversikt over hvor hver fysisk draktdel befinner seg gjennom hele leveringen.

| Tilstand | Hvor delen hører hjemme |
|---|---|
| Lagret | Stativet eller Veronica-lageret |
| Reservert | Låst til én bestemt levering |
| Under levering | Lagret i den aktive leveringen |
| Montert | Spillerens rustningsplass |
| Avbrutt | Returneres til lageret eller sikker oppbevaring |

Den flyvende modellen skal bare vise bevegelsen. Selve gjenstanden må alltid ha nøyaktig én autoritativ lagringsplass.

Bevar batteri, reaktor, moduler, utseende og øvrige data gjennom hele overføringen. Registrer også hva som skjer hvis stativet ødelegges underveis.

Denne mekanismen bør gjenbrukes av Mark VII, XLII og Veronica.

### 3. Verkstedreaktoren mangler en fullstendig driftsøkonomi og sikkerhetsmodell

Stabilitet alene hindrer ikke nødvendigvis gratis, uendelig strøm. Hvis kjølevæske er gratis vann og kalibrering bare er et knappetrykk, kan reaktoren fortsatt erstatte alle andre strømkilder nesten uten kostnad.

**Hva går galt i spillet:** Spillere bygger mange reaktorer, automatiserer bort hele ulempen eller utløser en overbelastning i en annens verksted. Spillere kan også forsøke å nullstille nedtellingen ved å fjerne kontrollblokken eller forlate området.

**Anbefaling:**

- Kjølevæske må inneholde en ressurs som faktisk forbrukes.
- Kalibrering krever en fysisk vedlikeholdskomponent.
- Stabilitetstap følger belastningen.
- Fullt energilager uten strømuttak stopper produksjonen.
- Kritisk nedtelling lagres gjennom omstart og lasting av området.
- Manuell nødstopp må være tilgjengelig under nedtellingen.
- Bypass må kreve en bevisst handling, eksempelvis en fysisk nøkkel og deretter aktivering.
- JARVIS må varsle om reaktorstabilitet hjemme, slik §7 krever.

Behold designets energistråle, ødelagte kjerne, intakte ramme og EMP som også treffer andre spilleres drakter med standardinnstillingene.

### 4. Hulkbuster mangler en definert modell for skader og reservedeler

Designet beskriver en ødelagt arm som kan erstattes midt i kampen. Ut fra dagens draktsystem er det ikke gitt hvordan en individuell arm skal eksistere som en skadet del når spilleren bruker vanlige rustningsplasser.

**Hva går galt i spillet:** Veronica kan ende som en knapp som gratis reparerer hele drakten. Alternativt kan spilleren miste moduler, reaktor eller tilpasset utseende når en enkelt del erstattes.

**Anbefaling:** Gi Hulkbuster egne skadeverdier for noen få definerte områder.

| Område | Konsekvens ved ødeleggelse |
|---|---|
| Venstre arm | Redusert slagkraft eller deaktivert venstre våpen |
| Høyre arm | Redusert slagkraft eller deaktivert høyre våpen |
| Bein | Ingen flyhopp og dårligere bevegelighet |
| Bryst | Redusert beskyttelse og begrenset effekt |

En reparasjonskapsel bruker en passende reservedel fra Veronica-lageret og gjenoppretter bare det aktuelle området.

Avklar også hva som skjer med rustningen spilleren allerede har på når Hulkbuster monteres, og hvor den befinner seg når Hulkbuster returnerer.

### 5. Det mangler regler for lastede områder og serverbelastning

Enkeltvis virker en ring på 9×9, flyvende draktdeler og en reaktor med EMP ganske beskjedent. Problemet kommer når mange spillere bygger flere maskiner og bruker dem samtidig.

**Hva går galt i spillet:** Serveren kan få merkbare forsinkelser dersom alle multiblokker undersøker hele strukturen hvert tick, draktdeler beregner kompliserte flyruter eller satellitter holder store områder lastet.

**Anbefaling:**

- Valider multiblokker ved relevante blokkendringer, oppstart og med sjeldne sikkerhetskontroller.
- La bare kontrollblokken håndtere maskinens løpende drift.
- Unngå permanent lasting av områder for Mark VII og Veronica.
- Beregn EMP-treff én gang ved overbelastning.
- Begrens antall samtidige leveringer per stativ og satellitt.
- La klienten håndtere mest mulig av røyk, lys og flyanimasjoner.
- Test flere samtidige maskiner og leveringer på en dedikert server.

Veronica bør være lagrede satellittdata etter oppskyting, slik designet beskriver, uten en satellitt som kontinuerlig simuleres høyt over verden.

## 3. Bedre idéer

### 1. Gjør akseleratoren til et byggeprosjekt med flere produksjonstrinn

**Arbeidskostnad: Middels**

En ring laget av mange identiske blokker kan bli en dyr oppskrift som spilleren gjennomfører én gang og deretter glemmer.

Jeg foreslår at ringen består av noen få forskjellige funksjonelle blokker.

| Komponent | Antall | Funksjon |
|---|---:|---|
| Kontrollblokk | 1 | Oppskrift, status og feilsøking |
| Akseleratormagneter | 8 | Dyre komponenter fra fabricatoren |
| Kjøleenheter | 4 | Krever bearbeidede materialer |
| Energiinnganger | 2 | Tilkobling til FE-nettet |
| Ringsegmenter | Resten | Selve konstruksjonen |

La spilleren først lage et ustabilt målmateriale i fabricatoren og deretter bearbeide det i akseleratoren til det nye grunnstoffet.

Kontrollblokken kan vise nøyaktig hvilke komponenter som mangler, og hvor de skal stå.

Dette gir flere grunner til å bygge ut verkstedet, åpner for arbeidsdeling mellom venner og gjør eksisterende maskiner relevante gjennom T3.

### 2. Gi verkstedreaktoren tre driftsmoduser

**Arbeidskostnad: Lite**, dersom belastningsstyrt stabilitet bygges inn fra starten.

| Modus | Forslag til effekt | Vedlikehold |
|---|---:|---|
| Økonomi | 200 FE/t | Lavt |
| Normal | 600 FE/t | Moderat |
| Maksimal | 1 200 FE/t | Høyt |

Tallene er utgangspunkter for spilling og balansering. Dagens generator produserer 40 FE/t, så normal drift tilsvarer 15 eksisterende generatorer.

La maksimal drift bruke mer kjølevæske og stabilitet per produsert FE enn økonomidrift. Da får spilleren et praktisk valg mellom langsiktig effektivitet og rask produksjon.

Det gir også bypass-knappen en tydelig plass som en separat, farlig funksjon.

### 3. Gjør Veronica til en faktisk logistikkoppgave for vennegjengen

**Arbeidskostnad: Middels**

Oppskytningsrampen bør fortsette å være nyttig etter oppskytingen som satellittens forsyningsstasjon.

Der kan spillerne:

- Lade Veronica med FE.
- Fylle på konkrete reservedeler.
- Koble til nye fjernkontroller.
- Se hvilke drakter og deler som er tilgjengelige.
- Se hvem som har en aktiv levering.
- Se gjenværende nedkjøling.

Veronica skal ikke kunne levere en del den mangler, og en ødelagt del skal ikke automatisk bli reparert ved retur.

Bruk felles nedkjøling per satellitt, slik at fire fjernkontroller ikke gir fire ganger så mange leveringer.

Det gir én spiller muligheten til å bygge og vedlikeholde verkstedet mens en annen bruker Hulkbuster ute i verden, uten at noen trenger personlig teknologifremgang.

## 4. Kutt

Jeg ville beholdt alle hovedfunksjonene i designet, men utsatt følgende detaljer.

| Funksjon | Anbefaling | Grunn |
|---|---|---|
| Avansert flyrute rundt bygninger for Mark VII | Utsett | Kostbart å gjøre stabilt og effektivt på server |
| Mark XLII som sender deler til venner | Utsett til egen påkledning fungerer | Krever samtykke, avbruddshåndtering og flere samtidige mottakere |
| Eget omfattende væskesystem | Utsett | Kjølevæskebeholdere som gjenstander er tilstrekkelig i første versjon |
| Fysisk satellitt som beveger seg i bane | Dropp | Designet åpner allerede for at Veronica eksisterer som lagrede data etter oppskyting |
| Individuell skade på hver finger, skulder og rustningsplate | Dropp | Noen få funksjonelle skadeområder gir nok dybde |
| Automatisk levering på tvers av dimensjoner | Utsett | Kompliserer lasting, retur og sikker oppbevaring |
| Flere størrelser på partikkelakseleratoren | Utsett | Én godt balansert konstruksjon er nok for T3 |
| Eget lag- og rettighetssystem | Utsett | Fysiske fjernkontroller kan dekke behovet på den private serveren |

Jeg ville **ikke** kuttet manuell nødstopp, JARVIS-varsler, Hulkbusters retur, reservedeler eller Veronicas oppskytningsrampe. Disse er allerede sentrale deler av det bindende designet.

## 5. Usikkert

Følgende må sjekkes i koden før den endelige implementeringsplanen skrives.

| Område | Hva som må sjekkes |
|---|---|
| **T3-reaktoren** | `ReactorTier` har foreløpig bare T1 og T2. Sjekk alle steder som antar at det bare finnes to nivåer, inkludert lagring, oppskrifter, konfigurasjon, HUD og modulbudsjett. |
| **T3 som kur** | `ToxicityModel`, `ToxicityEffects` og `ToxicityGameTests` må gjennomgås samlet. Eksisterende forventning om at behandling kan nå null uten implantat, må avstemmes mot §6. |
| **Implantat og montert reaktor** | `ReactorResolver` prioriterer allerede implantatet. Sjekk at denne prioriteringen fortsatt gir ønsket resultat når en spiller kombinerer et T2-implantat med en T3 i drakten. |
| **EMP og batteri** | `SuitPowerTicker` og `SuitPowerBuffer` håndterer strøm som ikke nødvendigvis er skrevet tilbake til brystplaten ennå. Sjekk hvordan EMP kan tømme batteriet uten at bufret strøm kommer tilbake etterpå. Avklar også nødreserven. |
| **Lading etter EMP** | Reaktoren lader normalt batteriet hvert tick. Mål hvor lenge EMP faktisk setter en T3-drakt ut av funksjon før dere vurderer ytterligere effekter. |
| **Flyvende draktdeler** | Må sjekkes i koden hvordan Palladium 5 og NeoForge 26.1.2 håndterer trinnvis påkledning, rustningsbytte, synkronisering og aktivering av draktens evner. |
| **Mark XLII** | Må sjekkes i koden hvilke evner som virker med en ufullstendig drakt. En enkelt hanske skal ikke utilsiktet aktivere alle evnene til et komplett sett. |
| **Hulkbusters størrelse** | Designet foreslår Palladiums størrelsesevne. Må sjekkes i koden at den fungerer med faktisk kollisjon, treffområde, kamera, bevegelse, lave tak og retur til normal størrelse. |
| **Hulkbusters skadeområder** | Må sjekkes i koden hvordan treff kan knyttes til individuelle deler uten å erstatte hele det eksisterende rustningssystemet. |
| **Multiblokker** | Må sjekkes i koden hvordan blokkendringer, delvis lastede konstruksjoner og omstart kan håndteres uten kontinuerlig kontroll av alle blokkene. |
| **Veronica-lagring** | Må sjekkes i koden hvilken verdenslagring i 26.1.2 som egner seg for satellittidentitet, faktisk inventar, aktive leveringer og nedkjøling på tvers av omstarter. |
| **JARVIS** | Må sjekkes i koden hvordan dagens varsler kan utvides til reaktorstatus hjemme og Veronica-kommandoer uten kontinuerlig nettverkstrafikk. |
| **Strøm og automatisering** | Kontroller hvordan eksisterende `EnergyHandler`, `Capabilities.Energy.BLOCK` og `Capabilities.Item.BLOCK` brukes. Nye maskiner må kunne drives med både egen generator og ekstern FE uten obligatoriske avhengigheter. |
| **Mark V-kofferten** | Plan 2 er ikke ferdig. Gå gjennom den endelige løsningen for lagring og påkledning i kofferten før det utvikles en separat løsning for Mark VII. |

### Anbefalt testgrunnlag før hver del godkjennes

**3a**

- Produksjonen stopper ved strømmangel og fortsetter med riktig fremdrift.
- En ødelagt eller ufullstendig ring kan ikke produsere grunnstoff.
- Omstart under produksjon gir verken gratis resultat eller tap av materialer.
- T3 kurerer gammel forgiftning og gir ingen ny forgiftning.
- T3 har høyere kapasitet og ladetakt enn T2.
- To samtidige armbåndskall kan aldri kopiere samme drakt.
- Død, utlogging, dimensjonsbytte og ødelagt stativ under levering bevarer alle draktdelene og dataene deres.

**3b**

- Kalibrering og kjølevæske har målbar effekt på driften.
- En ubrukt reaktor kan ikke produsere gratis energi eller slite seg ut unødvendig.
- Kritisk nedtelling overlever omstart.
- Manuell nødstopp fungerer.
- Bypass utløser tilsiktet overbelastning.
- EMP treffer riktige drakter innenfor radiusen og tømmer faktisk lagret strøm.
- Standardinnstillingene bevarer rammen og omkringliggende blokker.

**3c**

- Mark XLII kan levere enkeltdeler uten å overskrive annen rustning.
- Hulkbuster kan ikke monteres der det er for lite fysisk plass.
- Hulkbuster har korte flyhopp og kan ikke bruke vanlig flyging.
- Veronica kan ikke levere uten nødvendige deler, strøm og tilgjengelig nedkjøling.
- To spillere kan ikke få samme Hulkbuster eller bruke samme reservedel.
- Mislykket landing bevarer drakten.
- Reparasjon bruker riktig reservedel og bevarer øvrige draktdata.
- Retur fungerer etter kamp, utlogging og serveromstart.
- Flere samtidige leveringer og maskiner testes på dedikert server.

Ren logikk bør dekkes med JUnit, verdensavhengig oppførsel med GameTests og modeller, animasjoner, HUD og faktisk spillbalanse med manuell spilling.

**Min samlede anbefaling:** Behold 3a, 3b og 3c. Prioriter en felles, sikker mekanisme for draktoverføring allerede i 3a, og gjør materialbearbeiding, verkstedutbygging og vedlikehold til det som forlenger fremgangen. Store FE-krav alene vil neppe holde en vennegjeng med automatisering og ekstern strøm opptatt særlig lenge.

Alle tall er forslag til første balanseringsrunde. Ingen filer er endret, og ingen tester er kjørt i denne planleggingsgjennomgangen.