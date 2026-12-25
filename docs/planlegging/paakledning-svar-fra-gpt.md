# Vurdering av påkledningen

**Behold hovedideen.** At selve måten du tar på drakten på utvikler seg gjennom spillet, er kanskje en av de beste måtene å få teknologisk fremgang til å føles fysisk på.

## 1. Er det gøy femtiende gang?

Ja, dersom spilleren fortsatt har kontroll. Å se robotarmene montere drakten er kult. Å vente på at de skal bli ferdige hver gang du skal ut av basen, blir fort irriterende.

Jeg ville justert tidene slik:

| Drakt | Utkast | Forslag |
|---|---:|---:|
| Mark I | 8 s totalt | 6 s |
| Mark II, III | 7 s | 4–5 s |
| Mark V | 3 s | 2,5 s |
| Mark VI | 4 s | 2,5 s |
| Mark VII | 2 s etter ankomst | 1 s |
| Mark XLII | 0,4 s per del | 0,25 s, overlappende |
| Hulkbuster | 5 s | 4 s |
| Mark L, LXXXV | 1 s | 0,7 s |

**Den største svakheten er at vanlig påkledning omgår hele progresjonen.** Hvorfor bygge en monteringsplattform dersom du bare kan høyreklikke?

La vanlig påkledning være mulig, men langsommere enn riktig monteringsmetode. Kort animasjon bør være en visuell innstilling som ikke gir konkurransefordeler.

Prioriter gode mekaniske lyder, tydelige bevegelser og et tilfredsstillende siste klikk. Unngå tvungen kameravinkel og gjentatte JARVIS-replikker.

## 2. Hull og manglende regler

| Situasjon | Anbefalt regel |
|---|---|
| Kamp | Skade avbryter manuell montering og plattformen. Mobile drakter fortsetter. Ingen usårbarhet. |
| Fall | Mark VII og nyere kan monteres i lufta. Automatisk oppbremsing når drakten er ferdig, dersom den har strøm. |
| Vann | Plattform og koffert krever tørt underlag. Avanserte drakter kan monteres under vann. |
| To spillere | Serveren reserverer både drakten og monteringsplassen ved start. Førstemann får den. |
| Død | Før fullføring returneres drakten til kilden dersom den står i verden. Båret utstyr følger vanlige dødsregler og `keepInventory`. |
| Utlogging | Avbryt og gjenopprett opprinnelig tilstand, også etter serveromstart. |
| Stativ ødelegges | Avbryt og slipp drakten nøyaktig én gang. |
| Manglende strøm | Sjekk nødvendig energi før start og reserver den. |
| Drakt til venn | Krever mottakerens samtykke og ledig plass. |
| Landingsbro | Krever aktivert avkledning. Ingen skal kunne lure venner til å miste rustningen. |
| Hulkbuster | Krever plass rundt spilleren og kompatibel underdrakt. |

Avklar også rekkevidde, dimensjonsbytte, utilgjengelige chunks og hindringer for flygende drakter. Jeg ville unngått tvangslasting av chunks.

**Teknisk hull:** MoLang kan være tilstrekkelig for platene på kroppen. Om Palladium alene håndterer deler som flyr fra et stativ til en bevegelig spiller, er jeg **usikker** på. Behandle det som en egen teknisk oppgave.

## 3. Mest for pengene først

**Mark V-kofferten.**

- Ikonisk og lett gjenkjennelig.
- Allerede relevant i plan 2.
- Krever ingen robotarmer, flygende kapsler eller avansert ruteplanlegging.
- Kan demonstrere hele systemet for timing, lyd, synkronisering og avbrudd.

Deretter monteringsplattformen, siden den kan gjenbrukes til tre drakter og senere landingsbroen.

## 4. To nye ideer

**Oppstart av HUD.** Når masken lukkes, tennes skjermen trinnvis. Reaktor, flysystem og våpen får hver sin korte oppstartslyd. Spilleren opplever dermed påkledningen også i førsteperson.

**Nødutstigning.** Hold inne en knapp for å åpne drakten og gå ut av den. Den blir stående tom i verden, klar til å tas på igjen. Særlig kult ved tomt batteri eller dramatisk landing.

## 5. Filmsjekk

- **Mark V:** Tony åpner kofferten på bakken, griper håndtakene og trekker den mot brystet. La brystet være sentrum for utfoldingen. [Referanse](https://thefutureoftheforce.com/2023/02/07/hot-toys-review-tony-stark-mk-v-suit-up-version-iron-man-2/)
- **Mark VI:** Gangbroen på Stark Tower forbindes særlig med avkledning. Egen ring for påkledning er jeg **usikker** på. [Referanse](https://thefutureoftheforce.com/2023/01/27/first-look-hot-toys-iron-man-mk-vi-2-0-suit-up-gantry-the-avengers/)
- **Mark VII:** Armbånd og innhenting i fritt fall stemmer. [Filmmanus](https://thescriptsavant.com/movies/The_Avengers_2012.pdf#page=97)
- **Mark XLII:** Tilfeldig rekkefølge passer prototypens kaotiske preg. Den kan også monteres på andre, slik Tony gjør med Pepper.
- **Hulkbuster:** Kalles Mark XLIV. Veronica er støttesystemet som leverer delene.
- **Mark L og LXXXV:** Nanoteknologi fra brystet stemmer i hovedtrekk.

**Min anbefaling:** Gjør påkledningen til en del av draktens funksjon og identitet. Den største belønningen sent i spillet bør være friheten til å ta på drakten hvor som helst, selv når du allerede er på vei mot bakken.