# RatRep modding

Forge 1.20.1. Commands start with `/ratrep`. Textures come from **resource packs** (`assets/`). Faction rules come from **datapacks** (`data/`). A combined folder can contain both.

Reload resources with `F3+T`. Reload datapacks with `/reload`.

## Commands

| Command | Permission | Effect |
|---|---|---|
| `/ratrep help` | anyone | Lists commands |
| `/ratrep popups [on\|off\|toggle]` | anyone (player) | Client HUD pop-ups. No args = toggle |
| `/ratrep reputation <player>` | anyone | Sidebar leaderboard for that player (~13s). **No chat dump.** Console still prints the list (no sidebar) |
| `/ratrep reputation add <faction> <amount> <player>` | 2 | Add, then clamp |
| `/ratrep reputation subtract <faction> <amount> <player>` | 2 | Subtract, then clamp |
| `/ratrep reputation set <faction> <amount> <player>` | 2 | Set, then clamp |
| `/ratrep reputation reset <player>` | 2 | All factions → 0 |

Faction ids: `ratrep:virtue`, `ratrep:neutral`, `ratrep:evil`, `ratrep:holy`, `ratrep:demonic`, `ratrep:ender`, `ratrep:nature`, `ratrep:magic`. Bare `virtue` is remapped from `minecraft:virtue` → `ratrep:virtue`.

Add/subtract/set/reset still confirm in chat. `/ratrep reputation <player>` does not.

## Client config

Generated file: `config/ratrep-client.toml`

```toml
[client]
	#Show the animated reputation bar when standing changes by a milestone.
	reputationPopups = true
```

| Key | Type | Default | Notes |
|---|---|---|---|
| `client.reputationPopups` | boolean | `true` | Same flag as `/ratrep popups` |

There is no `ratrep-common.toml` or `ratrep-server.toml`. Ranges, discounts, and benefits are datapack JSON.

## Datapacks

`pack.mcmeta` `pack_format` **15** (1.20.1).

```
data/<namespace>/ratrep/
  factions/*.json
  entity_factions/*.json
  kill_profiles/*.json
```

File id is `<namespace>:<filename>`. Override a built-in faction by shipping `data/ratrep/ratrep/factions/<name>.json`.

### Faction JSON

Path: `data/<ns>/ratrep/factions/<id>.json`

| Field | Type | Default | Notes |
|---|---|---|---|
| `id` | string RL | file id | Optional override |
| `display_name` | chat component | `faction.<ns>.<path>` | Vanilla component JSON |
| `enabled` | bool | `true` | `false` drops the faction |
| `min` / `max` | int | `-500` / `500` | Clamp range |
| `enemies` | string RL[] | `[]` | Kill this faction → bonus to these |
| `hunts_player` | bool | `true` | Mortal-enemy hunt AI |
| `on_killed` | `{faction, delta}[]` | `[]` | Non-empty **replaces** default kill math |
| `kill_enemy_bonus` | int | `2` | Used only when `on_killed` is empty. Default kill: this faction −2, each enemy `+kill_enemy_bonus` |
| `trade.refuse_at` | int | `min` | Also accepts top-level `refuse_at` |
| `trade.discounts` | `{min, percent}[]` | `[]` | Highest matching `percent` wins |
| `benefits` | `{threshold, type, label}[]` | `[]` | `type` default `"custom"`. Labels only unless another mod registers a handler |
| `theme` | string RL | faction id | Client theme file `assets/<ns>/ratrep/themes/<path>.json` |

Example:

```json
{
  "display_name": { "translate": "faction.mypack.wardens" },
  "enabled": true,
  "min": -500,
  "max": 500,
  "enemies": ["ratrep:evil"],
  "hunts_player": true,
  "on_killed": [],
  "kill_enemy_bonus": 2,
  "trade": {
    "refuse_at": -500,
    "discounts": [
      { "min": 100, "percent": 10 },
      { "min": 250, "percent": 20 },
      { "min": 350, "percent": 30 },
      { "min": 500, "percent": 40 }
    ]
  },
  "benefits": [
    { "threshold": 250, "type": "trade_discount", "label": { "text": "20% discount" } },
    { "threshold": 500, "type": "max_ally", "label": { "translate": "ratrep.benefit.max_ally" } }
  ],
  "theme": "mypack:wardens"
}
```

Shipped ladder: **100** 10% off, **250** 20% off, **350** 30% off, **500** True Ally / 40% off, **−500** mortal enemy / refuse trade. HUD pop-ups fire every **25** points. Marker overlays play when standing crosses **±250** or hits the cap **±500**.

### Entity factions

Path: `data/<ns>/ratrep/entity_factions/<name>.json`

```json
{
  "faction": "ratrep:evil",
  "entity": "solarsmobs:thief",
  "tag": "solarsmobs:bandits"
}
```

`entity` and `tag` are optional; include at least one. `tag` is an entity-type tag RL.

### Kill profiles

Path: `data/<ns>/ratrep/kill_profiles/<name>.json`

If present for that entity type, these deltas **replace** faction `on_killed` / default kill math.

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

`entity` defaults to the file id.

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

Default namespace is `ratrep`. A faction’s `theme` field selects which theme JSON to load.

### Texture sizes

Blit maps the **whole image** onto a fixed dest rect. Larger files sharpen; they do not change HUD layout. The reputation screen stretches the bar to list width × **10** px.

| Slot | HUD dest | Author at (recommended) | Min | Max | Notes |
|---|---|---|---|---|---|
| Icon | 16×16 | **32×32** | 16×16 | 64×64 | Power of two. UV 0,0 |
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
    "border": "#FFF8E1"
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
| `icon` | no | `textures/gui/reputation/<path>.png` |
| `bar` | no | omitted → solid `fillFor` color |
| `frame` | no | omitted → colored rectangle border |
| `colors.*` | no | Neutral greys. Hex `#RRGGBB` |
| `sounds.*` | no | silent. Values are sound event ids from `sounds.json` |
| `markers.250` / `markers.500` | no | omitted → pulse + faction icon. `frametime` is ticks (50ms) |

`colors.fillFor` lerps pale→deep (positive) or negative_pale→negative_deep (negative) in 25-point steps.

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

1. Enabled resource packs (top of the list wins)
2. Built-in pack `ratrep_faction_themes` (RatPack art, on by default)
3. Jar defaults (`assets/ratrep/...`)

Datapack `theme` only picks the theme **id**. The PNG files must exist in a resource pack or the jar.

To swap one icon: put `assets/ratrep/textures/gui/reputation/virtue.png` in your pack. To retarget a faction to a new theme, set `"theme": "mypack:wardens"` in a datapack and ship `assets/mypack/ratrep/themes/wardens.json` plus its textures.

## RatPack

Folder: `RatPack DataPack/` (combined pack, format 15).

- Detailed 2× bars/frames, faction icons, 250/500 filmstrip FX, sounds, and a copy of the eight faction JSON files.
- Install: copy the folder to `.minecraft/resourcepacks/` **and** `saves/<world>/datapacks/` (or the server world datapacks dir).
- The same assets ship inside the mod as the built-in pack **RatRep: RatPack Themes** (enabled by default). Disable that pack if you want jar defaults or another override pack on top.
