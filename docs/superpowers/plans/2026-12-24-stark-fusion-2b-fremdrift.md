# SDD ledger — plan: docs/superpowers/plans/2026-12-24-stark-fusion-2b-draktredesign.md
T1 base=482994e implementer opus. Fredrik: ja på filmformspråk og skript som kilde.
T1 bygget: 02870ed (implementer ac8a03b9f2d9e8625). Ikke gjennomgått, ikke pushet. Bildene vist til Fredrik.
- Controllers syn på bildene: (1) åpen maske står rett ut som en skyggelue, planens 100° og dreiepunkt er feil; (2) kinnplatene er bredere enn ansiktsåpningen og ser ut som hengekinn. Rettes før gjennomgang, etter Fredriks svar.
Fredrik: ja, rett begge. Fikserunde 1 sendt til samme bygger (base 02870ed).
Task 1: complete (4a9411c..4a520af, review clean, 18 Python / 76 JUnit / 106 GameTests). VENTER på Fredriks godkjenning i spillet før Task 2.
- Tas med i Task 2: flytt SuitMoLangQueries fra client/ til power/; fast test mot Palladiums bakte hjørner for rotate/place; test at alle fire lag har like overrides.
- Må ses i spillet: bevegelsen, flimring, glød om natten, hud med ytre lag, masken mot lavt tak.
Fredrik 25.12: bygg hele modden uten stopp, GPT med i plan og kodegjennomgang, tutorial og CC0-lyder. Se docs/planlegging/veikart-ferdig-mod.md. Hjelm-godkjenning blokkerer ikke lenger.
25.12: Lyder laget og committet (31 stk, ikke koblet til). T2+T3-bygger: ad466a65a8b5626a3 (base fc968ec), kjører. Neste steg står i docs/planlegging/veikart-ferdig-mod.md.
Ruling 25.12: 01f77a6/92e6aec avviser vi på design (egne drakter i stedet for filmenes formspråk, avgjort av Fredrik 24.12, og omfarget godkjent hjelm). Teknikken beholdes. Ny bygger retter, base 92e6aec. Ikke push før rettet og sett på.
Task 4 (lyder) brief: task-4-brief.md, startes når draktrettingen (a008e53075d04f1eb) er godkjent.
Tasks 2-3: rettet i 0c3627c (35 py, 76 JUnit, 106 GameTests), sett på av kontroller, pushet. Gjennomgang (sonnet + GPT) og Task 4 (lyder, base 0c3627c) kjører.
GPT-gjennomgang 2b (gpt-review.md), vurdering:
- RETT: m2_cap/m2_capside koplanare foran/bak (flimring); testen må også ta boks-par med samme rotasjonsakse.
- RETT: håndlys på smale armer 1x2 mot 2x2 bred; eget smalt mønster + test. Nøytralitetstest også for smale armer. Test for UV-overlapp.
- RETT om enkelt: glødelag med farget teksel (#ffd27a) blir mørkt når det males; nøytral teksel eller flytt til detail.
- AVVIST: øyne 0,35 inn i hodet i lukket stilling (skjult bak masken); ses på i spillet.
- PARKERT: varighet via pinne i SuitMoLangQueries; dekket av test, låst Palladium-versjon.
Venter på sonnet-gjennomgang (a6ae96c6e7f281c29), så én fikserunde ETTER at Task 4 er committet.
Sonnet-gjennomgang T2/T3: godkjent, 0 kritiske/viktige. Til samme fikserunde: koplanar-test også for roterte bokser (Mark III lår/kne), test som sammenligner innsjekkede filer med generatoren, radlengde valideres (breast side rows), rydd clean_old _open / OPEN_TICKS / kommentar :69. Godtatt: 45 bokser, mansjett- og skuldermål avviker fra startverdier for klaring.
Task 4: 41e0c26 (84 JUnit, 118 GameTests), pushet. Gjennomgang + oppstartstest av klient kjører. Deretter én fikserunde for T2-T4.
Klient-oppstartstest UTSATT: Fredrik spiller Minecraft (Modrinth-klient, ikke vår prosess, aldri stopp den). Sjekk på nytt før runClient. Fikserunde T2/T3 startet, base 41e0c26.
Task 4-gjennomgang (sonnet): godkjent. Småting til plan 2-fikserunden: reroute_everything mangler lyd; MachineSounds LOOPS-lekkasje ved Blocks-volum 0; generatorens start/stopp-lyd gjentas ved korte uttak (>20 tikk); GameTests fanger ikke brudd i klientkoblingen.
Fikserunde T2/T3: fb329d8 (44 py, 84 JUnit, 118 GameTests). Fredrik 25.12: alle pakker i nye-funksjoner.md godkjent + flere ideer.
