# The Vigorous Handshake — Settlement System 0.1.0
Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
A server-authoritative settlement foundation. Install on both client and server.
## Core rules
- Four tiers and horizontal territory radii: Outpost 24, Settlement 40, Town 56, Kingdom 72 blocks.
- One owned settlement per player; players may join multiple settlements but designate only one Home Settlement.
- Territory is dimension-aware and overlapping claims are rejected.
- Place a Settlement Core block to found an Outpost. Place Defense, Industry and Living markers inside territory to register buildings.
- Upgrade requirements: Settlement needs one registered building of each category; Town needs two of each; Kingdom needs three of each. Tier upgrades also expand member and building capacity.
- Home Settlement benefits do not stack across memberships: Living buildings grant regeneration and Industry buildings grant haste only while inside the designated Home Settlement. Defense buildings strengthen raid defense.
- Player-initiated raids and scheduled raids are separately opt-in. Scheduled raids pair opted-in settlements once per in-game day. Raids are resolved by player presence near the defender's core; this first release records wins/defenses without capturing territory or deleting settlement progress.
## Commands
- `/settlement info` — current or home settlement details.
- `/settlement list` — your memberships.
- `/settlement rename <name>` — rename the settlement you own.
- `/settlement invite <online-player>` — add a member.
- `/settlement leave` — leave a membership (owners must disband).
- `/settlement home set` / `/settlement home info` — set or view your single Home Settlement.
- `/settlement upgrade` — upgrade when building requirements are met.
- `/settlement raids player <true|false>` — opt in/out of player-initiated raids.
- `/settlement raids scheduled <true|false>` — opt in/out of scheduled raids.
- `/settlement raid <settlement-name>` — challenge an opted-in settlement.
- `/settlement disband` — remove your settlement.
## Development status
This is the first mechanics-focused release. Visuals are intentionally plain. Territory, ownership, membership, home selection, building registration, progression, and raid state are stored in Overworld SavedData and remain server-authoritative.
Build with `gradle clean build`; the build runs settlement math assertions.
