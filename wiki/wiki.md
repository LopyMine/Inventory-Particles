## Creating Custom Particles

> The easiest way is the **in-game editor**: join a world, open the mod settings and press **General → Open Particles Editor**.
> It creates the resource pack, shows a live preview and writes configs for you.
> This page explains what every field in these configs does, so you can also write or tweak them by hand.

Particle configs are `.json` files inside a resource pack:

```
assets/<namespace>/inventory_particles/particles/<any/path>.json
```

- `<namespace>` is any namespace you want, for example the id of your pack.
- Comments (`// ...`) are allowed inside `.json` files.
- `.json5` files are **not loaded** from resource packs, rename them to `.json`.
- A config with the same namespace and path as a mod config replaces it. For example, `assets/inventory_particles/inventory_particles/particles/drip/water_drip.json` in your pack replaces the mod's water drip.
- !! Configs in the old `assets/inventory_particles/iparticles/` folder still load, but this layout will be removed in the next major version !!

### File Structure

```
assets/<namespace>/
├── inventory_particles/
│   ├── particles/                       ← Particle configs (*.json)
│   │   ├── drip/
│   │   │   ├── water_drip.json
│   │   │   └── ...
│   │   └── ...
│   ├── families/                        ← Auto particle configs (*.json), see "Creating Auto Particles"
│   └── spawn_areas/                     ← Spawn area masks (*.png)
│       ├── water_bucket_drip.png
│       └── ...
└── textures/inventory_particles/
    ├── particles/                       ← Particle textures (*.png)
    │   ├── drip/
    │   │   ├── water_drip_0.png
    │   │   └── ...
    │   └── ...
    └── family/                          ← Auto particle templates (*.png)
```

Texture references use the namespace of the pack they are in. Example: `"inventory_particles:drip/water_drip_0.png"` refers to `assets/inventory_particles/textures/inventory_particles/particles/drip/water_drip_0.png`, and `"mypack:sparks/spark_0.png"` refers to `assets/mypack/textures/inventory_particles/particles/sparks/spark_0.png`.

> After changing files, reload resources with F3+T (or the **Apply in game** button in the editor).

---

## — Config Options —

### `life_time`

> Type: `Integer` | Example: `300` | Required, positive only

Specifies the lifetime of the particle in ticks (20 ticks = 1 second).

---

### `animation_type`

> Type: `String` | Example: `random_static` | Default Value: `random`

Defines how the particle switches its `textures`.

Possible values:
- `"stretch"`: Plays all textures in order, spread over `life_time`. Each texture is shown for `life_time / textures count` ticks, then the last one stays.
- `"onetime"`: Plays all textures in order, each for `animation_speed` ticks. After the last texture the particle **dies**, even if `life_time` is not over yet.
- `"loop"`: Plays all textures in order, each for `animation_speed` ticks, and starts over.
- `"random"`: Shows a random texture, and picks a new random one every `life_time / textures count` ticks.
- `"random_static"`: Picks a random texture once when the particle spawns and keeps it.

**Example — Glint (from `glint/diamond_glint0`):**
```json
"life_time": 20,
"animation_type": "onetime",
"animation_speed": 2.0,
```
5 textures × 2 ticks = the glint plays once in 10 ticks and disappears.

---

### `animation_speed`

> Type: `Double` | Example: `2.0` | Default Value: `1.0` | Positive only

How many ticks each texture is shown. Used only by `"onetime"` and `"loop"`. Bigger value = slower animation: `1.0` changes the texture every tick, `4.0` every 4 ticks.

---

### `size`

> Type: `Object` | Example: `{"width": 16, "height": 16}` | Default Value: `{"width": 8, "height": 8}`

Defines the size of the particle in GUI pixels (an item slot is 16×16). Can be static or dynamic.

#### Example — Static Size:
```json
"size": {
	"width": 8.0,
	"height": 8.0
}
```

#### Example — Dynamic Size (from `firefly/firefly`):
```json
"size": {
	"interpolation": "ease_in_expo",
	"sizes": {
		"0": {
			"width": 8,
			"height": 8
		},
		"280": {
			"width": 8,
			"height": 8
		},
		"300": {
			"width": 0,
			"height": 0
		}
	}
}
```
The firefly keeps its size for 280 ticks and shrinks to nothing in the last 20 ticks of its `life_time` (300).

- `sizes`: An object with tick-size pairs.
- - The key is the tick at which the particle reaches this size.
- - The value is a size like the static one. It can also have its own `"interpolation"`, used on the way to this size instead of the common one.
- `interpolation`: How the size changes between two keys. Default: `"linear"`. Possible: `linear`, `ease_in_sine`, `ease_out_sine`, `ease_in_out_sine`, and the same `in`/`out`/`in_out` variants of `quad`, `cubic`, `quart`, `quint`, `expo`, `circ`, `back`, `elastic` and `bounce`. See https://easings.net to compare them.

---

### `textures`

> Type: `Array` | Example: `["inventory_particles:drip/water_drip_0.png"]`

List of textures for your particle. Every entry can be a particle texture, an item or a sprite from any atlas, and you can mix them in one list.

#### Example — Particle Texture
```json
"textures": [
	"inventory_particles:void/void_1.png"
],
```
- An id that ends with `.png` is a texture from `textures/inventory_particles/particles/` (see "File Structure").

#### Example — Item Texture
```json
"textures": [
	"minecraft:stick"
],
```
- An id without `.png` renders this item as the particle texture.
- Use F3+H to see item ids in tooltips.

#### Example — Sprite From Another Atlas
```json
"textures": [
	{
		"sprite": "minecraft:block/stone",
		"atlas": "minecraft:blocks"
	}
],
```
- Renders a sprite from any texture atlas of the game, for example `minecraft:blocks` or `minecraft:decorated_pot`.

> There is also a `"generate_from_palette"` textures type, which recolors templates into the colors of each item. It works **only in auto particles**, see "Creating Auto Particles".

---

### `copy_visual_from`

> Type: `String` | Example: `"glint/diamond_glint0"` | Optional

Copies `life_time`, `animation_type`, `animation_speed`, `size`, `textures` and `physics` from another particle config. The path is relative to the `particles` folder, without `.json`. Without a namespace it means `inventory_particles`.

Any of these fields written in your config replaces the copied one. Note that fields are replaced as a whole: if you write `"physics"`, the whole physics is yours, not only the parts you wrote.

**Example — Diamond glint for your item:**
```json
{
	"copy_visual_from": "glint/diamond_glint0",
	"holders": [
		{
			"item": "mymod:ruby",
			"spawn_area": "block.png",
			"spawn_count": [0, 4],
			"spawn_frequency": [10, 40],
			"speed_coefficient": 0.1
		}
	]
}
```
The config looks exactly like the diamond glint, but spawns on your item.

---

### `holders`

> Type: `Array of Objects` | Example: See below | Default Value: `[]`

List of items that spawn the particle. Each holder defines on which item, where and how often particles appear. At least one holder is required for particles to spawn.

---

#### Holder Fields:

##### `name`

> Type: `String` | Example: `"Water Bucket Drip"` | Default Value: `UnknownParticle@123456`

Optional name for the holder, used in logs and debug.

##### `item`

> Type: `String` | Example: `"minecraft:water_bucket"` or `"#minecraft:buckets"` or `"*"` | Required

Which items spawn the particle:
- Item ID: `"minecraft:water_bucket"` — only this item.
- Tag: `"#c:buckets"` — all items in this tag (use the `#` prefix).
- Any item: `"*"` — every item that matches `nbt_conditions`. Without NBT conditions such a holder is ignored, otherwise it would spawn particles on every item in the game.

##### `spawn_area`

> Type: `String` or `Object` | Example: `"water_bucket_drip.png"` | Default Value: `"standard"`

Where on the item particles spawn.

- **Mask** — name of a PNG file in the `inventory_particles/spawn_areas/` folder (`.png` can be omitted). Particles spawn centered on random non-transparent pixels of the mask. The mask is stretched over the 16×16 slot, so it can be 16×16 or bigger for more precision.
- - `"water_bucket_drip.png"` — `assets/inventory_particles/inventory_particles/spawn_areas/water_bucket_drip.png`.
- - `"mypack:my_area.png"` — `assets/mypack/inventory_particles/spawn_areas/my_area.png`.
- **`"#dynamic"`** — any visible pixel of the item, taken from how the item is currently rendered. Works for any item without drawing a mask.
- **`"#auto"`** — only for auto particles, see "Creating Auto Particles". In regular configs its `fallback` is used.
- **`"standard"`** — the top-left corner of the slot, without random offset.

**Example — With fallback:**
```json
"spawn_area": {
	"area": "#auto",
	"fallback": "#dynamic"
}
```
`fallback` is used when `area` has no pixels for this item (for example, the mask file is empty or `#auto` is used in a regular config). It can be any spawn area, also another object with its own `fallback`.

##### `spawn_count`

> Type: `Array of Integers` | Example: `[1, 2]` | Default Value: `[0, 0]`

How many particles spawn at once: `[min, max]`, a random number each time.

- `[0, 0]` — no particles spawn (default, likely unintended).
- `[0, 2]` — 0 to 2 particles, sometimes none (used by most mod configs).
- `[1, 2]` — always at least one particle.

##### `spawn_frequency`

> Type: `Array of Integers` | Example: `[20, 80]` | Default Value: `[0, 0]`

Ticks between spawns: `[min, max]`. A random interval is chosen after every spawn (20 ticks = 1 second).

- `[10, 40]` — spawns every 0.5–2 seconds (most mod configs).
- `[20, 80]` — spawns every 1–4 seconds (drips).
- `[1, 4]` — almost every tick (redstone dust).

##### `speed_coefficient`

> Type: `Double` | Example: `0.2` | Default Value: `0.0`

Extra particles while you **carry the item with the cursor** and move it. Every tick:
```
spawn_count = random(spawn_count) * speed_coefficient * sqrt(cursor_speed)
```
- `0.0` — no extra particles from moving the cursor.
- `0.1` – `0.4` — what most mod configs use.

Particles still spawn by `spawn_frequency` in slots and on the cursor, this only adds more when you move.

##### `color`

> Type: `String`, `Array` or `Object` | Example: `"#FFFF0000"` | Default Value: `"standard"`

Tints the particle texture. Options:

**Example — No tint (default):**
```json
"color": "standard"
```
`""` works the same way.

**Example — Static color (`#RRGGBB` or `#AARRGGBB`):**
```json
"color": "#FFFF0000"
```
This colors the particle red. `"#DDFF0000"` makes it a little transparent, `"#FF0000"` is the same as `"#FFFF0000"`.

**Example — From item data (from `vanilla/potion/potion`):**
```json
"color": "nbt"
```
Takes the color from the item itself:
- potions, splash and lingering potions, tipped arrows — the potion color;
- dyed items (leather armor and others) — the dye color;
- firework stars and rockets — the firework colors;
- crossbows — the color of the loaded potion arrow or firework.

If the item has several colors, they are blended into one. If it has none, the particle is white.

**Example — One of the item colors (from `vanilla/spark/firework`):**
```json
"color": "nbt_list"
```
Same as `"nbt"`, but every particle takes **one random** color from the item instead of blending them. A firework with red and blue stars gives red and blue sparks.

**Example — Random color from a list:**
```json
"color": ["#FFFF0000", "#FF00FF00", "#FF0000FF"]
```
Every particle picks one random color from the list.

**Example — Advanced color modes (gradients, animations):**
```json
"color": {
	"mode": "gradient",
	"values": ["#00FFFFFF", "#FFFFFFFF", "#FFFFFFFF", "#FFFFFFFF", "#FFFFFFFF", "#00FFFFFF"],
	"speed": 20
}
```
- `values` — colors, can also contain `"nbt"` and `"nbt_list"` (`"nbt_list"` adds all item colors).
- `speed` — duration in ticks, its meaning depends on the mode.

Available modes:
- `"random_static"` (default): Picks a random color once at spawn.
- `"random"`: Picks a new random color every `speed` ticks.
- `"mixed"`: Blends all colors into one.
- `"gradient"`: Goes from the first color to the last one in `speed` ticks, then stays on the last.
- `"gradient_loop"`: Goes through all colors in `speed` ticks, from the last back to the first, and repeats.
- `"gradient_bounce"`: Goes from the first color to the last in `speed` ticks, then back in `speed` ticks, and repeats.
- `"gradient_random_static"`: Picks a random point of the gradient once at spawn. Great for slightly different shades of one color.

**Example — Fade in-out (from `op/op_0`):**

The example above. With `life_time` 20 and `speed` 20 the particle appears from transparent, stays white and disappears again during its life. The first two hex digits are alpha (`00` = transparent, `FF` = opaque).

**Example — Flicker (from `firefly/firefly`):**
```json
"color": {
	"mode": "gradient_loop",
	"values": ["#FFFFFFFF", "#7FFFFFFF"],
	"speed": 40
}
```
The firefly smoothly fades to half transparent and back every 2 seconds.

**Example — Shades (from auto particles `tnt/tnt`):**
```json
"color": {
	"mode": "gradient_random_static",
	"values": ["#C8C08E", "#E8E0AE"],
	"speed": 5
}
```
Every particle gets its own shade between these two colors.

##### `nbt_conditions_match`

> Type: `String` | Example: `"all"` | Default Value: `"any"`

How to combine the conditions in `nbt_conditions`:
- `"any"`: At least one condition must match.
- `"all"`: All conditions must match.
- `"none"`: None of the conditions may match.

##### `nbt_conditions`

> Type: `Array of Objects` | Example: See structure below | Default Value: `[]`

Conditions based on the item data. Allows particles only on items with specific potions, names, enchantments, etc. Each object is a node in the item data tree.

> The editor has an **NBT Conditions Builder**: it shows the real data of any item as a tree, so you can just click the values you need instead of writing nodes by hand.

The item data looks different on different Minecraft versions:
- **1.21 and newer:** `{"id": "...", "count": 1, "components": {"minecraft:potion_contents": {...}, ...}}` — conditions usually start with `"components"`.
- **1.20.1:** `{"id": "...", "Count": 1, "tag": {"Potion": "...", ...}}` — conditions usually start with `"tag"`.

###### NBT Node Fields:
- `this_name`: Name of the key to check (e.g., `"components"`, `"minecraft:potion_contents"`, `"Damage"`). Use `""` for elements inside a list.
- `this_type`: Type of the value: `"object"`, `"list"`, `"string"` or `"int"`. Default: `"object"`.
- `check_value`: Value to compare with, a string or an array of strings (matches if any of them is equal).
- - For `"string"` and `"int"` the value is compared as text, `5` and `"5"` are the same.
- - For `"list"` use `"EMPTY_LIST"` or `"NOT_EMPTY_LIST"`.
- `next`: Nested node or array of nodes, checked inside this value. For a `"list"` they are checked on every element, and it is enough if one element matches.
- `next_match`: How to combine `next` nodes: `"any"` (default), `"all"` or `"none"`.

A node without `check_value` and `next` only checks that the key exists and has the right type.

**Example — Not a water potion (from `vanilla/potion/potion`, 1.21+):**

Combined with `"nbt_conditions_match": "none"`, so the particles spawn on every potion except water, mundane, thick and awkward ones.

```json
"nbt_conditions_match": "none",
"nbt_conditions": [
	{
		"this_name": "components",
		"this_type": "object",
		"next": {
			"this_name": "minecraft:potion_contents",
			"this_type": "object",
			"next": [
				{
					"this_name": "potion",
					"this_type": "string",
					"check_value": "minecraft:water"
				},
				{
					"this_name": "potion",
					"this_type": "string",
					"check_value": "minecraft:mundane"
				},
				{
					"this_name": "potion",
					"this_type": "string",
					"check_value": "minecraft:thick"
				},
				{
					"this_name": "potion",
					"this_type": "string",
					"check_value": "minecraft:awkward"
				}
			]
		}
	}
]
```

The same for **1.20.1**, written shorter: one node with several `check_value` works like several nodes with one value each.
```json
"nbt_conditions_match": "none",
"nbt_conditions": [
	{
		"this_name": "tag",
		"this_type": "object",
		"next": [
			{
				"this_name": "Potion",
				"this_type": "string",
				"check_value": ["minecraft:water", "minecraft:mundane", "minecraft:thick", "minecraft:awkward"]
			}
		]
	}
]
```

**Example — Crossbow loaded with a spectral arrow (from `dust/glowstone_dust`, 1.21+):**

Here we go into a list: `"minecraft:charged_projectiles"` is a list of items, and `""` is any element of it.

```json
"nbt_conditions_match": "any",
"nbt_conditions": [
	{
		"this_name": "components",
		"this_type": "object",
		"next_match": "any",
		"next": {
			"this_name": "minecraft:charged_projectiles",
			"this_type": "list",
			"next_match": "any",
			"next": {
				"this_name": "",
				"this_type": "object",
				"next_match": "any",
				"next": {
					"this_name": "id",
					"this_type": "string",
					"check_value": "minecraft:spectral_arrow"
				}
			}
		}
	}
]
```

**Example — Enchanted items only (1.21+):**

Only enchanted items have the `"minecraft:enchantments"` component, so we just check that it exists. Note that we don't check specific enchantments here.

```json
"nbt_conditions": [
	{
		"this_name": "components",
		"this_type": "object",
		"next": {
			"this_name": "minecraft:enchantments",
			"this_type": "object"
		}
	}
]
```

**Example — Any item with this NBT:**

`"item": "*"` together with NBT conditions spawns particles on every item that matches them:

```json
"holders": [
	{
		"name": "Enchanted Glint",
		"item": "*",
		"spawn_area": "#dynamic",
		"spawn_count": [0, 2],
		"spawn_frequency": [10, 40],
		"speed_coefficient": 0.1,
		"nbt_conditions": [
			{
				"this_name": "components",
				"this_type": "object",
				"next": {
					"this_name": "minecraft:enchantments",
					"this_type": "object"
				}
			}
		]
	}
]
```

#### Example — Holders (from `drip/water_drip` and `firefly/firefly`):

```json
"holders": [
	{
		"item": "minecraft:water_bucket",
		"spawn_area": "water_bucket_drip.png",
		"spawn_count": [1, 2],
		"spawn_frequency": [20, 80],
		"speed_coefficient": 0.3,
		"color": "",
		"nbt_conditions_match": "any",
		"nbt_conditions": []
	},
	{
		"item": "minecraft:firefly_bush",
		"spawn_area": "firefly_bush_firefly.png",
		"spawn_count": [0, 1],
		"spawn_frequency": [5, 20],
		"speed_coefficient": 0.3,
		"color": {
			"mode": "gradient_loop",
			"values": ["#FFFFFFFF", "#7FFFFFFF"],
			"speed": 40
		},
		"nbt_conditions_match": "any",
		"nbt_conditions": []
	}
]
```

---

### `physics`

> Type: `Object` | Example: See structure below | Default Value: No movement (static particles)

Defines how particles move and rotate. Both `base` (movement) and `rotation` subsections are optional.

All speeds are in GUI pixels per tick (an item slot is 16×16 pixels), angles are in degrees. On the screen **Y goes down**: positive `y_speed` moves the particle down, negative moves it up.

#### Speed Fields

`x_speed`, `y_speed`, `angle_speed` and the `speed` of rotations all use the same fields:

- `impulse`: Starting speed, a random value in `[min, max]`. Applied once at spawn.
- `impulse_bidirectional`: If `true`, the starting speed gets a random sign. `[1.0, 3.0]` becomes from `-3.0` to `-1.0` or from `1.0` to `3.0`. Default: `true`.
- `acceleration`: Added to the speed every tick.
- `acceleration_bidirectional`: If `true`, the acceleration gets a random sign once at spawn, so some particles accelerate the other way. Default: `true`.
- `max_acceleration`: `[min, max]` limits that acceleration can't push the speed beyond. With `acceleration: 0.3` and `[-100.0, 100.0]` the speed grows up to `100.0`. A single number `100.0` is the same as `[-100.0, 100.0]`.
- `max`: `[min, max]` hard limits for the speed, applied every tick after everything else. Default: no limit.
- `braking`: Moves the speed towards zero by this amount every tick, until it stops. `0.05` takes away `0.05` px/tick every tick (not percents).
- `turbulence`: A random value in `[min, max]` added to the speed every tick, like wind.
- `cursor_impulse_inherit_coefficient`: How much of the cursor speed the particle takes at spawn, when it spawns from an item carried by the cursor. `1.0` = the particle flies with the cursor, `0.0` = ignores it. Used only by `x_speed` and `y_speed`. Default: `0.0`.

> Since `impulse_bidirectional`, `acceleration_bidirectional` are `true` by default, write `false` explicitly when you need one direction, like the mod configs do.

#### `base`

Movement of the particle.

##### `x_speed`

> Type: `Object` | Controls horizontal movement, positive = right.

**Example — Slowing down (from `drip/water_drip`):**
```json
"x_speed": {
	"impulse": [0.0, 0.0],
	"impulse_bidirectional": false,
	"acceleration": 0.0,
	"acceleration_bidirectional": false,
	"max_acceleration": [-100.0, 100.0],
	"braking": 0.05,
	"turbulence": [0.0, 0.0],
	"cursor_impulse_inherit_coefficient": 1.0
}
```
The drop doesn't move by itself, but takes the cursor speed when you carry the bucket, and quickly stops by `braking`.

**Example — Scattering (from `piece/food/apple_piece`):**
```json
"x_speed": {
	"impulse": [-1.0, 1.0],
	"impulse_bidirectional": false,
	"acceleration": 0.0,
	"acceleration_bidirectional": false,
	"max_acceleration": [-100.0, 100.0],
	"braking": 0.01,
	"turbulence": [0.0, 0.0],
	"cursor_impulse_inherit_coefficient": 1.0
}
```
Pieces fly left or right with a random speed up to 1 px/tick and slowly lose it.

##### `y_speed`

> Type: `Object` | Controls vertical movement, positive = down. Same fields as `x_speed`.

**Example — Dripping (from `drip/water_drip`):**
```json
"y_speed": {
	"impulse": [0.0, 0.0],
	"impulse_bidirectional": false,
	"acceleration": 0.3,
	"acceleration_bidirectional": false,
	"max_acceleration": [-100.0, 100.0],
	"braking": 0.0,
	"turbulence": [-0.1, 0.1],
	"cursor_impulse_inherit_coefficient": 1.0
}
```
Gravity: the drop falls faster every tick, a small turbulence makes it less straight.

**Example — Jump and fall (from `piece/food/apple_piece`):**
```json
"y_speed": {
	"impulse": [-0.25, 0.0],
	"impulse_bidirectional": false,
	"acceleration": 0.4,
	"acceleration_bidirectional": false,
	"max_acceleration": [-100.0, 100.0],
	"braking": 0.0,
	"turbulence": [-0.1, 0.1],
	"cursor_impulse_inherit_coefficient": 1.0
}
```
Pieces jump up a little (negative impulse) and fall down by gravity.

##### `angle_speed`

> Type: `Object` | Moves the particle in the direction it is facing. Same fields as `x_speed`, except `cursor_impulse_inherit_coefficient`.

The direction is the particle angle (`rotation.particle`): `0` = up, `90` = right, `180` = down, `270` = left. The speed is added to `x_speed` and `y_speed`, so they still work together with it.

**Example — Flying in a random direction (from `firefly/firefly`):**
```json
"angle_speed": {
	"impulse": [1.0, 1.5],
	"impulse_bidirectional": false,
	"acceleration": 0.0,
	"acceleration_bidirectional": false,
	"max_acceleration": [-100.0, 100.0],
	"braking": 0.0,
	"turbulence": [0.0, 0.0]
}
```
Together with `rotation.particle.spawn_angle` `[0.0, 360.0]` every firefly flies away in its own random direction.

#### `rotation`

Rotation of the particle direction and of its texture.

##### `particle`

> Type: `Object` | Rotates the particle direction, used by `angle_speed`. It doesn't rotate the texture, use `texture` for that.

- `spawn_angle`: Starting angle `[min, max]` in degrees.
- `rotate_in_movement_direction`: If `true`, the particle always faces the direction it moves, `speed` is not used then.
- `speed`: Rotation speed in degrees per tick, uses the speed fields.

**Example — Random direction (from `firefly/firefly`):**
```json
"particle": {
	"spawn_angle": [0.0, 360.0],
	"rotate_in_movement_direction": false,
	"speed": {
		"impulse": [0.0, 0.0],
		"impulse_bidirectional": false,
		"acceleration": 0.0,
		"acceleration_bidirectional": false,
		"max_acceleration": 0.0,
		"braking": 0.0,
		"turbulence": [0.0, 0.0]
	}
}
```
The particle gets a random direction at spawn and keeps it.

##### `texture`

> Type: `Object` | Rotates the texture you see, without changing the movement direction. Same fields as `particle`.

**Example — Spinning (from `piece/food/apple_piece`):**
```json
"texture": {
	"spawn_angle": [0.0, 360.0],
	"rotate_in_movement_direction": false,
	"speed": {
		"impulse": [1.0, 3.0],
		"impulse_bidirectional": true,
		"acceleration": 0.0,
		"acceleration_bidirectional": false,
		"max_acceleration": 0.0,
		"braking": 0.0,
		"turbulence": [0.0, 0.0]
	}
}
```
The texture starts at a random angle and spins 1–3 degrees per tick, clockwise or counterclockwise.

**Example — Facing the movement (from `redstone/redstone`):**
```json
"texture": {
	"spawn_angle": [0.0, 0.0],
	"rotate_in_movement_direction": true,
	"speed": {
		"impulse": [0.0, 0.0],
		"impulse_bidirectional": false,
		"acceleration": 0.0,
		"acceleration_bidirectional": false,
		"max_acceleration": 0.0,
		"braking": 0.0,
		"turbulence": [0.0, 0.0]
	}
}
```
Redstone sparks fly out by `angle_speed` and their textures always look where they fly.

> `"max_acceleration": 0.0` in rotations means acceleration can't change the rotation speed. It's fine while `acceleration` is `0.0`, but if you want a rotation to speed up, set it to something like `20.0`.

#### Example — Physics (from `piece/food/apple_piece`):

```json
"physics": {
	"base": {
		"x_speed": {
			"impulse": [-1.0, 1.0],
			"impulse_bidirectional": false,
			"acceleration": 0.0,
			"acceleration_bidirectional": false,
			"max_acceleration": [-100.0, 100.0],
			"braking": 0.01,
			"turbulence": [0.0, 0.0],
			"cursor_impulse_inherit_coefficient": 1.0
		},
		"y_speed": {
			"impulse": [-0.25, 0.0],
			"impulse_bidirectional": false,
			"acceleration": 0.4,
			"acceleration_bidirectional": false,
			"max_acceleration": [-100.0, 100.0],
			"braking": 0.0,
			"turbulence": [-0.1, 0.1],
			"cursor_impulse_inherit_coefficient": 1.0
		},
		"angle_speed": {
			"impulse": [0.0, 0.0],
			"impulse_bidirectional": false,
			"acceleration": 0.0,
			"acceleration_bidirectional": false,
			"max_acceleration": [-100.0, 100.0],
			"braking": 0.0,
			"turbulence": [0.0, 0.0]
		}
	},
	"rotation": {
		"particle": {
			"spawn_angle": [0.0, 0.0],
			"rotate_in_movement_direction": false,
			"speed": {
				"impulse": [0.0, 0.0],
				"impulse_bidirectional": false,
				"acceleration": 0.0,
				"acceleration_bidirectional": false,
				"max_acceleration": 0.0,
				"braking": 0.0,
				"turbulence": [0.0, 0.0]
			}
		},
		"texture": {
			"spawn_angle": [0.0, 360.0],
			"rotate_in_movement_direction": false,
			"speed": {
				"impulse": [1.0, 3.0],
				"impulse_bidirectional": true,
				"acceleration": 0.0,
				"acceleration_bidirectional": false,
				"max_acceleration": 0.0,
				"braking": 0.0,
				"turbulence": [0.0, 0.0]
			}
		}
	}
}
```
Result: Food pieces jump out to the sides, fall down by gravity and spin while falling.

---

## Tips and Best Practices

### Testing Particles In-Game
1. Use the in-game editor: it shows a live preview of your particle on any item, and **Apply in game** reloads the resources for you.
2. Without the editor: put your config into `assets/<namespace>/inventory_particles/particles/`, textures into `assets/<namespace>/textures/inventory_particles/particles/` and masks into `assets/<namespace>/inventory_particles/spawn_areas/`, then press F3+T.
3. Put the item into your inventory to see the particles.
4. If nothing appears, check `latest.log`: the mod writes there which config failed to load and why (missing `copy_visual_from` target, `.json5` files, holders with `"*"` and no NBT conditions, etc).

### Start From A Mod Config
Instead of writing everything from zero, take the closest mod config (drips, pieces, glints, leaves...) with `copy_visual_from` and write only the `holders` and the fields you want to change.

### Auto Particles
Want particles for modded items without writing a config for every item? See **Creating Auto Particles** (`wiki-auto-particles.md`).
