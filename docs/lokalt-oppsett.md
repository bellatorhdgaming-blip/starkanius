# Kjør Stark Fusion lokalt (med claude-office)

Denne guiden setter opp tre ting på PC-en din:
- et sted å bygge og teste modden;
- Claude Code, som jobber i repoet;
- claude-office, som viser Claude og byggerne jobbe live i nettleseren.

Den er skrevet for Windows. Kommandoene kjøres i **PowerShell** der ikke annet står. Mac og Linux bruker de samme stegene med sin egen pakkebehandler.

> Ikke testet av Claude på Windows. Hvis et steg feiler, lim inn feilmeldingen til Claude.

## 1. Installer verktøyene (én gang)

Kjør disse i PowerShell. `winget` følger med Windows 10/11.

```powershell
winget install Git.Git
```

```powershell
winget install EclipseAdoptium.Temurin.25.JDK
```

```powershell
winget install Python.Python.3.13
```

```powershell
winget install OpenJS.NodeJS.LTS
```

```powershell
winget install astral-sh.uv
```

```powershell
winget install Oven-sh.Bun
```

```powershell
winget install ezwinports.make
```

- **Git:** henter repoene. Git Bash følger med.
- **Java 25:** Minecraft 26.1.2 krever Java 25.
- **Python, Node.js og uv:** trengs av claude-office.
- **Bun:** valgfritt. claude-office bruker det hvis det finnes.
- **make:** kjører claude-office sine kommandoer.

Lukk og åpne PowerShell igjen etterpå, så de nye programmene blir funnet.

**Claude Code:** bruk Code-fanen i Claude-desktop-appen, eller installer kommandolinjeversjonen:

```powershell
irm https://claude.ai/install.ps1 | iex
```

## 2. Hent Stark Fusion

```powershell
cd $HOME
```

```powershell
git clone https://github.com/bellatorhdgaming-blip/starkanius.git
```

```powershell
cd starkanius
```

```powershell
git switch claude/stark-fusion-plan2
```

Bytt til `main` i stedet når plan 2 er slått sammen dit.

**Test modden i spillet:**

```powershell
./gradlew runClient
```

Første gang tar dette lang tid, fordi Gradle laster ned Minecraft, NeoForge og Palladium. Et testspill starter med modden. Sjekk HUD-en, draktene, ladebenken og GUI-ene.

**Kjør de automatiske testene:**

```powershell
./gradlew test runGameTestServer
```

## 3. Sett opp claude-office

Kjør dette i **Git Bash**, ikke i PowerShell, siden Makefile-en bruker bash-kommandoer:

```bash
cd ~
```

```bash
git clone https://github.com/paulrobello/claude-office.git
```

```bash
cd claude-office
```

```bash
make install-all
```

`make install-all` installerer backend, frontend og hooksene i Claude Code-innstillingene dine (`~/.claude/settings.json`).

**Start claude-office:**

```bash
make dev
```

Åpne http://localhost:3000. La `make dev` kjøre i et eget vindu så lenge du vil se på.

- **Hvis ingenting dukker opp:** kjør `make hooks-status` for å se om hooksene er installert.
- **For å fjerne hooksene igjen:** `make hooks-uninstall`.

## 4. La Claude jobbe videre lokalt

1. **Installer superpowers-pluginen** (én gang), slik at Claude bruker samme arbeidsmåte som i skyen. Skriv dette inne i Claude Code:

   ```
   /plugin marketplace add obra/superpowers-marketplace
   ```

   ```
   /plugin install superpowers@superpowers-marketplace
   ```

2. **Start Claude Code** i mappen `starkanius`. I terminalen skriver du `claude`. I desktop-appen åpner du mappen i Code-fanen.
3. **Gi en oppgave.** Eksempler:
   - Plan 2 er ikke ferdig: «Fortsett plan 2 med subagent-driven-development. Planen er `docs/superpowers/plans/2026-12-14-stark-fusion-2-fabricator-og-tilpasning.md`, og fremdriften står i `docs/superpowers/plans/2026-12-14-stark-fusion-2-fremdrift.md`.»
   - Plan 2 er ferdig: «Skriv plan 3 ut fra specen og veikartet i plan 1.»

Mens Claude jobber, ser du i http://localhost:3000 at sjefen (hovedagenten) deler ut oppgaver til de ansatte (byggerne).

## Viktig

- Claude i skyen og Claude på PC-en deler ikke minne. Det eneste som går mellom dem er det som er pushet til GitHub. Kjør `git pull` før du starter lokalt, og la ikke begge jobbe på samme branch samtidig.
- claude-office sender hendelser bare til `localhost`, altså din egen maskin. Ingenting sendes ut.
