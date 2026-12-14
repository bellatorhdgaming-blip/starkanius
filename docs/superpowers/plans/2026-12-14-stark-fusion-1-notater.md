# Plan 1 – avgjørelser og utsatte småting

Logg fra byggingen av plan 1 (grunnmur og strøm). Avgjørelser tatt underveis, og mindre ting som er utsatt til senere planer.

## Avgjørelser (Rulings)
- Ruling 1: T5 creates player attachment `SFAttachments.LAST_SUIT_DRAIN` (long, default 0) and reads it for gainPerTick; T6 writes the drain of each tick into it. — keeps T5 testable before T6 — if wrong: small refactor.
- Ruling 2: T5 only exposes stage on client via synced attachment; the stage-3 screen tint is drawn by T9's overlay. — overlay doesn't exist in T5 — cost: none.
- Ruling 3: Flight is a Palladium flight ability in the suit power JSON, gated by a Stark Fusion condition `stark_fusion:can_fly` (ConditionSerializer on PalladiumRegistryKeys.CONDITION_SERIALIZER) that is true when battery stored>0 (or reserve for glide) and FlightLimiter.canFly; T6 creates the condition + ticker drain when player is flying; T8 uses it in JSON. — matches Palladium pattern — cost if wrong: rework in T6/T8.
- Ruling 4: T8 icing only disables flight + sets a flag; T9 sends the ICING JARVIS message. — channel built in T9.
- Ruling 5 (for T9): BACKUP_POWER fires when stored==0 and reserve>0 (percent includes reserve so it never reads 0 while reserve remains) — plan said "ved 0" — cost: small.
- Task 4: minor (deferred): IMPLANT syncs to all players — Ruling: keep, other players may render the glowing chest reactor; cost: tiny bandwidth.
- Ruling 6 (T6 concerns): glide drain = 10 FE/tick on backup reserve (spec: reserve exists to land) — cost: balance tweak. Glide allowed during T1 cooldown. No clamp at capacity 0 (no reactor ⇒ no charging, keep stored). Concerns 1,4,6 accepted (FLIGHT_LIMITER synced to owner; LAST_SUIT_DRAIN excludes one-off costs; implant core synced only when depleted — Task 9 may need sync).
- Ruling 7: heavy-armor glide 133 ticks accepted (Mark I can't fly; balance later).
- Ruling 8 (T8 concerns): upgrade recipes must keep ARC_REACTOR + SUIT_BATTERY (data-loss bug) — sent back pre-review. Accepted: mk1 recipe 6 nuggets+1 ingot (16 nuggets don't fit 3x3); costs paid via hidden helper ability + drain_suit_power action + has_suit_power condition (Palladium only charges costs on unlock); ore drops itself; backup glide = separate flight type speed 0.4.
- Ruling 9 (T9): fired=Set<Integer> per threshold accepted; weapon lock on stored% vs HUD total% (≤2pt early) accepted, deferred minor; network send via returned list accepted.
- Final review: With fixes. Fix wave dispatched (FIX_BASE cc9897d). Ruling 10: no reactor ⇒ no powered flight (glide on reserve only), HUD 'Ingen reaktor', no percent alerts — cost: small. Ruling 11: never trim battery for smaller reactor; just don't charge above capacity — reverses part of T6 trim rule — cost: small.
- Final: parked — bench/recipe within one tick can drop ≤19 ticks of buffer (may refund drain/core burn) — Ruling: real, low impact, deferred to plan 2 (flush on armor-slot change hook).
- Final: parked — no-reactor suit with stored>0 can't glide until base drain empties stored — Ruling: acceptable edge (no reactor is a misuse state); revisit in plan 2.

## Utsatte småting
- Deferred minors T1: unused maven repos in build.gradle; org.gradle.daemon=false committed. Reviewer trailer finding rejected (session reminder specifies Opus 5.5 — trailer is correct). runClient unverified (headless) — user to check on own PC.
- Deferred minors T2: TIER_CODEC valueOf throws on bad data (use StringRepresentable/comapFlatMap) — fix in final wave; refuel recipe accepts full/partial core; no codec/recipe GameTest; component .get() in item props ordering. Commit 16ca506 trailer says Sonnet — fix trailers at final wave if needed.
- Deferred minors T3: duplicate Charge/SuitBattery shape; no codec GameTest; percent truncation.
- Task 4: minor (deferred): CodeTest check() wrapper; MountReactorRecipe positive match test → carry to Task 8; Unmount not tag-gated (accepted); ImplantKit.use untested.
- Task 4: minor (deferred): IMPLANT syncs to all players — Ruling: keep, other players may render the glowing chest reactor; cost: tiny bandwidth.
- Task 5: minor (deferred): 20-tick drain sampling (accumulator better); chlorophyll stacking uncapped; import order.
- Task 5: minor (deferred): pulse cadence modulo untested; death message untested.
- Task 6: minor (deferred): chest stack mutates every tick → equipment packets; PROFILE after Task 8 (lag anti-goal). Task 8 must wire can_fly/on_backup_power in suit JSON.
- Task 6: minor (deferred): clampToCapacity possibly dead code now.
- Task 7: minor (deferred): getTicker wiring untested; GUI unverified (client); placeholder texture; no RED evidence.
- Task 8: minor (deferred): ICING syncs ticksHigh every tick (sync only iced flag) — fix in final wave; force-stop path untested; percent rule duplicated (HasSuitPowerCondition vs RerouteMath); suit_upgrade base duplicates key X (fail decode if mismatch); no GameTest for 40 cap. Client playtest outstanding (user).
- Task 9: minor (deferred): JarvisMessages queue advanced only by HUD render (stalls with F1) — drive from client tick; queue drops newest when full; stale lines after suit removal; CodeTest helper duplicated across GameTest classes (extract shared util); first reading silent for ICING/TOXICITY.
- Task 10: minor (deferred): SFConfig.setForTest public; no creative guard on penalty.
