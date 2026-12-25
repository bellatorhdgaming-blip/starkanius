# Plan 2c: påkledning, HUD-oppstart og flyfølelse

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task.

**Goal:** Det å ta på og fly drakten skal føles som i filmene.
**Architecture:** Serveren flytter alltid hele drakten i ett trinn. En synkronisert tilstand på spilleren (metode, starttid, retning) styrer animasjonen, som bare er pynt. Platene flyttes med MoLang-`overrides`, samme teknikk som hjelmmasken.
**Tech Stack:** NeoForge 26.1.2, Java 25, Palladium 5.0.1, Python-generatoren.
**Spec:** `docs/planlegging/nye-funksjoner.md` pakke 1 og 6, `docs/superpowers/specs/2026-12-14-stark-fusion-design.md`.

## Global Constraints

- Ingenting kan mistes eller dobles ved avbrudd, død, utlogging, dimensjonsbytte eller omstart.
- Beskyttelsen fra rustningen gjelder fra delene er på. Våpen, flyging og moduler virker først når påkledningen er ferdig.
- Aldri lås kamera eller bevegelse, unntatt oppå monteringsplattformen (gå av = avbryt før delene er flyttet).
- Andre spillere ser og hører det samme. Den som begynner å se på midt i, ser riktig fremdrift.
- Alle fire lag på en del har like `overrides`. Høyst 55 bokser. Teksturer og modeller bare fra generatoren.
- Klientinnstilling «kort animasjon»: bare utseende, endrer ingen tider på serveren.
- All tekst på begge språk. Ingen avhengighet til andre moder.

## Regler etter GPTs gjennomgang (gjelder alle oppgaver)

- **Eierskap:** kilden (koffert, plattform) eier drakten til det ene ticket delene flyttes. Etterpå gjelder vanlige regler for det spilleren har på, også ved død og `keepInventory`. Ingen tilbakeføring etter flytting.
- **Bundet operasjon:** hver påkledning har en operasjons-id og husker hvilke deler den gjelder. Byttes en del, eller starter en ny operasjon, avbrytes den gamle. Pakking tar bare de delene den startet med, med strøm, moduler og skade.
- **Tid:** tilstanden har servertid og varighet. Klienten bruker verdenens synkroniserte tid, ikke sin egen teller.
- **Vanlig påkledning:** tas delene på for hånd, starter metoden `manual` når alle fire er på: 60 ticks (Mark I: 120, 60 hvis en annen spiller står innen 3 blokker). Våpen og flyging venter til den er ferdig. Dermed er riktig utstyr alltid raskere. Bytter du ut en del, starter den på nytt. Skade på drakten eller strømendringer starter den ikke.
- **Utlogging:** drakten er ferdig ved innlogging. Å logge ut og inn tar lengre tid enn sperren, så den lagres ikke.
- **Tidslinjer for alle:** Task 1 lager plate-tidslinje for Mark V, og en felles for Mark I, II, III og VI (nedenfra og opp: støvler, bein, bryst, armer, hjelm) som `manual` og `gantry` bruker.

## Review Focus

- Drakten tas av, byttes eller pakkes midt i animasjonen: animasjonen stopper, ingen plater henger igjen.
- Spilleren logger inn igjen midt i: drakten vises ferdig.
- Bare noen av delene er på: de som er på, vises riktig.
- Serveren lagger: animasjonen hopper frem i stedet for å henge.
- Førsteperson: armene vises ikke som løse plater foran kameraet.

---

### Task 1: Påkledningssystemet og Mark V-utfolding

**Interfaces:**
- `logic/SuitUpTimeline`: ren logikk. `progress(elapsedTicks, partialTick, startTick, durationTicks)` → 0–1 med myk slutt. JUnit.
- `SuitUpState` (synkronisert data attachment, ikke lagret): metode, starttid, retning (på/av).
- `SuitUp.start(ServerPlayer, method)`, `SuitUp.isActive(LivingEntity)`; betingelse `stark_fusion:suited_up` for krefter.
- MoLang: `stark_fusion.suit_up(start, slutt)` med start og slutt som andel av hele tiden. 1 når ingen påkledning pågår.
- Metode `suitcase`: 50 ticks på, 40 av. Rekkefølge: bryst, så armer og hofter samtidig, bein, støvler, hjelm. Masken klapper igjen til slutt.
- `SuitcaseItem.deploy` starter animasjonen. Ved pakking går animasjonen først, og `pack` kjøres til slutt på serveren etter ny sjekk av at alle fire delene er på.
- En ny koffert gir drakten en montert `arc_reactor_mk2` (oppskriften bruker den opp).

**Steg:** JUnit for tidslinjen → GameTests (tilstand settes og ryddes, evner sperret til ferdig, pakking avbrutt av død eller av at en del tas av, ny koffert har reaktor, MoLang-verdi 0/midt/1) → generatoren gir platene på Mark V start- og sluttandel, foldet inn mot brystet før start → forhåndsvisning på 0, 25, 50, 75 og 100 % → full testkjøring → commit «Mark V folder seg ut».

### Task 2: HUD-oppstart

- Når en påkledning blir ferdig, eller masken lukkes, starter HUD-en trinnvis på 30 ticks: ramme, strøm, flyging, våpen, og en kort JARVIS-melding («Alle systemer klare», «Strøm: 63 %»).
- JARVIS-varsler som er viktige (under 15 % strøm), vises straks og går foran.
- Er masken åpen når påkledningen blir ferdig, venter HUD-en til den lukkes. Bare én sekvens om gangen. Den avbrytes når masken åpnes eller hjelmen tas av.
- Bruker HUD-en som finnes. JUnit for rekkefølgen. Commit «HUD-en starter trinnvis».

### Task 3: Monteringsplattformen

- Blokk `suit_gantry`, 3×3 med robotarmer som reiser seg når den brukes. Lages i fabricatoren. Tar FE.
- Én komplett Mark II, III eller VI lagres i plattformen. Gå opp og bruk den: drakten settes på, 90 ticks (Mark VI: 50). Bruk den med drakt på: den tas av og lagres.
- Serveren reserverer plattformen for én spiller. Skade eller å gå av før delene er flyttet avbryter uten tap. Rustning du har på, går i ryggsekken; er det ikke plass, nekter den med melding.
- Ødelagt plattform slipper drakten nøyaktig én gang. Trakter får ikke ta drakten.
- En opptatt plattform nekter avkledning. Strøm og plass reserveres ved start, sjekkes igjen når delene flyttes, og frigis ved alle avbrudd.
- GameTests for alt dette, metode `gantry` i påkledningssystemet. Commit «Monteringsplattform».

### Task 4: Superheltlanding, luftbrems og presisjonssveving

- **Superheltlanding:** lander du fra rask flyging med fart nedover over 0,8 blokker per tick mens du holder snik: ingen fallskade, støv, lyd `flight.land`, dytt på monstre innen 3 blokker, positur i 12 ticks. Koster 2 000 FE. Ødelegger ikke blokker.
- Uten 2 000 FE gjelder vanlig fallskade. Farten nedover måles før kollisjonen.
- **Luftbrems:** snik i rask flyging stopper deg på 5 ticks. Peker farten bratt nedover (over 0,8 per tick), betyr snik landing i stedet.
- **Presisjonssveving:** evne med tastebinding. Høyden låses, farten er lav, hopp og snik flytter én hel blokk opp eller ned. 20 FE per tick. Ett tastetrykk er én blokk, bare hvis det er plass. Slås av ved skade, lite strøm, landing eller når drakten byttes.
- Bekreft i Palladiums flytyper hva som kan styres før koden skrives. GameTests for strøm, avslag og fallskade. Commit «Superheltlanding og presisjonssveving».

## Etter siste oppgave

Helhetlig gjennomgang av plan 2, 2b og 2c med Claude og GPT, og én fikserunde.
