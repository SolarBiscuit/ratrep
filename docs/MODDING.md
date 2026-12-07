# RatRep modding

Forge 1.20.1. Commands start with `/ratrep`. Textures come from **resource packs** (`assets/`). Faction rules come from **datapacks** (`data/`). A combined folder can contain both.

Reload resources with `F3+T`. Reload datapacks with `/reload`.

**Contents**

- [Commands](#commands)
- [Client config](#client-config) / [Common config](#common-config)
- [Datapacks](#datapacks)
  - [Quick start](#quick-start-your-first-faction)
  - [How loading works](#how-loading-works)
  - [Faction JSON](#faction-json)
  - [How reputation changes](#how-reputation-changes)
  - [Standing tiers and thresholds](#standing-tiers-and-thresholds)
  - [Entity factions](#entity-factions)
  - [Kill profiles](#kill-profiles)
  - [/reload and client sync](#reload-and-client-sync)
  - [Troubleshooting](#troubleshooting)
- [Resource packs](#resource-packs)
- [Override order](#override-order)
- [RatPack](#ratpack)
- [Java API (for mods)](#java-api-for-mods)

## Commands

| Command | Permission | Effect |
|---|---|---|
| `/ratrep help` | anyone | Lists commands |
| `/ratrep popups [on\|off\|toggle]` | anyone (player) | Client HUD pop-ups. No args = toggle |
| `/ratrep <players>` | anyone | One player: sidebar leaderboard for them (~13s), **no chat dump**. Several players, or run from console: the list is printed in chat |
| `/ratrep <players> add <faction> <amount>` | 2 | Add, then clamp |
| `/ratrep <players> subtract <faction> <amount>` | 2 | Subtract, then clamp |
| `/ratrep <players> set <faction> <amount>` | 2 | Set, then clamp |
| `/ratrep <players> reset` | 2 | All factions → 0 for those players (`/ratrep @a reset` = every online player) |

`<players>` is a normal player argument: a name, `@p`, `@a`, `@s`, or a selector such as `@a[distance=..10]`. Vanilla rules apply, so selectors need permission level 2.

Faction ids: `ratrep:virtue`, `ratrep:neutral`, `ratrep:evil`, `ratrep:aether`, `ratrep:nether`, `ratrep:ender`, `ratrep:nature`, `ratrep:magic`. Bare `virtue` is remapped from `minecraft:virtue` → `ratrep:virtue`. `holy` and `demonic` still alias to Aether and Nether. Factions from other namespaces must be typed in full (`mypack:wardens`); tab-completion lists every loaded faction.

Add/subtract/set/reset still confirm in chat. `/ratrep <player>` does not.

Before 1.1.0 these lived under `/ratrep reputation ...` with the players last (`/ratrep reputation add ratrep:aether 500 @p`). That form is gone; use `/ratrep @p add ratrep:aether 500`.

`add`/`subtract`/`set` go through the same code path as kills, so they also fire pop-ups, benefit events, and the [opposite-faction penalty](#how-reputation-changes). `reset` writes 0 directly, so it fires none of these.

## Client config

Generated file: `config/SolConfig/ratrep/ratrep-client.toml` (an old `config/ratrep-client.toml` is moved there automatically).

```toml
[client]
	#Show the animated reputation bar when standing changes by a milestone.
	reputationPopups = true
	#Reputation screen appearance. DARK is the default.
	#Allowed Values: DARK, LIGHT
	guiTheme = "DARK"
	#Remap faction colors for color-vision deficiency.
	#Allowed Values: DEFAULT, PROTANOPIA, DEUTERANOPIA, TRITANOPIA
	colorVision = "DEFAULT"
```

| Key | Type | Default | Notes |
|---|---|---|---|
| `client.reputationPopups` | boolean | `true` | Same flag as `/ratrep popups` |
| `client.guiTheme` | enum | `DARK` | Dark or light reputation screen chrome |
| `client.colorVision` | enum | `DEFAULT` | Accessibility palettes for bars, HUD, screen, and Jade |

Open the options screen from the Mods menu **Config** button. The reputation screen itself is opened with the **Open Reputation** key (category *RatRep*, unbound by default).

## Common config

Generated file: `config/SolConfig/ratrep/ratrep-common.toml` (an old `config/ratrep-common.toml` is moved there automatically).

Use this to add or remove mobs from factions by entity ID (`modid:entity`). Modded IDs work. Unknown IDs are ignored. If an ID is in both an extra list and a remove list, extra wins. `remove` also clears `Factioned` assignments from companion mods (for kills, Jade, and trader discounts; see [Troubleshooting](#troubleshooting) for the exceptions).

Comments in the generated file list the built-in presets (Solar's Mobs only; vanilla mobs are not faction members). Ranges, discounts, and benefits stay in datapack JSON. Extra lists can still add any entity ID, including vanilla.

All keys live under `[factions]`, two lists per built-in faction:

```toml
[factions]
	virtue_extra = []
	virtue_remove = []
	aether_extra = []
	aether_remove = []
	# ... nature, neutral, magic, ender, nether, evil
	evil_extra = ["minecraft:pillager", "minecraft:vindicator"]
	evil_remove = []
```

- Only the eight built-in factions have lists. Mobs for a datapack faction (`mypack:wardens`) must be assigned with [entity factions](#entity-factions).
- An ID in more than one `_extra` list goes to the first faction in display order: virtue, aether, nature, neutral, magic, ender, nether, evil.
- `_extra` entries beat datapack mappings for the same entity. `_remove` entries beat everything (datapack, tags, and `Factioned` code), unless the same ID is also in an `_extra` list.
- Saving the file while a world is running rebuilds the mob table and resyncs every client. No `/reload` needed.

## Datapacks

`pack.mcmeta` `pack_format` **15** (1.20.1).

```
data/<namespace>/ratrep/
  factions/*.json          one file = one faction
  entity_factions/*.json   which mobs belong to which faction
  kill_profiles/*.json     per-mob kill rewards/penalties (optional)
```

File id is `<namespace>:<filename>`. Override a built-in faction by shipping `data/ratrep/ratrep/factions/<name>.json`.

### Quick start: your first faction

A minimal datapack that adds a **Wardens** faction, puts pillagers and vindicators in it, and reuses RatRep's neutral art:

```
saves/<world>/datapacks/my_wardens/
├── pack.mcmeta
└── data/
    └── mypack/
        └── ratrep/
            ├── factions/
            │   └── wardens.json
            └── entity_factions/
                └── wardens_mobs.json
```

`pack.mcmeta`

```json
{
  "pack": {
    "pack_format": 15,
    "description": "Wardens faction for RatRep"
  }
}
```

`data/mypack/ratrep/factions/wardens.json` → faction id `mypack:wardens`

```json
{
  "display_name": { "text": "Wardens" },
  "enemies": ["ratrep:evil"],
  "trade": {
    "discounts": [
      { "min": 100, "percent": 10 },
      { "min": 300, "percent": 25 }
    ]
  },
  "benefits": [
    { "threshold": 1000, "type": "max_ally", "label": { "text": "The Wardens consider you one of their own" } }
  ],
  "theme": "ratrep:neutral"
}
```

`data/mypack/ratrep/entity_factions/wardens_mobs.json`

```json
{
  "faction": "mypack:wardens",
  "entities": ["minecraft:pillager", "minecraft:vindicator"]
}
```

Then:

1. Run `/reload` (or rejoin the world).
2. Check it loaded: `/ratrep @p add mypack:wardens 120`. The pop-up bar should appear, and the faction shows in the reputation screen.
3. Kill a pillager: Wardens −2, Evil +2 (every faction in `enemies` gets `kill_enemy_bonus`, default 2).

Everything not written in the file uses its default (range −1000…1000, refuses trade at −1000, hunts at −1000). Tips:

- Use `{ "text": "..." }` for names and labels in a datapack. `{ "translate": "..." }` keys only work if every player also has a resource pack with that lang key; otherwise they see the raw key.
- Without `"theme"`, RatRep looks for a theme called `mypack:wardens` and falls back to the icon `mypack:textures/gui/reputation/wardens.png`, which shows as a missing texture unless a resource pack provides it. Pointing `theme` at a built-in theme (`ratrep:neutral`, `ratrep:evil`, ...) borrows its art and colors.

### How loading works

- **File id.** A file's id is `<namespace>:<path inside the folder, without .json>`. `data/mypack/ratrep/factions/wardens.json` → `mypack:wardens`. Subfolders become part of the id (`factions/guilds/smiths.json` → `mypack:guilds/smiths`).
- **Whole-file override, no merging.** When two enabled datapacks contain the *same path*, the one higher in the `/datapack list` order wins and the lower file is ignored completely. Fields are **not** merged, so an override must restate every field you care about; anything left out falls back to the defaults below, not to the built-in file's values.
- **Override a built-in faction:** ship `data/ratrep/ratrep/factions/<name>.json` (same path as the jar).
- **Remove a built-in faction:** override it with `{ "enabled": false }`.
- **Read order.** Within each folder, files are read in alphabetical order of their file id (`namespace:path`). This makes every "first one wins" rule below the same on every launch, machine, server and client.
- **Different files, same id.** A faction file can set `"id"` to claim another id. If two different files end up with the same faction id (or two kill profiles name the same `entity`), the **first file in read order** wins and the later one is logged as a warning (`... is defined again in ...; keeping the first`). Override by path instead of by `"id"`.
- **entity_factions files are combined.** All entity_factions files from every pack and namespace go into one table. They do not replace each other unless they share a path.
- **Strict JSON.** No comments, no trailing commas. A file with a syntax error is skipped and logged. A file that parses but has a wrong value (wrong type, missing required field, invalid id) is also skipped and logged as `[RatRep] Skipping <kind> file <id>: <reason>`; every other file still loads (see [Troubleshooting](#troubleshooting)).
- **Resource locations** must be lowercase `namespace:path` (`a-z 0-9 _ - . /`). A bare name without a namespace means `minecraft:<name>`. Tags are written without `#` (a leading `#` is tolerated in entity_factions `tag`/`tags`).

### Faction JSON

Path: `data/<ns>/ratrep/factions/<id>.json`

Every field is optional. An empty `{}` file is a valid faction with the defaults below.

| Field | Type | Default | Description |
|---|---|---|---|
| `id` | resource location | file id | Overrides the faction id. Avoid it (see above). |
| `display_name` | text component | `{"translate": "faction.<ns>.<path>"}` | Name in the screen, HUD, Jade, and chat. Any vanilla text component (`"Wardens"`, `{"text": ...}`, `{"translate": ...}`). |
| `enabled` | boolean | `true` | `false` drops the faction entirely (screen, commands, kills). |
| `min` | int | `-1000` | Lowest standing. At or below this the player is a **Mortal Enemy**. |
| `max` | int | `1000` | Highest standing. At or above this the player is a **True Ally**. |
| `enemies` | resource location[] | `[]` | Factions that are *happy when you kill this faction's mobs*. Used by the default kill rule, and by companion-mod AI (Solar's Mobs) to pick fights. One-directional: list it in both files if both sides should count. |
| `hunts_player` | boolean | `true` | Whether this faction's mobs hunt Mortal Enemies. Only affects mobs coded against RatRep (Solar's Mobs). Datapack-assigned mobs keep their vanilla AI. |
| `on_killed` | `{faction, delta}[]` | `[]` | Custom kill rule. When non-empty it **replaces** the default kill rule for this faction. |
| `kill_enemy_bonus` | int | `2` | Default kill rule only: amount each faction in `enemies` gains. Ignored when `on_killed` is non-empty. |
| `trade` | object | — | Trade settings, see below. |
| `trade.refuse_at` | int | value of `min` | Faction traders refuse to trade when standing ≤ this. Also accepted at the top level as `refuse_at` (the `trade` one wins). Set it below `min` to never refuse. |
| `trade.discounts` | `{min, percent}[]` | `[]` | Discount ladder. Also accepted at the top level as `discounts`, but **only if there is no `trade` object**. |
| `trade.linear_discount` | `{max_percent, step}` | none | Discount that grows every `step` standing (default 25) and reaches `max_percent` at `max`. Can be combined with `discounts`; the higher of the two wins. |
| `benefits` | `{threshold, type, label}[]` | `[]` | Perks shown to the player and announced when crossed. Display and events only, see below. |
| `theme` | resource location | faction id | Client theme to draw with, from `assets/<ns>/ratrep/themes/<path>.json` in a resource pack or the jar. |

**`on_killed` row** (also used by kill profile `adjustments`)

| Field | Type | Required | Description |
|---|---|---|---|
| `faction` | resource location | yes | Faction whose standing changes. Can be any faction, including the victim's own. |
| `delta` | int | yes | Amount to add. Negative = penalty. |

**`trade.discounts` row**

| Field | Type | Required | Description |
|---|---|---|---|
| `min` | int | yes | Standing needed (inclusive, `standing >= min`). Not the same thing as the faction's `min`. |
| `percent` | int | yes | Discount on the first cost item. The **highest `percent`** among all rows the player qualifies for is used (row order doesn't matter). Values ≤ 0 do nothing, so a negative row can't raise prices. Prices never drop below 1 item. |

**`trade.linear_discount`**

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `max_percent` | number | yes | — | Discount at `max`. Decimals allowed. |
| `step` | int | no | `25` | Standing per notch. Discount = `max_percent × floor(standing / step) × step / max`. With `max` 1000, step 25 and 50%: +1.25% every 25, 25% at 500, 50% at 1000. Nothing below 0. |

**`benefits` row**

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `threshold` | int | yes | — | Standing at which the benefit applies. Positive = reached going up (`>=`). Negative = reached going down (`<=`). |
| `type` | string | no | `"custom"` | Free-form tag for other mods (see [Java API](#java-api-for-mods)). `"trade_discount"` rows are hidden from the screen's benefit list, because the screen already shows the current discount. |
| `label` | text component | no | empty | Text shown in the reputation screen and the pop-up. Rows with an empty label are not listed in the screen. |

> **Benefits are labels.** RatRep does not grant anything because a `benefits` row exists. The real effects come from `min`/`max` (True Ally / Mortal Enemy), `trade`, and code. The bundled types `max_ally`, `mortal_enemy`, `trade_discount`, and `vanilla_calm` just describe those effects. Another mod can attach behavior to a `type` through `RegisterReputationBenefitTypeEvent`.

Full annotated example: the bundled `data/ratrep/ratrep/factions/evil.json`. The `//` comments are for reading only; remove them in a real file.

```jsonc
{
  "display_name": { "translate": "faction.ratrep.evil" },   // lang key shipped in the jar
  "enabled": true,
  "min": -1000,                                              // Mortal Enemy at -1000
  "max": 1000,                                               // True Ally at 1000
  "enemies": ["ratrep:nature", "ratrep:magic", "ratrep:aether"],
  "hunts_player": true,
  "on_killed": [],                                           // empty → default kill rule
  "kill_enemy_bonus": 2,                                     // kill an Evil mob: Evil -2, Nature/Magic/Aether +2 each
  "trade": {
    "refuse_at": -1000,
    "linear_discount": { "max_percent": 50, "step": 25 }     // +1.25% per 25 standing, 50% at 1000
  },
  "benefits": [
    { "threshold": 250,   "type": "trade_discount", "label": { "translate": "ratrep.benefit.discount_12_5" } },
    { "threshold": 500,   "type": "trade_discount", "label": { "translate": "ratrep.benefit.discount_25" } },
    { "threshold": 750,   "type": "trade_discount", "label": { "translate": "ratrep.benefit.discount_37_5" } },
    { "threshold": 1000,  "type": "max_ally",       "label": { "translate": "ratrep.benefit.max_ally" } },
    { "threshold": 1000,  "type": "vanilla_calm",   "label": { "translate": "ratrep.benefit.evil_vanilla_calm" } },
    { "threshold": -1000, "type": "mortal_enemy",   "label": { "translate": "ratrep.benefit.mortal_enemy" } }
  ],
  "theme": "ratrep:evil"
}
```

`virtue.json` shows the custom kill rule. Killing a Virtue mob costs 2 Virtue and gives Evil +10. Its `enemies`/`kill_enemy_bonus` are ignored for kills because `on_killed` is set, and `"hunts_player": false` means Virtue mobs never hunt the player:

```json
"hunts_player": false,
"on_killed": [
  { "faction": "ratrep:virtue", "delta": -2 },
  { "faction": "ratrep:evil", "delta": 10 }
],
"kill_enemy_bonus": 0
```

Bundled faction relations:

| Faction | `enemies` (gain when you kill this faction) | Kill rule | `hunts_player` |
|---|---|---|---|
| `ratrep:virtue` | evil | `on_killed`: virtue −2, evil +10 | `false` |
| `ratrep:aether` | evil, nether, magic | default | `true` |
| `ratrep:nature` | evil, nether | default | `true` |
| `ratrep:neutral` | — | default | `true` |
| `ratrep:magic` | evil, nether, aether | default | `true` |
| `ratrep:ender` | — | default | `true` |
| `ratrep:nether` | aether | default | `true` |
| `ratrep:evil` | nature, magic, aether | default | `true` |

All eight use −1000/1000 and the same linear discount (50% at 1000).

### How reputation changes

Every player starts at **0** with every faction. Every change is clamped to the faction's `min`…`max`.

**Killing a faction mob.** The killer is the entity's kill credit or the damage source's owner if that is a player, so arrows and other projectiles count. The victim's faction is looked up (see [lookup order](#entity-factions)). If it has none, nothing happens. Then RatRep checks, in order, and stops at the first match:

1. **`ReputationKillEvent`.** If another mod cancels it, nothing changes.
2. **Kill profile** for the victim's entity type with at least one adjustment → apply those adjustments.
3. **`on_killed`** of the victim's faction, if non-empty → apply those rows.
4. **Default rule:** victim's faction **−2** (fixed) and every faction in its `enemies` **+`kill_enemy_bonus`**.

If the victim's faction id is not a loaded (enabled) faction, steps 3–4 do nothing. A kill profile still applies.

**Trading.** Each completed trade with a merchant that has a faction (vanilla villagers/wandering traders included if you map them) gives **+1** with that faction.

**Opposite-faction penalty (fixed in code).** When a player *reaches* a faction's `max` from below, its opposite loses **10**: Virtue ↔ Evil, Aether ↔ Nether. This applies to kills, trades, and commands alike. It cannot be changed or extended to datapack factions.

### Standing tiers and thresholds

| Standing | Effect | Where it comes from |
|---|---|---|
| `>= max` | **True Ally.** Companion-mod mobs of the faction won't attack you or hunt you | `max` |
| `<= min` | **Mortal Enemy.** Companion-mod mobs of the faction hunt you, if `hunts_player` | `min`, `hunts_player` |
| `<= trade.refuse_at` | Faction traders refuse to trade | `trade.refuse_at` |
| `>= discount.min` / every `step` | Trade discount (best of the ladder and the linear discount) | `trade.discounts`, `trade.linear_discount` |
| Crossing a `benefits` threshold | Pop-up label, `ReputationBenefitEvent`, listed in the screen | `benefits` |
| Evil `>= max` | Vanilla zombies (incl. husks, drowned, zombie villagers), creepers, skeletons (incl. strays; not wither skeletons), and spiders (incl. cave spiders) stop targeting you unless you hit that mob in the last ~5 seconds | **Fixed in code** for `ratrep:evil`. The `vanilla_calm` benefit is only its label |

Fixed client behavior:

- HUD pop-ups fire when standing reaches or passes a multiple of **25** it wasn't already on, in either direction and on both sides of 0 (so −2 per kill pops at −25, −50, ... and 52 → 50 pops at 50). Returning to 0 counts. A benefit threshold that isn't a multiple of 25 still fires its event, but may not get a pop-up.
- The pop-up shows the label of the furthest benefit crossed. If several benefits share a threshold, the first one listed is shown.
- Marker overlays play when crossing **half of `max`** (±500 for the stock factions) or reaching the cap (`|standing| >= max`).
- Bar colors ramp in 25-point steps and are fully saturated at the faction's `min`/`max`.
- The reputation screen shows "neutral" while |standing| ≤ **25**. Otherwise it shows a standing line, then the benefits you currently qualify for. The line is picked by how far you are toward `max` (or `min` when negative): under 10% *slightly positive/negative*, under 25% *positive/negative*, under 50% *strong/poor*, under 75% *very strong/poor*, under 100% *excellent/terrible*, and at the cap *"You are a well respected figure in the X faction."* / *"You are a known public menace to the X faction."*
- Faction names in the screen use the theme's `colors.name`, darkened or lightened to stay readable on the light/dark GUI theme.
- The key that opens the reputation screen also closes it (Esc still works).

Trader discounts and refusals only apply to **RatLib `TraderMob` merchants** (Solar's Mobs traders). Mapping a vanilla villager to a faction gives the +1 per trade and the kill rules, but no discount or refusal.

Ship ladder: +1.25% off per 25 standing (**250** 12.5%, **500** 25%, **750** 37.5%), **1000** True Ally / 50% off, **−1000** Mortal Enemy / refuse trade.

**Keep `min <= 0 <= max`.** Nothing checks this. With `min > max`, clamping breaks, and a range that excludes 0 leaves new players outside it until their first change.

### Entity factions

Path: `data/<ns>/ratrep/entity_factions/<name>.json`. The file name doesn't matter. Use one file per faction, per mod, or per anything.

| Field | Type | Required | Description |
|---|---|---|---|
| `faction` | resource location | **yes** | Faction these mobs belong to. |
| `entity` | entity id string | no | One entity type. |
| `entities` | entity id string[] | no | Several entity types. A single string also works. |
| `tag` | entity-type tag id | no | One entity-type tag. Write it without `#` (a leading `#` is stripped). |
| `tags` | entity-type tag id[] | no | Several tags. A single string also works. |

`entity` / `entities` / `tag` / `tags` are optional; include at least one. Tags are entity-type tag resource locations. Built-in presets ship under `data/ratrep/ratrep/entity_factions/` (Solar's Mobs only; Nether Dragon Knights use `Factioned` and have no datapack file). Common.toml extra/remove lists overlay these after datapack load. Vanilla mobs are not faction members.

```json
{
  "faction": "ratrep:evil",
  "entity": "solarsmobs:thief",
  "entities": ["minecraft:witch", "minecraft:evoker"],
  "tag": "minecraft:raiders",
  "tags": ["mypack:bandits"]
}
```

Bundled example (`data/ratrep/ratrep/entity_factions/neutral.json`):

```json
{
  "faction": "ratrep:neutral",
  "entities": ["solarsmobs:archer", "solarsmobs:bard"]
}
```

Using your own tag: create a normal entity-type tag and reference it without `#`.

```
data/mypack/tags/entity_types/bandits.json      → { "values": ["minecraft:pillager", "minecraft:vindicator"] }
data/mypack/ratrep/entity_factions/bandits.json → { "faction": "ratrep:evil", "tag": "mypack:bandits" }
```

**Lookup order** (first match wins):

1. Common config `_remove` lists → no faction.
2. Direct entity ids: common config `_extra` lists, then datapack `entity`/`entities`.
3. The mob's own code (`Factioned`, e.g. Solar's Mobs Nether Dragon Knights).
4. Datapack `tag`/`tags`.

Things to know:

- An entity or tag id that is not a valid resource location (uppercase, spaces) is skipped with a `[RatRep] Ignoring invalid ... id` warning; the rest of the file still loads. A *valid* id that matches nothing (a typo like `minecraft:zombe`, or a mod that isn't installed) is kept but never matches, with no log message. An invalid `faction` id skips the whole file.
- `faction` is not checked against the loaded factions. Mobs mapped to a missing or disabled faction show its raw name in Jade, and kills give nothing (unless a kill profile applies).
- If the same entity is mapped to two factions in different files, the **first file in read order** wins and the conflict is logged (`[RatRep] entity ... is mapped to ... and again to ...`). The same goes for one tag mapped twice.
- If an entity matches two mapped tags, the tag that comes **first** wins: tags are tried in file read order, then in the order they appear inside the file. Servers and clients use the same order. Still, map each mob once where you can.
- A datapack mapping makes a mob count for kills, trades, Jade, and trader pricing. It does **not** change the mob's AI. True Ally peace and Mortal Enemy hunting only exist for mobs whose code asks RatRep (Solar's Mobs).

### Kill profiles

Path: `data/<ns>/ratrep/kill_profiles/<name>.json`. None ship with the mod.

If present for that entity type, these deltas **replace** faction `on_killed` / default kill math.

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `entity` | entity id | no | file id | Entity type this profile is for. Single id; tags are not supported. |
| `adjustments` | `{faction, delta}[]` | no | `[]` | Same row format as `on_killed`. |

```json
{
  "entity": "solarsmobs:arborist",
  "adjustments": [
    { "faction": "ratrep:virtue", "delta": -2 },
    { "faction": "ratrep:nature", "delta": -10 },
    { "faction": "ratrep:evil", "delta": 10 }
  ]
}
```

`entity` defaults to the file id, so `data/solarsmobs/ratrep/kill_profiles/arborist.json` with no `entity` field targets `solarsmobs:arborist`.

- A kill profile only runs if the victim **already has a faction** (via entity factions, config, tag, or `Factioned`). A profile for an unaffiliated mob never fires.
- An empty or missing `adjustments` list does **not** block reputation changes. It falls through to the faction's normal kill rule. To make a kill give nothing, use one row with `"delta": 0`.
- Adjustment factions are not validated. A misspelled faction still gets a hidden score (clamped to ±1000) that never shows anywhere.

### /reload and client sync

- `/reload` re-reads all three folders and then sends every connected client the full faction list, entity table, tag table, and config removals. The packet is encoded once and the same bytes go to everyone. Joining players get the same packet. The reputation screen, HUD, and Jade update immediately. Players do not need the datapack installed.
- Editing `ratrep-common.toml` while the server runs re-applies the `_extra`/`_remove` lists on the server thread and re-sends the table.
- Standing changes are synced to the player **once per server tick**, at the end of the tick, however many factions changed (a kill usually changes several). Pop-ups are still sent the moment they happen.
- Theme JSON and textures are client resources. They reload with `F3+T`, not `/reload`.
- Player standings are **not** re-clamped on reload. If you lower `max` from 1000 to 200, a player at 1000 stays at 1000 (and counts as a True Ally) until their standing changes again.
- Disabling or removing a faction keeps players' stored scores. Re-enabling it brings them back.

### Troubleshooting

Errors go to `logs/latest.log` on the server (or the client, in single-player).

| Symptom | Likely cause |
|---|---|
| Faction missing; log says `Couldn't parse data file ...` | JSON syntax error (comment, trailing comma, missing quote). Only that file is skipped. |
| Faction / mapping / kill profile missing; log says `[RatRep] Skipping <kind> file <id>: <reason>` | A value of the wrong type (e.g. `"min": "10"`), a missing required field (`faction`, `delta`, `threshold`, discount `min`/`percent`), a file that is a JSON array instead of an object, or an invalid id (uppercase, spaces) in a **strict** field: `id`, `enemies`, `theme`, any `faction`, kill profile `entity`. Only that file is skipped; the reason names the bad field. (Before RatRep 1.0.10 this failed the whole reload.) |
| Mob never gives reputation | Its entity/tag id is misspelled (check the log for `Ignoring invalid ... id`). Or its `faction` isn't a loaded faction. Or it's in a config `_remove` list. Check with Jade: mapped mobs show `Faction: ...`. |
| Kill profile does nothing | Victim has no faction, or `adjustments` is empty. |
| Name shows as `faction.mypack.wardens` | No `display_name`, or a `translate` key with no lang file. Use `{ "text": ... }`. |
| Purple-black icon/bar | No theme with that id. Set `"theme"` to an existing one or ship the textures (see [Resource packs](#resource-packs)). |
| Two factions where one was expected | A pack ships an old id (e.g. `holy.json`/`demonic.json`) next to `aether`/`nether`. Old ids are only aliased in commands and saved player data, **not** in datapack files. Rename them. |
| My override was ignored | Different path from the file you meant to override, or your pack is lower in `/datapack list`. |
| Discount doesn't apply to villagers | Discounts/refusal only work on RatLib `TraderMob` merchants. |
| Config `_remove` mob still gives +1 on trade or still fights | Trade +1 and Solar's Mobs AI read the mob's own `Factioned` id and skip the config/datapack table. |

## Resource packs

`pack.mcmeta` `pack_format` **15**. PNG only (RGBA). No JPEG.

```
assets/<namespace>/
  ratrep/themes/<theme>.json
  textures/gui/reputation/<theme>.png
  textures/gui/reputation/bars/<theme>.png
  textures/gui/reputation/frames/<theme>.png
  textures/gui/reputation/fx/<theme>_250.png
  textures/gui/reputation/fx/<theme>_500.png
  sounds.json
```

Default namespace is `ratrep`. A faction’s `theme` field selects which theme JSON to load. If no theme JSON exists for that id, RatRep uses the icon `<faction ns>:textures/gui/reputation/<faction path>.png`, plain colored bars, and built-in colors for the eight stock names (grey otherwise).

### Texture sizes

Blit maps the **whole image** onto a fixed dest rect. Larger files sharpen; they do not change HUD layout. The reputation screen stretches the bar to list width × **10** px.

| Slot | HUD dest | Author at (recommended) | Min | Max | Notes |
|---|---|---|---|---|---|
| Icon | 16×16 (24×24 in the screen) | **64×64** | 16×16 | 128×128 | Power of two. UV 0,0. Stock icons ship a `.png.mcmeta` with `"blur": true` so they scale smoothly |
| Bar fill | 180×12 | **360×24** | 180×12 | 720×48 | Left-to-right gradient. Fill **crops from the left** |
| Frame | 188×20 | **376×40** | 188×20 | 752×80 | Drawn at bar−4px. Inner track shows where the bar is empty. 8px inset at 2× |
| Marker overlay | 64×64 | filmstrip **64×512** | 64×64 (1 frame) | 128×1024 | Vertical strip: `frame_size × (frame_size * frames)` |

GUI `.mcmeta` animation does **not** tick on these blits. Use a vertical filmstrip; the HUD advances `v = frameIndex * frame_size`.

### Theme JSON

Path: `assets/<ns>/ratrep/themes/<path>.json`

```json
{
  "icon": "ratrep:textures/gui/reputation/virtue.png",
  "bar": "ratrep:textures/gui/reputation/bars/virtue.png",
  "frame": "ratrep:textures/gui/reputation/frames/virtue.png",
  "colors": {
    "pale": "#FFFDE7",
    "deep": "#F5F0DC",
    "negative_pale": "#B0A990",
    "negative_deep": "#6D6758",
    "border": "#FFF8E1",
    "name": "#FFF1B8"
  },
  "sounds": {
    "milestone": "ratrep:reputation.virtue.milestone",
    "max": "ratrep:reputation.virtue.max",
    "min": "ratrep:reputation.virtue.min"
  },
  "markers": {
    "250": {
      "overlay": "ratrep:textures/gui/reputation/fx/virtue_250.png",
      "frames": 8,
      "frame_size": 64,
      "frametime": 2
    },
    "500": {
      "overlay": "ratrep:textures/gui/reputation/fx/virtue_500.png",
      "frames": 8,
      "frame_size": 64,
      "frametime": 2
    }
  }
}
```

| Field | Required | Default |
|---|---|---|
| `icon` | no | `<ns>:textures/gui/reputation/<path>.png` |
| `bar` | no | omitted → solid fill color |
| `frame` | no | omitted → colored rectangle border |
| `colors.pale` / `deep` / `negative_pale` / `negative_deep` / `border` | no | Neutral greys (`#E0E0E0`, `#757575`, `#616161`, `#212121`, `#BDBDBD`). Hex `#RRGGBB`; an unreadable value falls back to the default |
| `colors.name` | no | value of `deep`. Faction-name color in the reputation screen; nudged lighter/darker until it reads on the GUI theme |
| `sounds.milestone` / `max` / `min` | no | silent. Values are sound event ids from `sounds.json` |
| `markers.250` / `markers.500` | no | omitted → pulse + faction icon. `overlay` required inside; `frames` 8, `frame_size` 64, `frametime` 2 (ticks, 50ms). The keys are historical names: `250` plays at half of `max`, `500` at the cap |

The fill color lerps pale→deep (positive) or negative_pale→negative_deep (negative) in 25-point steps, reaching the deep color at the faction's `max`/`min`. `sounds.max` plays on reaching the faction's `max`, `sounds.min` on reaching `min`, `milestone` on any other pop-up.

With a non-default `colorVision` setting, the eight stock faction *names* (by id path, e.g. any `*:evil`) use the built-in accessibility palette instead of the theme colors.

A theme file with a problem (invalid resource location such as uppercase or spaces, wrong value type, top level not an object) is skipped and logged as `[RatRep] Skipping theme file <id>: <reason>`; that faction falls back to the default look and every other theme still loads. Keep ids lowercase.

### Sounds

`assets/<ns>/sounds.json` — vanilla event aliases are enough; no `.ogg` required:

```json
{
  "reputation.virtue.milestone": {
    "sounds": [{ "type": "event", "name": "minecraft:entity.experience_orb.pickup" }]
  }
}
```

Theme keys then point at `ratrep:reputation.virtue.milestone` (namespace + sounds.json key).

## Override order

1. Enabled resource packs above the built-in pack (top of the list wins)
2. Built-in pack `ratrep_faction_themes` (RatPack art, always enabled)
3. Jar defaults (`assets/ratrep/...`)

Datapack `theme` only picks the theme **id**. The PNG files must exist in a resource pack or the jar.

To swap one icon: put `assets/ratrep/textures/gui/reputation/virtue.png` in your pack. To retarget a faction to a new theme, set `"theme": "mypack:wardens"` in a datapack and ship `assets/mypack/ratrep/themes/wardens.json` plus its textures.

## RatPack

Folder: `RatPack DataPack/` (combined pack, format 15).

- Detailed 2× bars/frames, faction icons, 250/500 filmstrip FX, sounds, and a copy of the eight faction JSON files.
- Install: copy the folder to `.minecraft/resourcepacks/` **and** `saves/<world>/datapacks/` (or the server world datapacks dir).
- The same assets ship inside the mod as the built-in pack **RatRep: RatPack Themes** (enabled by default and marked required). It loads at the top by default; move your own resource pack above it to override its art.
- The data half overrides the jar's faction files by path. It must use the current ids (`aether.json`, `nether.json`). A copy that still ships `holy.json`/`demonic.json` adds two extra factions, and `ratrep:holy`/`ratrep:demonic` in `enemies` lists point at the wrong factions.

## Java API (for mods)

Soft-dependency friendly. Content mods only need RatLib to declare membership.

- **Membership:** implement `com.solarbiscuit.ratlib.faction.Factioned` (`ResourceLocation getFactionId()`) on your entity. `com.solarbiscuit.ratrep.faction.Factioned` is deprecated. Datapack entity mappings and config lists take priority over `getFactionId()` for kills, Jade, and pricing.
- **Ids:** `com.solarbiscuit.ratrep.faction.Factions` has the eight constants (`VIRTUE`, `AETHER`, ...). `HOLY`/`DEMONIC` are deprecated aliases. `Factions.canonicalize(id)` maps old ids.
- **Lookups:** `FactionRegistry.get(id)` / `all()` (enabled datapack factions, synced to clients). `FactionLookup.idOf(entity)` / `factionOf(entity)` use the full lookup order.
- **Reading and changing standing (server):** `ReputationService.get(player, id)`, `set(player, id, value)`, `adjust(player, id, delta)`. Changes clamp, fire events, show pop-ups, and are synced to the client at the end of the tick (`ReputationService.sync(player)` sends immediately). `adjust` saturates instead of overflowing, so `adjust(p, id, Integer.MAX_VALUE)` lands on the faction's `max`. All of these are for the server thread only.
- **AI helpers:** `FactionRelations.isMaxAlly(player, id)`, `isMortalEnemy(player, id)`, `cannotAttackPlayer(mob, target)`, `shouldHuntPlayer(mob, player)` (honors `hunts_player`), `isFoeOf(factionId, target)` (uses `enemies`).
- **Events** (all on `MinecraftForge.EVENT_BUS`, server side):

| Event | Cancelable | When |
|---|---|---|
| `ReputationKillEvent` | yes | A player killed a faction mob, before any reputation change. Cancel to skip all kill reputation. |
| `ReputationChangedEvent` | no | After a standing actually changed (post-clamp). Fired once per faction changed. |
| `ReputationBenefitEvent` | no | For each `benefits` row crossed by a change; `gained()` tells the direction. |
| `RegisterReputationBenefitTypeEvent` | no | Posted once, lazily (first datapack sync or first benefit crossing). Call `register(type, handler)` to run code when a benefit of that `type` is crossed. Subscribe early (mod constructor or a static `@EventBusSubscriber`). |

Order inside a change: `ReputationChangedEvent` → benefit events/handlers → pop-up → opposite-faction penalty. The client sync for all of a tick's changes follows at the end of the tick.
