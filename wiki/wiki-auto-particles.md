## Creating Auto Particles

> The easiest way is the **in-game editor**: open **General → Open Particles Editor**, choose a pack and press **Edit Auto Particles**.
> It shows which items an auto particle catches, a live preview on any item and **Check Item** — why an item gets exactly this auto particle.

**Auto particles** (technically "particle families") give particles to **modded items** that have no particles of their own. Instead of writing a config for every item, you describe a group of items by keywords, tags or mods, and the mod recolors particle templates into the colors of each item.

Auto particle configs are `.json` files inside a resource pack:

```
assets/<namespace>/inventory_particles/families/<any/path>.json
```

- Comments (`// ...`) are allowed, `.json5` files are **not loaded**.
- A config with the same namespace and path as a mod config replaces it.
- Configs in the old `assets/inventory_particles/ifamilies/` folder and in the old format still load (the old format is converted while loading), but both will be removed in the next major version. Open them in the editor and save to update them.

### When Auto Particles Are Used

An item gets an auto particle only if:
1. It is a **modded** item. Vanilla (`minecraft:`) items never get auto particles.
2. It has **no particles from regular configs**. A regular config for the item always wins.
3. Auto particles are allowed for it in the mod settings (**Auto Particle Generation**, lists of mods and items).

Every item gets **one** auto particle config at most:
1. All configs whose `item_filters` match the item are sorted by `priority`, the highest first.
2. The first one that has at least one working particle is used.
3. If nothing matches, the fallback `inventory_particles:inventory_particles/families/fallback/standard` is used, it catches any modded item.

### File Structure

```
assets/<namespace>/
├── inventory_particles/
│   ├── families/                        ← Auto particle configs (*.json)
│   │   ├── dust/
│   │   │   └── dust.json
│   │   └── ...
│   └── particles/                       ← Regular configs, auto particles can copy their visuals
└── textures/inventory_particles/
    └── family/                          ← Templates for "generate_from_palette" (*.png)
        ├── dust/
        │   ├── dust_0.png
        │   └── ...
        └── ...
```

Template references work like particle textures: `"inventory_particles:dust/dust_0.png"` refers to `assets/inventory_particles/textures/inventory_particles/family/dust/dust_0.png`.

> Generated textures are cached in `config/inventory-particles/cache/`. If you changed templates and still see the old colors, press **Invalidate Cache Now** in the mod settings.

---

## — Config Options —

### `priority`

> Type: `Integer` | Example: `1500` | Default Value: `1000`

When several auto particles match the same item, the one with the highest priority is used.

Priorities of the mod configs, so you can put yours before or after them:
- `1800` — `drip/fluid` (buckets, boats, drinks)
- `1599` — `glint/glint` (tools, armor, ingots, gems...)
- `1500` — `dust/dust` (powders, dusts, dyes)
- `1000` — most others (`leaves/leaves`, `piece/wool/wool`, `piece/food/food`, `tnt/tnt`...)
- `200` — `fallback/standard`, used when nothing else matches

---

### `item_filters`

> Type: `Object` | Example: See below | Default Value: `{}` (matches nothing)

Which items the auto particle catches. An item matches if **any** whitelist rule matches it and **no** blacklist rule does.

Every filter can be a simple list (a whitelist):
```json
"id_keywords": ["dust", "powder"]
```
or an object with a whitelist and a blacklist:
```json
"id_keywords": {
	"whitelist": ["dust", "powder"],
	"blacklist": ["redstone"]
}
```

#### `id_keywords`

> Type: `Array` or `Object` | Example: `["dust", "powder"]`

Words of the item id. The id path is split by `_` and `/`, so `mymod:ruby_sword` has the words `ruby` and `sword`, and matches `"sword"`, but not `"swo"`.

Add `@` to match **any part** of the id path: `"@dust"` matches `mymod:stardust`, `mymod:dusty_book`, etc.

#### `tags`

> Type: `Array` or `Object` | Example: `["c:dusts"]`

Item tags, **without** `#`. `"@dusts"` matches any tag that contains `dusts`.

#### `mods`

> Type: `Array` or `Object` | Example: `["create"]`

Mod ids (item namespaces). `"@create"` matches `create`, `createaddition`, `create_enchantment_industry`, etc.

#### Example — Item Filters (from `glint/glint`, shortened):
```json
"item_filters": {
	"id_keywords": {
		"whitelist": [
			"sword",
			"pickaxe",
			"axe",
			"ingot",
			"gold",
			"iron"
		],
		"blacklist": [
			"wood",
			"wooden",
			"stone",
			"leather",
			"cardboard"
		]
	},
	"tags": [
		"c:buckets",
		"c:tools",
		"c:armors",
		"c:chains"
	]
}
```
Metal and gem items glint, but `mymod:wooden_sword` doesn't: it matches `sword`, but `wooden` is blacklisted.

---

### `particles`

> Type: `Array of Objects` | Example: See below | Default Value: `[]`

Particles of this auto particle. **All of them** spawn together on the item, so you can combine, for example, dust and sand (see `tnt/tnt`).

Every particle has the visual fields of a regular particle config and a `basic_holder` instead of `holders`.

#### Visual Fields

`life_time`, `animation_type`, `animation_speed`, `size`, `textures` and `physics` work exactly like in regular configs, see **Creating Custom Particles**.

##### `copy_visual_from`

> Type: `String` | Example: `"dust/color_dust/color_dust"` | Optional

Copies all visual fields from a **regular** particle config (path relative to the `particles` folder). Any visual field written in the particle replaces the copied one, as a whole.

This is the usual way: take the physics and animation of a mod config, and only replace the textures:

```json
"particles": [
	{
		"copy_visual_from": "drip/water_drip",
		"textures": {
			"type": "generate_from_palette",
			"templates": [
				"inventory_particles:drip/liquid_drip_0.png",
				"inventory_particles:drip/liquid_drip_1.png",
				"inventory_particles:drip/liquid_drip_2.png"
			],
			"palette_from": "fluid",
			"palette_matching": {
				"luminance": true,
				"saturation": false,
				"frequency": false
			}
		}
	}
]
```
(from `drip/fluid`) Drops fall like the water drip, but get the color of the fluid in the bucket.

Without `copy_visual_from` all visual fields are written right in the particle, like in `fallback/standard`.

If `copy_visual_from` points to a config that doesn't exist, this particle is skipped.

##### `textures`

Besides a regular list of textures, auto particles support textures generated from the item colors:

> Type: `Object` | Example: See above

- `type`: `"generate_from_palette"`.
- `templates`: Template textures from `textures/inventory_particles/family/`. Draw them in **grayscale**: every template color is replaced by an item color of similar brightness, so dark pixels become the dark colors of the item and light pixels the light ones.
- `palette_from`: Where to take the colors from.
- - `"item"` (default) — the item itself.
- - `"fluid"` — for buckets, the fluid inside. Other items use their own colors.
- `palette_matching`: How to choose the item color for every template color. At least one must be `true`, otherwise nothing is generated.
- - `luminance` — colors with similar brightness are preferred. Almost always `true`.
- - `saturation` — bright, saturated colors are preferred over gray ones. Good for dusts and dyes.
- - `frequency` — colors that cover more pixels of the item are preferred, rare details are ignored.

**Example — Mod settings for different items:**
- `dust/dust` — `luminance`, `saturation`, `frequency`: the most noticeable main color of the powder.
- `piece/wool/wool` — `luminance`, `frequency`: the main color of the wool, without saturation boost.
- `drip/fluid`, `glint/glint`, `leaves/leaves` — only `luminance`: keeps all shades of the item.

A regular texture list also works. Then the textures are not recolored, like the gunpowder in `tnt/tnt`.

#### `basic_holder`

> Type: `Object` | Example: See below

Where and how often the particle spawns on every caught item. Same fields as a holder of a regular config, but **without** `item` and `name`.

- `spawn_area` — Default: `"#auto"`.
- `spawn_count` — Default: `[1, 20]`.
- `spawn_frequency` — Default: `[20, 60]`.
- `speed_coefficient` — Default: `1.0` (much more than in mod configs, usually you want `0.1`–`0.3`).
- `color` — Default: `"standard"`. Generated textures already have the item colors, so it's mostly used for regular textures (see `tnt/tnt`).
- `nbt_conditions_match`, `nbt_conditions` — like in regular configs.

##### `spawn_area`: `#auto`

`"#auto"` spawns particles only on the item pixels **similar in color to the particle textures**. A red-and-white item with red dust particles gets them only on its red part.

If the item has no such pixels, `fallback` is used, so `#auto` is almost always written like this:
```json
"spawn_area": {
	"area": "#auto",
	"fallback": "#dynamic"
}
```
Masks and `"#dynamic"` work too, see **Creating Custom Particles**.

---

## Examples

#### Example — Dust (from `dust/dust`):
```json
{
	"priority": 1500,
	"item_filters": {
		"id_keywords": [
			"powder",
			"gunpowder",
			"sugar",
			"dust",
			"dye",
			"ash",
			"ashen"
		],
		"tags": [
			"c:dusts"
		]
	},

	"particles": [
		{
			"copy_visual_from": "dust/color_dust/color_dust",
			"textures": {
				"type": "generate_from_palette",
				"templates": [
					"inventory_particles:dust/dust_0.png",
					"inventory_particles:dust/dust_1.png",
					"inventory_particles:dust/dust_2.png"
				],
				"palette_from": "item",
				"palette_matching": {
					"luminance": true,
					"saturation": true,
					"frequency": true
				}
			},

			"basic_holder": {
				"spawn_area": {
					"area": "#auto",
					"fallback": "#dynamic"
				},

				"spawn_count": [0, 2],
				"spawn_frequency": [10, 20],
				"speed_coefficient": 0.25,
				"nbt_conditions_match": "any",
				"nbt_conditions": []
			}
		}
	]
}
```
Every modded powder, dust and dye gets dust particles of its own color.

#### Example — Several particles (from `tnt/tnt`, shortened):
```json
{
	"priority": 1000,
	"item_filters": {
		"id_keywords": [
			"tnt"
		]
	},

	"particles": [
		{
			"copy_visual_from": "dust/gunpowder_dust",

			"basic_holder": {
				"spawn_area": {
					"area": "#auto",
					"fallback": "#dynamic"
				},

				"spawn_count": [2, 4],
				"spawn_frequency": [10, 20],
				"nbt_conditions_match": "any",
				"nbt_conditions": []
			}
		},
		{
			"copy_visual_from": "vanilla/generic/sand/sand_sand",

			"basic_holder": {
				"spawn_area": {
					"area": "#auto",
					"fallback": "#dynamic"
				},

				"spawn_count": [0, 1],
				"spawn_frequency": [10, 40],
				"speed_coefficient": 0.1,
				"color": {
					"mode": "gradient_random_static",
					"values": ["#C8C08E", "#E8E0AE"],
					"speed": 5
				},
				"nbt_conditions_match": "any",
				"nbt_conditions": []
			}
		}
	]
}
```
Modded TNT drops gray gunpowder and sand-colored sand at the same time. The textures are not generated here: gunpowder is always gray, and the sand gets its color from `color`.

#### Example — Your own mod:
```json
{
	"priority": 2000,
	"item_filters": {
		"mods": [
			"mymod"
		],
		"id_keywords": {
			"whitelist": [
				"@crystal"
			],
			"blacklist": [
				"broken"
			]
		}
	},

	"particles": [
		{
			"copy_visual_from": "glint/diamond_glint0",
			"textures": {
				"type": "generate_from_palette",
				"templates": [
					"inventory_particles:glint/glint0_0.png",
					"inventory_particles:glint/glint0_1.png",
					"inventory_particles:glint/glint0_2.png",
					"inventory_particles:glint/glint0_3.png",
					"inventory_particles:glint/glint0_4.png"
				],
				"palette_from": "item",
				"palette_matching": {
					"luminance": true,
					"saturation": false,
					"frequency": false
				}
			},

			"basic_holder": {
				"spawn_area": {
					"area": "#auto",
					"fallback": "#dynamic"
				},

				"spawn_count": [0, 2],
				"spawn_frequency": [10, 40],
				"speed_coefficient": 0.1
			}
		}
	]
}
```
Every item from `mymod`, and every item with `crystal` in its id from any mod, glints in its own colors, except broken ones. With priority `2000` it wins over all mod auto particles.

---

## Tips and Best Practices

- **Check Item** in the editor shows all auto particles that match an item, by priority, and why the winner was chosen. Use it when an item gets an unexpected auto particle.
- Auto particles never replace regular configs. To change particles of one specific item, write a regular config for it instead.
- Prefer `tags` and `mods` over very short `id_keywords`: a keyword like `"ash"` also matches `mymod:ash_planks`.
- Use `blacklist` to exclude items your keywords catch by accident, like `"wooden"` for metal glints.
- Start from a mod auto particle and change only `item_filters`, `priority` and the templates.
