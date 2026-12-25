## Kritiske hull

1. **Oppgave 1 og 3 – Ingen entydig eier av drakten ved avbrudd.** Plattformen kan slippe en drakt spilleren allerede har fått. Definer nøyaktig hvilket tick eierskapet flyttes. Før overføringen beholder kilden drakten. Etterpå gjelder vanlige dødsregler og `keepInventory`. Ingen tilbakeføring etter fullført overføring.

2. **Oppgave 1 – Pakking kontrollerer bare at fire deler er på.** Spilleren kan bytte til andre deler under animasjonen og få feil drakt pakket. Bind operasjonen til de opprinnelige delene og kofferten. Avbryt ved utskifting, manglende mottaksplass eller ny operasjon. Bevar strøm, moduler og skade.

3. **Oppgave 1 og 3 – Vanlig påkledning omgår progresjonen.** Spilleren kan ta på drakten manuelt og få evnene umiddelbart. Innfør en langsommere manuell oppstart som også gjelder ved utstyrsbytte utenfor kofferten og plattformen.

4. **Oppgave 1 – Utlogging kan omgå oppstartstiden.** Tilstanden lagres ikke. Spilleren kan logge inn igjen med aktive våpen og flyging. Skill visuell tilstand fra serverens aktiveringstid. Vis ferdig drakt ved innlogging, men håndhev eventuell gjenværende sperretid.

5. **Oppgave 3 – Plattformens innhold kan overskrives.** Avkledning er udefinert når plattformen allerede inneholder en drakt. Avvis avkledning til opptatt plattform. Reserver strøm og lagringsplass ved start, og kontroller begge igjen ved overføring. Frigjør reservasjonen ved alle avbrudd.

## Spillfølelse og tekniske hull

6. **Oppgave 4 – Luftbrems og superheltlanding konkurrerer om snik.** Bremsen kan redusere fallhastigheten under terskelen før landing. La snik under rask nedstigning aktivere landingsmodus med prioritet over luftbrems. Mål vertikal fart før kollisjonen. Uten 2 000 FE gjelder vanlig fallskade.

7. **Oppgave 1 og 3 – Animasjonssystemet dekker ikke plattformen.** Bare Mark V får platebevegelser. Mark II, III og VI kan derfor dukke opp ferdig montert mens robotarmene beveger seg. Definer egne tidslinjer og generatorendringer for disse draktene, inkludert avkledning.

8. **Oppgave 1 – Synkronisering mangler felles tidsgrunnlag.** Lokal spillertid kan gi feil fremdrift for nye observatører. Bruk synkronisert servertid, eksplisitt varighet og operasjons-ID. Test forsinkede oppdateringer, dimensjonsbytte og avbrudd etterfulgt av ny påkledning.

9. **Oppgave 2 – HUD-en kan starte to ganger.** Maskelukking og fullført påkledning kan utløse samme sekvens. Slå sammen hendelsene, avbryt ved åpnet maske eller fjernet hjelm, og vis kritiske strømvarsler umiddelbart.

10. **Oppgave 4 – Sveving kan låse spilleren mot hindringer.** Definer én blokk per tastetrykk, kollisjonskontroll og umiddelbar avslutning ved draktbytte, tomt batteri eller deaktivert flyging.