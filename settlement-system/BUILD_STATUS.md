# Integrated survival systems development build
This branch is an isolated development line containing three independent Minecraft 1.21.1 NeoForge 21.1.268 projects:
- Hearth & Hunger 0.1.9 — existing lightweight hunger/meal mechanics.
- Hearth & Climate 0.1.11 — existing lightweight temperature, hydration, fatigue and daytime rest mechanics.
- The Vigorous Handshake: Settlement System 0.6.6 — expanded kingdom-scale territory, safe legacy claim migration, repeatable player-triggered raids, ten-victory promotion progression, vault-funded promotion costs, treasury Prosperity, raid Renown, optional Xaero World Map borders/markers, Minecraft-style progression screens, validated building registration, compact permanent-anchor towers, and gradual blueprint construction.

## Settlement System 0.6.6
- New territory radii are 32/64/128/256 blocks for Outpost/Settlement/Town/Kingdom. Building limits are 3/6/12/24, defense capacity is 2/4/8/12, and required watchtowers are 0/1/3/5.
- Existing Outpost/Settlement/Town claims preserve legacy radii (24/40/56) until successful promotion. Legacy Kingdoms expand from 72 to 256 only when overlap checks prove the larger claim is safe.
- Owners and stewards can start ordinary settlement-defense raids. Current-tier raid difficulty scales from two to five waves.
- Nine successful raids unlock the promotion challenge. The next successful raid is the tenth and advances the settlement if building, tower, territory and vault requirements are satisfied.
- Promotion materials are withdrawn from the Town Center vault; the owner pays the existing XP-level cost. A failed promotion raid leaves the payment committed for a retry.
- Lifetime victories establish Renown. Settlement tier, active buildings, defensive structures and weighted vault contents establish Prosperity. Ratings are informational and do not introduce a second currency.
- Server-synchronized kingdom map data powers the optional client-side Xaero's World Map border and Town Center overlay. Xaero is not required on the server.
- Management, blueprint and ballista screens use native Minecraft buttons, item icons, pixel fonts and beveled panel styling.

No live SMP server files or worlds are modified by this branch. All changes are isolated to the development branch and must be tested on a copied world before use on the live SMP.
