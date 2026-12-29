RatRep Patch Notes
==================

1.1.2
-----
- The mod list now shows the license the project has had all along: MIT (it said All Rights Reserved).
- No gameplay changes.

1.1.1
-----
Performance, determinism, threading and GUI audit. Network protocol is unchanged (3):
1.1.1 and 1.1.0 clients and servers can still connect to each other. Saves are unchanged.

Fixes
- Pop-ups, sounds and benefit labels now fire for negative milestones. 1.1.0 computed the
  first milestone wrongly below 0 and missed most of them (e.g. -20 -> -30 skipped -25,
  -48 -> -50 skipped -50). Going down onto a milestone also counts now (52 -> 50 pops at 50).
- "/ratrep <player> add <faction> 2147483647" and other huge amounts no longer wrap around to
  the faction's minimum; ReputationService.adjust saturates.
- "/ratrep <player>" twice within 13 seconds no longer logs a client error, keeps the old
  title or shows duplicate rows. When the sidebar hides, the server's own sidebar objective
  comes back instead of being cleared. The sidebar objective is now named "ratrep_view".
- Player reputation capabilities are invalidated with the player (no LazyOptional leak), and
  the legacy "ratlib:reputation" copy is read for migration only instead of being saved a
  second time with every player.
- Old saves with both a legacy key (HOLY, ratrep:demonic, ...) and the new id load the new id.
- One broken theme JSON is skipped and logged instead of failing the whole resource reload.
- Reputation screen: no full-opacity text flash on the first/last frame of the fade, no
  darker blobs in the corners of rounded panels, bar fills no longer fade twice as fast as
  textures, and tiny windows no longer produce a negative panel size.
- HUD pop-up: icons, frame, bar and the strike-through now fade out with the text, the last
  fade frames no longer flash the text, and timing uses a monotonic clock.
- The bar track keeps its 1.1.0 look; its alpha is now scaled during fades instead of being
  OR-ed into the color.

Threading
- Editing ratrep-common.toml while a server runs no longer rebuilds the faction tables and
  sends packets from Forge's config-watcher thread; the work runs on the server thread.
- In single-player and on a LAN host, the client no longer overwrites the integrated
  server's faction tables from the render thread when the sync packet arrives.
- Shared faction tables are published safely between threads (volatile, immutable).
- Client standings, the trade overlay and pop-ups are cleared on disconnect.

Determinism
- Datapack files are read in sorted id order. Duplicate faction ids, entity mappings, tag
  mappings and kill profiles resolve "first file wins" and log a warning (was unpredictable).
- An entity in two mapped tags resolves to the first tag rule, the same on every launch and
  on client and server (1.1.0 depended on per-launch hash randomization).
- Sync packets encode in sorted order, so identical state gives identical bytes every run.
- GUI color math uses a StrictMath lookup table, so it gives the same results on every JDK.

Performance
- Standing changes sync once per player per tick instead of once per faction changed.
- Entity -> faction lookups are cached per entity type (reset on /reload, config change and
  tag reload) instead of a registry lookup plus a tag scan on every call.
- Standings are stored as primitive ints (no boxing). The AI helpers do one faction lookup.
- The faction sync packet is encoded once for all players.
- Rounded panels draw as one batched call (was about 55 draw calls each), and the reputation
  screen caches its sorted list, wrapped text and labels instead of rebuilding them every frame.
- Faction colors, fallback themes and readable-text colors are cached.

Build
- build.gradle finds RatLib at "../[1.20.1] RatLib/mcmodsrepo" (override with
  -Pratlib_repo=<path>). JUnit tests added: ./gradlew test.

1.1.0
-----
- Reputation now ranges from -1000 to 1000 for every faction (was -500 to 500). Datapack
  factions without "min"/"max" also default to -1000/1000. Existing standings are kept.
- Reaching the max with a faction now lowers its opposite by 10 (was 100).
- Trade discounts scale linearly: +1.25% every 25 reputation, 25% at 500, 50% at 1000.
  New datapack field trade.linear_discount { max_percent, step }. The old "discounts"
  ladder still works; the better of the two applies. Discounts can now be fractional
  (the screen and trade overlay show e.g. "12.5%").
- Commands moved up a level and take the players first:
    /ratrep <players>                           (show reputation)
    /ratrep <players> add|subtract|set <faction> <amount>
    /ratrep <players> reset
  e.g. "/ratrep reputation add ratrep:aether 500 @p" is now "/ratrep @p add ratrep:aether 500".
  <players> is a standard player argument (names, @p, @a, @s, selectors).
  "/ratrep reputation reset all" is now "/ratrep @a reset".
- Faction Reputation screen:
  - The key that opens it now also closes it (Esc still works).
  - Faction names are drawn in their faction color (adjusted to stay readable on the
    light and dark GUI themes). Themes can set it with colors.name.
  - Expanding a faction shows your standing: slightly positive/negative (26-99),
    positive/negative (100-249), strong/poor (250-499), very strong/poor (500-749),
    excellent/terrible (750-999), and at +/-1000 "You are a well respected figure in the
    <faction> faction." / "You are a known public menace to the <faction> faction."
    Bands scale with each faction's min/max. Neutral now means -25..25 (was -49..49).
- New faction icons: 64x64 badges in one shared style (bevelled rim, glowing glyph):
  Virtue sun-and-heart, Aether winged orb with halo, Nature leaf, Neutral scales,
  Magic arcane star, Ender eye, Nether flame, Evil skull. The 250/500 marker FX use the
  new glyphs. Neutral is now a light silver-blue (icon, bar, frame, colors) so it no longer
  looks like Evil.
- HUD marker overlay and bar color ramp follow the faction's max (half-way marker at 500,
  full color at 1000) instead of fixed 250/500.
- Network protocol bumped to 3; clients and servers must both run 1.1.0.

1.0.11
------
- The RatRep config-screen tab is registered on the main thread. Client setup runs mods
  in parallel, so registering alongside Solar's Mobs and Rat Currency could crash startup
  or drop a tab.

1.0.10
------
- Requires RatLib 1.0.7+.
- A malformed datapack file (wrong value type, missing required field, invalid id, or a
  top-level array) is now skipped and logged as "[RatRep] Skipping <kind> file <id>: <reason>".
  Previously one bad file failed the whole /reload and could stop a world from loading.
- entity_factions: invalid entity/tag ids are now logged instead of silently ignored,
  "#ns:path" tag ids are accepted, and "entities"/"tags" may be a single string.
- docs/MODDING.md rewritten as a full datapack reference (quick start, field tables,
  override rules, troubleshooting).
