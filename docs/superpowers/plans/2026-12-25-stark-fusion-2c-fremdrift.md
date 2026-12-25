# SDD ledger — plan: docs/superpowers/plans/2026-12-25-stark-fusion-2c-paakledning.md
GPT gjennomgikk planen (docs/planlegging/plan-2c-svar-fra-gpt.md): 9 av 10 funn tatt inn, utlogging avvist.
Task 1 startet, base = commit under.
Task 1-bygger: abf00cf85f00cccde, base 353f298. Fikk tre småting fra Mark V-gjennomgangen.
Task 1: 5c12d33 (92 JUnit, 165 GameTests, 63 py), pushet, sett på av kontroller. Gjennomgang (sonnet + GPT) og Task 2 (HUD) kjører.
GPT-gjennomgang Task 1 (gpt-review-1.md), vurdert mot SuitUp.java:
- RETT: delbytte på slutticket lar SUIT_UP ligge (betingelsen now < endTime i tick()).
- RETT: dimensjonsbytte: pakking avbrytes, påkledning blir ferdig, tilstanden synkes på nytt. Test.
- RETT/BEVIS: GameTest for at en laser/flyging som allerede er i gang, stopper når suited_up blir falsk.
- RETT: SuitcaseItem.clearMainHand må ikke tømme hånden før droppet er bekreftet.
- RETT (små): hasHelper bare for Mark I; kort animasjon ved pakking skal starte med en gang.
- RETT: test med ekte død, keepInventory av og på.
- AVVIST: tilskuermodus (krever operatør). AVVIST: koffert med bare én del (finnes ikke uten kommandoer, 10 ticks gevinst).
Venter på sonnet (a58fcdd39556e7fa0) og Task 2 (ae0587ec6d9f6e428), så én fikserunde.
Sonnet-gjennomgang Task 1: godkjent, 0 kritiske/viktige. Til fikserunden i tillegg:
- RETT: reaktoren som brukes i koffertoppskriften, skal være den som monteres (med sin kjerne og gjenværende tid), ikke en tom.
- RETT: test for backup_glide-sperren. Fjern operasjons-id hvis den ikke brukes, eller bruk den.
- MÅL: 570–890 MoLang-uttrykk per drakt per bilde også i ro. Mål kostnaden; er den merkbar, bruk egne statiske lag når ingen påkledning pågår. Viktig før House Party (10–20 drakter).
- SE I SPILLET: glimt av hel drakt når fjerde del tas på for hånd.
Task 2: 91cfcb3 (119 JUnit, 168 GameTests), pushet. Godtatt: HUD bare med lukket maske, ising/gift venter maks 1,5 s. Gjennomgang (sonnet) og fikserunde Task 1 kjører, base 91cfcb3.
Task 2-gjennomgang: godkjent, 8 småting; 7 sendt til fikserbyggeren a08cb781153ea995a som egen commit (laser skal låses under 5 % etter designet). Neste: Task 3 (monteringsplattform), brief ligger klar.
Fikserunde: 40d8861 + e1c3362 (130 JUnit, 177 GameTests, 64 py), pushet. Funn: 40 lag for bein/støvler ble avvist av Palladium siden e727d5e, rettet. Hvilende drakt 0,003 ms. TRENGER klient-oppstart for å bekrefte.
Task 3: byggeren a392297b9a9f51760 stoppet av kvoten midt i (ucommittet arbeid på e1c3362), gjenopptatt. Obs: logikk var midlertidig fjernet for å se røde tester, må være gjenopprettet før commit.
Task 3: f280093 (144 JUnit, 208 GameTests, 70 py). Bildene er sett og godkjent. Drakten synker i gulvet i stedet for å foldes: godtatt.
Ruling: påkledning for hånd av Mark II/III økes fra 60 til 100 ticks, plattformen beholder 90 (VI: 60 mot 50) — regelen er at riktig utstyr alltid er raskest, og armene trenger tid for å se bra ut — koster 2 s ekstra uten plattform. Tas i fikserunden.
Gjennomgang (sonnet + GPT) kjører på e1c3362..f280093, Task 4 bygges, base = neste fremdriftscommit.
GPT-gjennomgang Task 3 (gpt-review-3.md), vurdert mot koden:
- RETT 2: takeOff() må sjekke stays() også i selve overføringen (gått av, flyr, rir på siste tick = avbrutt).
- RETT 4: isWhole() sjekkes ved start og ved overføringen, ikke bare hvert 20. tick.
- RETT 5 (test): legg inn del i creative via ekte serverinteraksjon (gameMode.useItemOn); ingen dobling.
- RETT 6: fordel helhetssjekken på tick etter posisjon.
- AVVIST 3 (reservere ryggsekkplass): plassen sjekkes på nytt før flytting, det avbrytes uten tap; ekte reservasjon krever sperring av inventaret.
- AVVIST 1 (krasj mellom lagring av spiller og chunk): gjelder all Minecraft-lagring, også kister. Nevnes i plan 2-notatene.
Venter på sonnet (ae328e4f01a01c37a) og Task 4 (adf9cf21a255bdc75). Så én fikserunde, inkl. 100 ticks for hånd.
Sonnet-gjennomgang Task 3: godkjent, 0 kritiske/viktige. Til fikserunden (task-3-review.md): RETT 1 (økten avsluttes når chunken slutter å ticke / spilleren er borte; stop() avbryter bare egen avkledning), RETT 2 (snik-uttak med noe i venstre hånd, no_power-teksten nevner tomme hender), RETT 3 (svake tester). Punkt 4 (små allokeringer): bare hvis enkelt.
Fikserunden starter når Task 4 (adf9cf21a255bdc75) er ferdig.
Task 4: f7224b9 (159 JUnit, 230 GameTests). Godtatt: Mark V har ikke flyging og lander derfor ikke; sveving 20 FE erstatter flykostnaden; stupets lengde = falldistanse uten 2 000 FE.
Gjennomgang (sonnet + GPT) av 2bd05fd..f7224b9 og fikserunde Task 3 (byggeren a392297b9a9f51760) kjører.
