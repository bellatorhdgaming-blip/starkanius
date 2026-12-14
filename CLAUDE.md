# Stark Fusion – instruksjoner for Claude

Iron Man-inspirert NeoForge-mod (Minecraft 26.1.2, Java 25) bygget på Palladium 5. Privat mod for eieren og vennene hans. **Svar alltid på norsk (bokmål).**

## Arbeidsmåte (superpowers)

Prosjektet bygges med superpowers-pluginen, som slås på via `.claude/settings.json`. Bruk skillsene slik:
- **Fortsette en plan:** `superpowers:subagent-driven-development`. Bruk egne byggere per oppgave, gjennomgang per oppgave og helhetlig gjennomgang til slutt. Ikke stopp for å spørre mellom oppgavene. Ta avgjørelser selv og skriv dem i fremdriftsnotatet.
- **Ny plan (plan 3–5):** først `superpowers:brainstorming` for det som er uklart, så `superpowers:writing-plans`. Veikartet står i plan 1.
- **Bugs:** `superpowers:systematic-debugging`.
- **Ferdig branch:** `superpowers:finishing-a-development-branch`.
- **Før du sier noe er ferdig:** `superpowers:verification-before-completion`. Kjør testene og vis resultatet.

## Hvor ting ligger

- **Design (bindende):** `docs/superpowers/specs/2026-12-14-stark-fusion-design.md`
- **Planer:** `docs/superpowers/plans/` (plan 1 = grunnmur og strøm, plan 2 = fabricator, moduler, utseende, Mark V og VI)
- **Fremdrift plan 2:** `docs/superpowers/plans/2026-12-14-stark-fusion-2-fremdrift.md`
  - Ferdige oppgaver, avgjørelser (Rulings) og utsatte småting.
  - Les den før du fortsetter.
  - Kopier den inn som ledger i SDD-arbeidsmappen (`.superpowers/sdd/<plan>/progress.md`, ignorert av git), og hold kopien i `docs/` oppdatert og pushet etter hver oppgave.
- **Avgjørelser fra plan 1:** `docs/superpowers/plans/2026-12-14-stark-fusion-1-notater.md`
- **Lokalt oppsett og claude-office:** `docs/lokalt-oppsett.md`

## Bygg og test

- **Alt:** `./gradlew test runGameTestServer`. Grønn betyr at JUnit ikke har noen feil og at loggen sier «All N required tests passed :)».
- **JUnit:** ren logikk ligger i `net.starkfusion.logic` og testes med JUnit.
- **GameTests:** alt som trenger en verden testes med NeoForge GameTests i `net.starkfusion.gametest`, med `GameTestSupport` som felles hjelper.
- **I spillet:** `./gradlew runClient`.

## Regler

- **26.1-API:**
  - `net.minecraft.resources.Identifier` (ikke ResourceLocation).
  - Strøm: `Capabilities.Energy.BLOCK` / `EnergyHandler`.
  - Items: `Capabilities.Item.BLOCK`.
- **Palladium-utvidelser** registreres i `power/SFPalladiumRegistries.java`.
- **Kunst:** teksturer og draktmodeller genereres med `tools/textures/gen_textures.py` og `tools/textures/gen_suits.py`, i vanlig oppløsning. Ikke legg inn håndtegnede eller høyoppløste filer.
- **Tekst:** all tekst for spilleren skal stå i både `en_us.json` og `nb_no.json`.
- **Avhengigheter:** ingen avhengighet til Create eller Mekanism, ingen KubeJS og ingen per-spiller-opplåsing.
- **Git:**
  - Jobb på en egen branch, aldri direkte på `main` uten at eieren sier det.
  - Push etter hver ferdige oppgave.
  - Ikke skriv modellnavn i kode eller commits utover attribusjonslinjene Claude Code legger til.
