# SDD ledger — plan: docs/superpowers/plans/2026-12-14-stark-fusion-2-fabricator-og-tilpasning.md
Branch: claude/stark-fusion-plan2 (from main 225c1d0). Spec: docs/superpowers/specs/2026-12-14-stark-fusion-design.md

## Pre-flight
| Pair / task | Produces vs consumes | Finding |
|---|---|---|
| T3→T4 | FabricatingRecipe/FabricatorInput/take | consistent |
| T4→T6 | upgradeKeepsComponents extended in T6 | consistent (T4 checks reactor+battery only) |
| T5→T7 | ModuleBudget.canInstall, SuitModules | consistent |
| T5→T8/T9 | presets for Mark V/VI listed in T5 table, suit sets made in T8/T9 | Ruling A |
| T6→T7 | suit_styles.json consumed by workbench | Ruling B |
| T6 layers per piece (glow only where present in plan-1 gen) | style ids by convention | Ruling C |
| T6↔T5/T8/T9 suit_set edits | gen_suits patch_suit_set preserves other keys, rewrites render_layers | ok; T8/T9 create suit_set before running generator |
| T1,T2,T3,T7,T8,T9 self-consistency | tests vs code | ok |
| T4 deletes SuitUpgradeRecipe; T8 uses fabricating keep_components_from | ok |

- Ruling A: T5 JUnit markPresetsFillBudget checks the table as Java constants `ModuleBudget.PRESETS` (mark id → capacity + modules, incl. mark_5/mark_6); suit_set JSON for marks must match, T8/T9 add theirs consistent with PRESETS — why: JUnit can't read registries — cost if wrong: tiny.
- Ruling B: no suit_styles.json; T6 adds Java `power/SuitStyles` (or `component/`) with `List<String> MARKS` and `List<Identifier> layers(String mark, String piece)` by naming convention `stark_fusion:suit/<mark>_<piece>_{primary,secondary,detail,glow}`; T8/T9 append marks — why: server-side reading of a generated asset file is fragile — cost: small.
- Ruling C: gen_suits always emits all four layers for every piece (glow may be empty) so ids are uniform — cost: one extra empty render pass per piece.
T1 base=225c1d0 implementer=a9f678ab4b4315218 (sonnet)
- Ruling D (T1): bench never consumed a loose core (plan-1 note was inaccurate); core-acceptance on bench capability dropped — single slot would block — cost: none.
- Ruling E: subagents may get a Sonnet trailer from their own reminders; controller amends to the session's Opus trailer before review.
Task 1: complete (commits 225c1d0..b1b843e, review clean). Minors deferred: core-rejection pin test; hand-posted equipment event; hopperRejectsDirt margin. Trailer finding rejected (controller's session reminder = Opus 5.5).
- User request: after plan 2, write docs guide for local run + claude-office (Java/Python/Node/uv/make), and commit SDD notes into repo so a local session can continue.
T2 base=b1b843e implementer=a99b29914a8cc4df5 (sonnet). Ruling F: generator recipe CCC/CFC/CRC (8 copper can't fit with redstone block).
- Controller commit 81c81d9 (guide + fremdrift copy) landed between T2 base b1b843e and T2 work; T2 review package must exclude it (use base 81c81d9 if implementer commits after it).
- T2 implementer commit amended to b94aa6c (base 81c81d9). Deferred: gen_textures.py still has legacy make_armor step writing textures/entity/equipment — remove in T4 (touches gen_textures). Generator got FACING property (accepted: front texture).
Task 2: complete (commits 81c81d9..b94aa6c, review clean). Minors deferred: no RED run; burn wasted when nearly full; literal FE tooltip; FQN style; no persistence test; verify fuel drops on break.
T3 base=251e862 implementer=a5073a7f8b1937943 (sonnet)
- T3 amended to 2cf73b6. Note for T4: matcher leaves surplus in slots (5 gold vs need 4 → 1 stays); recipeBookCategory placeholder CRAFTING_MISC.
Task 3: complete (commits 251e862..2cf73b6, review clean). Minors deferred: ctor throws vs DataResult; StreamCodec no bounds; matcher multi-ingredient/order/needed=0 tests.
T4 base=f7fa718 implementer=a8975af0532de99fd (sonnet)
Task 4: complete (commits f7fa718..1fb939f, review clean). Minors deferred: idle fabricator does getRecipeFor every tick (add early return when inputs empty — do in final fix wave); reset keyed on recipe id only; reset test implicit comment; gen_textures docstring mentions armor layers; lang key order; FQN style in FabricatorBlock. Mark I→II recipes also keep components (needed by existing test).

## Overlevering (handoff) 2026-12-14
Cloud session stopped after Task 4 at the owner's request; work continues in a new (local) session.
- Branch: claude/stark-fusion-plan2. Next: Task 5 (Moduler og budsjett). BASE for Task 5 = HEAD of branch at handoff.
- Remaining: Task 5, 6, 7, 8, 9, then final whole-branch review (most capable model) + one fix wave, then finishing-a-development-branch.
- Rulings A–F above still bind (A: ModuleBudget.PRESETS in Java incl. mark_5/mark_6; B: no suit_styles.json, Java SuitStyles by naming convention; C: gen_suits emits all four layers per piece).
- Implementer reports and review packages from the cloud session are not in git; this file is the record.
- Commit trailers: subagents sometimes add their own attribution line; keep whatever the new session's harness asks for.

## Lokal økt 2026-12-14
- Worktree C:/Users/fredr/Prosj prosj/starkanius-plan2 på claude/stark-fusion-plan2 (HEAD 1eb8468). Fortsetter fra Task 5.
T5 base=1eb8468 (sonnet). Baseline: test+gametest grønn, 84 GameTests. Lokal Windows: bruk `python` (ikke python3).
T5 implementer=aaa2ac07e66506097 (opus; multi-file Palladium integration)
- Ruling G (T5 review ⚠️): keep_components_from copies only components that differ from the source prototype, so an untouched Mark III → VI would get Mark VI defaults (laser). Review focus + T8 test say modules follow. Decision: SUIT_MODULES is always inherited from the keep_components_from input (even when equal to its prototype); capacity comes from the new chassis. Implemented in Task 8 together with markSixFromMarkThreeKeepsModules — why: spec review focus «moduler følger med» — cost if wrong: Mark upgrades lose new Mark's defaults (laser on Mk VI only for fresh crafts).
Task 5: complete (commits 1eb8468..f999fa6, review clean). Minors deferred: codec round-trip/unknown-id test; Jarvis test loop re-parses shared modules.json; ModuleBudgetTest duplicates PRESETS; tooltip «Krever reaktor: ingen» for armor_plating (final fix wave: omit line); duplicate list_index across powers (check in runClient); recipe distinguishing ingredients (blaze/gunpowder/glowstone/amethyst/glass/iron_block) are a design call for owner; laser beam render not checked in client.
T6 base=c37c458
T6 implementer=a6e39d126cc0d5f84 (opus)
Task 6: complete (commits c37c458..fa125d5, review clean). ⚠️ open for final review/in-game: does Palladium put DataContextKeys.ITEM into the render-layer context for armour (else paint silently falls back to default)? coplanar 4-layer z-fighting. Minors deferred: SuitStyles.MARKS and gen_suits CHANNELS must both be updated in T8/T9 (told implementers); PaintGameTests JSON builder duplicated; gen_suits --tint arg validation. Note: chosen style follows the suit on fabricator upgrade (accepted — appearance is per item).
T7 base=1830f98
T7 implementer=af2d906e1dfc2cec9 (opus)
- 24.12: Fredrik valgte redesign før Mark VI/V. T7-bygger gjenopptatt (base be93ae9).
Task 7: complete (commit 417979b, review clean, 71 JUnit / 103 GameTests). Minors deferred til siste fikse-runde: trakter kan fylle og tømme benken (vurder WorldlyContainer uten slots); fjernet modul kan forsvinne i creative med fullt inventar; shift-klikk på ting som ikke passer gjør ingenting; mangler test for ødelagt blokk med innhold; umalt kanal vises mørk i skjermen. T8/T9 må legge til `gui.stark_fusion.suit_workbench.style.<mark>` i begge språkfiler. Skjermen er ikke sett i klienten.
- Rekkefølge endret av Fredrik 24.12.2026: redesign (plan 2b, `2026-12-24-stark-fusion-2b-draktredesign.md`) kommer før Task 8 og 9.
Task 8 (Mark VI) startet 25.12, base e95a03d+docs. Task 9 (Mark V) utvides med koffertpåkledning, se docs/planlegging/nye-funksjoner.md pakke 1.
Task 8: fc87159 (84 JUnit, 124 GameTests, 47 py), pushet, sett på av kontroller. Gjennomgang kjører.
Ruling H (erstatter G): urørt drakt (moduler lik prototypen) får den nye draktens standardmoduler; endrede moduler følger med. Grunn: G ga en Mark II uten repulsor og en Mark VI uten laser. Kostnad hvis feil: en spiller mister standardplatene ved oppgradering III→VI. Gjøres som egen commit først i Task 9.
Task 8-gjennomgang: godkjent, 0 kritiske. To testhull (JARVIS-tag, modulkraft i powers.json) sendt til Task 9-byggeren (a1d1b800b2f6161eb), sammen med positiv kontroll i SoundGameTests.
Task 9: 3b74202 + 9a55c15 (84 JUnit, 145 GameTests, 52 py), pushet, sett på av kontroller. Ruling: ny koffert får montert mk2-reaktor (oppskriften bruker den opp), gjøres i 2c Task 1. Gjennomgang kjører. Påkledning er egen plan 2c.
