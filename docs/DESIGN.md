# The ultimate Minecraft seasons mod: design log

Dec 19, 2026 · @Lowell Keohler

## Project brief

**Almanac** (working title) aims to be the most in-depth seasons mod for Minecraft: the most features, the most dynamic world, and still fast. This doc holds everything decided so far, and the last sections tell Claude Code how to build it.

**Hard requirements**

1. **Standalone.** No required dependencies besides Fabric Loader and Fabric API. No features that depend on other mods.
2. **Fully optimized.** No lag spikes on season change, nothing ticking in unloaded chunks, and every heavy system budgeted and toggleable.
3. **Works with the main Fabric optimization mods:** Sodium, Lithium, ScalableLux, C2ME, FerriteCore, ModernFix and Iris. Tested with whichever of them have a build for the target version. (As of 19 Dec 2026, Sodium, Lithium, Iris, C2ME, ScalableLux and FerriteCore all have 26.3 builds, pinned for testing in `tools/compat-mods.txt`; ModernFix has none. Recheck before each release.)
4. **Vanilla-first art.** Reuse vanilla blocks, mobs, particles and sounds. New art is limited to what Claude can make: simple 16×16 pixel textures and plain JSON models. No custom creature models, animations or original sounds.
5. **Fabric, Minecraft 26.3** to start (see *Build target*). Same version as the server it’ll run on.
6. **Configurable from cozy to brutal.** Every system can be turned off, with presets from visuals-only to full hardcore survival.

**What it should feel like**

- Seasons change the whole world, not just grass colour: weather, snow, ice, plants, animals, villagers and survival all react.
- Driven by one climate engine, so everything stays consistent and believable.
- Every season has a reason to go outside, and no two years play the same.

## TL;DR

The big idea: existing mods flip a season *label* and hang effects off it. This mod (working title **Almanac**) runs one live **climate engine** instead. Every spot in the world gets a temperature, moisture and daylight value. Everything else reads those numbers: snow, crops, animals, mobs, villagers, the player’s body.

That one choice is what makes it feel real. Late autumn in a valley can freeze while a jungle never does. A cold snap can kill your wheat in “spring.” A south-facing slope melts first. Seasons stop being four presets and become weather with momentum.

**Top ideas that no current mod combines:**

- **Seasonal lag and variance.** The coldest days come after the shortest day, and every year rolls its own early frost, late thaw or drought.
- **Real climate zones.** Temperate, tropical wet/dry, monsoon, polar day/night, arid and highland each run their own calendar.
- **Physical snow and ice that build up.** Depth that stacks over a winter, melt runoff, spring floods, lake ice you can walk on (and fall through).
- **Living ecology with vanilla animals.** Breeding seasons, migration, dormancy, salmon runs and plants that flower, fruit and drop leaves on their own timers.
- **Prep as gameplay.** Food spoilage, root cellars, insulation, greenhouses and a farmer’s almanac that rewards planning.
- **Seasonal elite mobs, festivals and villager life.** Each season has its own threat, its own celebration and its own economy.
- **Vanilla-first art.** Built almost entirely from vanilla blocks, mobs, particles and sounds, so it needs only a handful of simple textures and no custom 3D models.
- **Performance first.** Lazy catch-up for unloaded chunks, budgeted block changes, and tested alongside Sodium, Lithium, C2ME and the other main Fabric optimization mods.

## Review decisions (Dec 2026)

A technical review of this design found features that fight vanilla or cost too much as first written. The decisions below replace the older text, and the affected sections have been updated to match. Each item says what changes and why.

**Weather and world**

1. **Almanac is the authority on weather.** It rolls a daily schedule from the seed, the region and the year’s personality (which also gives forecasts), applies it to vanilla’s weather, and logs a few bytes per day of what actually happened, including `/weather` overrides and sleep. Chunk catch-up reads that log. *Why:* vanilla weather is random and can be overridden, so a purely recomputed history would disagree with what players saw.
2. **Weather stays global per dimension until a late phase.** Regional fronts are optional and late: the rain where you stand can depend on your region (per-player rain level plus a server-side `isRainingAt` override), but storms visible on the horizon are out of scope. *Why:* vanilla has one weather state per dimension, and the client draws rain all around the player.
3. **Rain vs snow needs a mixin on biome temperature.** Keep it very cheap (a precomputed offset per climate zone plus altitude), return the base climate during world generation (`WorldGenRegion`), and turn off vanilla’s own snow and ice placement while Almanac’s snow system is on. *Why:* that method is hot, runs on worldgen threads, and also drives vanilla snow and ice formation. *(Built in task 5 by wrapping the three places that ask a biome what falls on it, rather than the temperature method itself, so world generation never runs Almanac's code at all. See “Weather authority” under the climate engine.)*
4. **No real floods or river lowering by default.** Spring brings mud banks; drought brings dry grass, dry farmland and fire risk. Raising river water is a late, Hardcore-only option. *Why:* placing or removing water sources at scale washes away torches, crops and redstone, and rivers connected to the ocean refill as flowing water.
5. **Powder snow only in a few drift spots, capped, and only in harsher presets.** Temperate snow stays at a few layers. *Why:* animals freeze in powder snow, so drifts everywhere would wipe out wildlife.
6. **Snow builds up only on natural surfaces** listed in a tag (`#almanac:snow_accumulates_on`), and water freezing follows vanilla’s rule that block light of 10 or more stops it, so a torch protects a farm. *Why:* vanilla doesn’t record which blocks players placed.
7. **Thin ice is Almanac’s own block** (`almanac:thin_ice`, 4 crack stages) whose model reuses vanilla frosted-ice textures. No mixin into frosted ice. *Why:* changing frosted ice would also change Frost Walker, and a separate block is the single place to swap in 26.4’s brittle ice.
8. **Seasonal tints change at most about once a day.** No hourly morning-frost tint. *Why:* every tint change means re-meshing chunks.
9. **Brand-new chunks get their starting snow at generation** through a world-generation feature that writes only to the chunk being generated (verify this is safe with C2ME). *Why:* catch-up through the budgeted queue falls behind when chunks load fast (elytra flight), so snow would pop in.
10. **Day length comes from the overworld clock’s rate:** slower during summer days and faster at night, so the day stays 24,000 clock ticks while light and gameplay agree. Latitude effects in planet mode are visual-only and mild, and planet mode defaults to off. *Why:* shifting only the drawn sun makes zombies burn at what looks like dusk.

**Farming and animals**

11. **Crop growth scales vanilla’s random growth chance by temperature.** Over time this averages out like growing degree days, with no per-block state. Winter wheat and cold-spell seeds need planting dates and are deferred. *Why:* true degree-day sums need stored state for every crop block.
12. **Migration shows through bird flocks, a capped spring baby boom near players, and scarce winter spawns**, not through land-animal spawn weights alone. *Why:* wild animals never despawn and passive spawning during play is rare, so reweighting spawns changes almost nothing visible.
13. **Anything that would need leaves to tick (autumn apples, leaf litter) uses the near-player sampler.** *Why:* natural leaves don’t random tick, and making them tick is very expensive.
14. **Climate-based animal variants use a registered temperature spawn-condition type** referenced from the variant JSONs.

**Survival**

15. **Cold uses vanilla’s frost overlay for the look, but Almanac’s own damage.** *Why:* vanilla appears to treat any single leather armor piece as full freeze immunity (verify in the source).
16. **Spoilage: when stacks merge, the older date wins, and freshness is recalculated whenever a container is opened.** Spoilage stays opt-in and late. *Why:* items of different ages don’t stack, and a check done only when viewed can’t know where the item was stored in the meantime.
17. **Heat sources come from a once-a-second scan of a small radius around each player**, skipping chunk sections whose palette has no heat blocks. Room detection uses a cache with a timeout. *Why:* no hook catches every block change (pistons, explosions, fire).

**Other**

18. **The calendar uses Almanac’s own day counter, never world time.** One day passes per overworld day rollover, and sleeping through the night counts as one day.
19. **Iris shader values are not planned** unless approved, since they mean an optional dependency. **Mod Menu integration was approved (Dec 2026)** as an optional, compile-only dependency: a config button in Mod Menu's list, alongside the Options-screen button.
20. **Every player needs the mod installed.** Custom blocks and items mean vanilla clients can’t join.

**Ideas adopted from the review** (verify each in the game source before building):

- Register Almanac’s values (temperature, season progress, snow) as environment attributes if that registry is open to mods, so loot tables, timelines and datapacks can read them.
- Add the year timeline to the overworld’s timeline tag instead of overriding the overworld dimension type (the `timelines` field accepts a tag).
- Festivals set `villager_activity` to the meet activity, so villagers gather at the bell with no custom AI.
- The Almanac item writes `written_book_content` on the server and opens the vanilla book, so it needs no custom screen.
- Vanilla leaves (since 1.21.5) appear to drop particles tinted by foliage colour, so autumn colours may carry over to them for free.
- Fabric client gametests can take screenshots for visual checks.

## How seasons work in real life

Seasons come from Earth’s tilt, not its distance from the sun. Everything a mod should simulate falls out of a handful of real mechanisms.

**1. Daylight drives it, temperature follows late.** The longest day is the solstice, but the hottest weeks come a month or more after it, because land and especially water take time to heat up and cool down ([Seasonal lag](https://en.wikipedia.org/wiki/Seasonal_lag), [EarthSky](https://earthsky.org/earth/why-isnt-the-longest-day-of-the-year-the-hottest-day)). The same thing happens daily: the hottest hour is mid-afternoon and the coldest is just before dawn. Places near big water lag the most. San Francisco’s hottest day in 2024 came in early October ([IFLScience](https://www.iflscience.com/why-isnt-the-coldest-day-of-the-year-on-the-winter-solstice-explaining-the-oddity-of-seasonal-lag-77318)).

- *Mod takeaway:* run two curves, a daylight curve and a temperature curve that trails it. Coastal and ocean biomes lag more; deserts lag less but swing hard between day and night.

**2. Latitude sets how strong the swing is.** Near the equator, temperature barely changes all year. Toward the poles, the swing gets huge and day length goes extreme, up to midnight sun and polar night.

**3. The tropics have wet and dry seasons, not four.** Tropical climates usually have just two seasons, and the yearly temperature range is small ([Tropical climate](https://en.wikipedia.org/wiki/Tropical_climate)). A monsoon is a seasonal flip in wind direction that swaps a dry season for a wet one ([Met Office](https://www.metoffice.gov.uk/blog/2025/met-office-explains-what-are-monsoons)). The rain band near the equator swings north and south over the year, so wet and dry seasons move with it ([UCAR](https://scied.ucar.edu/docs/about-monsoons)).

**4. Altitude and terrain make microclimates.** Higher is colder. Valleys trap cold air on still nights (frost hollows). Slopes facing the sun warm faster. Forests block wind and keep snow longer. Cities and big rock masses hold heat.

**5. Year-to-year variation is the norm.** No two winters match. Real years get early frosts, late thaws, heat waves, droughts, wet springs and El Niño/La Niña swings that shift monsoon timing ([Bureau of Meteorology](https://www.bom.gov.au/video/ask-the-bureau-what-is-the-monsoon)).

**6. Phenology: life runs on the calendar.** Phenology is the timing of seasonal life events: leaves unfolding, flowering, fruiting, leaf colour and fall, bird migration, frogs calling and butterflies emerging ([IPCC AR4](https://archive.ipcc.ch/publications_and_data/ar4/wg2/en/ch1s1-3-5-1.html)). Different living things use different cues. Migrating birds mostly go by day length, while the conditions they arrive to depend on that year’s weather, so they can show up early or late relative to spring ([Mayor et al. 2017](https://doaj.org/article/8034a32b52b84011839d876f08a76539)). Hibernators often wake when snow melts but bed down based on day length ([NSF PAR](https://par.nsf.gov/servlets/purl/10423319)). Mule deer “surf the green wave,” following new plant growth uphill as spring moves up the mountains ([USGS](https://usgs.gov/news/science-snippet/early-deer-and-late-ones-get-herbs)).

- *Mod takeaway:* give each plant and animal a cue (day length, temperature, snowmelt, rain) instead of a hard date. Then a weird year produces weird but believable behavior on its own.

**7. Water changes state, and that’s a big deal.** Lakes freeze from the top down and ice thickens over weeks. Snowpack builds all winter and releases as spring floods. Ground freezes and thaws, making mud season. Summer drought shrinks rivers and dries out fuel for wildfires.

**8. Traditional calendars split the year finer.** The Chinese system has 24 solar terms, each about 15 days, named for things like “Insects Awaken” and “Grain Rain.” Farmers’ almanacs track frost dates and planting windows the same way.

## What makes seasons fun and challenging in games

The best seasonal games make the calendar a *planning problem*: you can see the hard season coming, and what you do in the easy season decides whether you thrive.

| Game | What it does with seasons | Lesson for the mod |
| --- | --- | --- |
| [Don’t Starve Together](https://dontstarve.wiki.gg/wiki/Seasons/DST) | Two mild seasons (spring, autumn) alternate with two harsh ones. Winter means freezing and scarce food; summer means overheating and wildfires. Each season has its own boss. | Rhythm of calm prep, then pressure. A signature threat per season makes each one memorable. |
| [Stardew Valley](https://stardewvalleywiki.com/Season) | Crops, forage and fish are season-locked, shop stock rotates, and crops still standing wither when the season flips. Each season has festivals. | Hard deadlines create planning. Festivals give the calendar something to look forward to, not just dread. |
| [Vintage Story](https://wiki.vintagestory.at/Food_preservation/en) | Food spoils faster in warm climates. A sealed cellar holds near 5°C to slow rot. Winter means stockpiling, body temperature and protecting livestock ([winter guide](https://www.akliz.net/blog/posts/vintage-story-winter-survival-guide)). | Spoilage plus storage is what makes “stock up for winter” a real goal. Building choices (stone vs wood cellar) matter. |
| Story of Seasons / Harvest Moon | Calendar of birthdays, festivals and seasonal events. | Social and town life give seasons emotional weight. |
| RimWorld | Growing season length depends on map location; cold snaps and heat waves arrive as random events. | Random weather events on top of a predictable cycle keep it from getting stale. |

**Design rules pulled from all of that:**

1. **Telegraph, then punish.** Players should see winter coming (shorter days, colour change, frost warnings) so losses feel like their fault, not random.
2. **Mild seasons are for prep, harsh seasons are the test.** Don’t make every season hard. Contrast is what makes winter scary and spring a relief.
3. **Give every season something good.** Winter should have unique loot, ice paths, fur, festivals. Otherwise players just skip it with beds.
4. **Interlock systems.** The fun is in chains: drought → low rivers → waterwheels stall → crops need irrigation → wildfire risk.
5. **Variation beats realism alone.** A fixed cycle gets solved by year two. Variable years, events and rare phenomena keep it fresh.
6. **Respect player time.** No grind for its own sake. Automation (redstone sensors, greenhouses, cellars) should be the reward for engaging.
7. **Let people tune the pain.** Some players want pretty leaves; others want brutal, realistic survival. Difficulty presets are a feature.

## Design pillars

Six rules every feature has to pass. If an idea breaks one, it gets cut or made optional.

1. **One climate, many consumers.** A single engine computes temperature, moisture, wind and daylight per position. Snow, crops, mobs, the player and villagers all read it. No system checks “is it winter?” directly.
2. **Gradual, never instant.** Nothing flips overnight. Colours blend, snow builds layer by layer, ice thickens, animals drift away over days.
3. **Readable.** Every effect has a visible tell: frost on leaves before a freeze, cracking sounds on thin ice, birds gathering before migration, an almanac that explains why your crop died.
4. **Every season has a reason to go outside.** Unique resources, mobs, events and festivals in each one, including the harsh ones.
5. **Scales from cozy to brutal.** Presets from Scenery (visuals only) to Hardcore (full survival), with every system individually toggleable.
6. **Cheap on the server.** Heavy math is cached per chunk or region, visuals stay client-side, and unloaded areas catch up lazily when they load.

## Art and assets

Almost everything runs on vanilla blocks, mobs, particles and sounds. New art is limited to about three small textures, and Claude can make those.

Two tricks keep the art load near zero:

- **Tinting in code.** Grass, leaves, water and sky colours change through colour providers, so seasonal colours need no new textures.
- **New models can point at vanilla textures.** A block model file can reuse any vanilla texture by name. An icicle can be the pointed-dripstone shape wearing the vanilla ice texture, with zero new art.

| What the mod needs | Vanilla stand-in | New art? |
| --- | --- | --- |
| Deep snow | Snow layers → snow block → powder snow (you sink, you freeze) | None |
| Thin, cracking lake ice | Frosted ice and its 4 crack stages → ice → packed ice | None |
| Spring mud and floods | Mud block, water | None |
| Autumn leaf fall | Leaf litter | None |
| Drought | Short and tall dry grass | None |
| Summer fireflies | Firefly bush particles | None |
| Spring blooms | Wildflowers, pink petals, flowering azalea | None |
| Animals that fit the climate | Cold and warm cow, pig and chicken variants; white foxes and rabbits; wolf variants | None |
| Dormant animals | Fox sleeping pose, armadillo curl-up, bats roosting, bees staying in hives | None |
| Seasonal elite mobs | Vanilla mobs scaled up with the scale attribute, plus gear and particles | None |
| Winter clothing | Dyeable leather armor, with insulation values on all armor | None |
| Villagers in winter | Swap to the snowy villager outfit | None |
| Icicles | Dripstone shape + vanilla ice texture | None |
| Weather Station block | One block for temperature, rain, snow depth and forecast | 1 block texture |
| Almanac | Opens in the vanilla book screen | 1 item texture |
| Migrating bird flocks | Small V-shaped particle overhead | 1 tiny particle sprite |
| Soundscapes | Vanilla sounds re-pitched and layered (frogs, bees, dry grass, wolf howls, cracking glass for ice) | None |

**What Claude can and can’t do here:** write every model, blockstate and data file, and draw the three textures as clean, simple 16×16 pixel art with code. They’ll look tidy but basic, so you can swap in better art later. Custom creature models, animations and original sounds are out, which is why every one of those ideas got a vanilla replacement above. Vanilla’s own texture and sound files can’t be copied into the mod, only referenced by name, which is exactly how the table above works.

## Using the newest vanilla systems

The biggest win: since 1.21.11, the game itself has a data-driven system for sky, fog, sounds and several gameplay rules (**environment attributes**), plus **timelines** and **world clocks** that change them over time. Driving those instead of hand-rolled rendering makes the mod smoother, cheaper, and safe on Sodium, Iris and Vulkan.

### Environment attributes, timelines and world clocks

- **What they are.** Biomes and dimensions can set attributes like `visual/fog_color` and `gameplay/water_evaporates` ([Minecraft.net](https://www.minecraft.net/pt-br/article/minecraft-java-edition-1-21-11)). Timelines change an attribute over time with keyframes and easing ([Minecraft.net](https://www.minecraft.net/es-mx/article/minecraft-java-edition-1-21-11)). Values blend smoothly using the biomes within 8 blocks of the camera ([Minecraft.net](https://www.minecraft.net/ru-ru/article/minecraft-java-edition-1-21-11)).
- **World clocks (26.1).** Datapacks can define clocks under `data/<namespace>/world_clock/`, each with its own time that ticks up ([Minecraft.net](https://www.minecraft.net/nb-no/article/minecraft-26-1-snapshot-3)). Timelines can be tied to a specific clock ([Minecraft.net](https://www.minecraft.net/article/minecraft-26-1-snapshot-3)), and `/time of <clock> rate` changes how fast a clock runs without speeding up the game ([Minecraft.net](https://minecraft.net/en-us/article/minecraft-26-1-pre-release-1)).
- **How Almanac uses them:** an `almanac:year` world clock with one-year timelines for the smooth global parts (sky tint, sunrise colour, star brightness, fog). Then a code-side attribute source feeds the climate engine’s per-zone, per-year values on top. The hook for that is the tail of `EnvironmentAttributeSystem.addDynamicLayers`, the same method the year timeline's switch already wraps (see `docs/API_NOTES.md`). *(The clock and the year timeline are built: see “Year timeline” below. The code-side source comes with its first per-zone use: fog, haze and blizzards, or bees and snow golems.)*

| Attribute ([full list](https://wiki.ronlab.site/content/minecraftwiki_en_all_maxi_2025-11/Environment_attribute)) | Seasonal use |
| --- | --- |
| `visual/sky_color`, `fog_color`, `sunrise_sunset_color`, `sky_light_color`, `cloud_color` | Seasonal sky and light: crisp blue winters, hazy summers, golden autumn sunsets |
| `visual/fog_start_distance`, `fog_end_distance` | Autumn morning fog, blizzard whiteouts, heat haze |
| `visual/star_brightness`, `moon_phase`, `moon_angle`, `sun_angle` | Brighter winter stars, harvest moon, low winter sun at high latitudes |
| `visual/ambient_particles` | Spring pollen, autumn leaf dust, winter snow sparkle |
| `audio/ambient_sounds`, `audio/background_music`, `audio/firefly_bush_sounds` | Seasonal soundscapes and music, all from vanilla sounds |
| `gameplay/bees_stay_in_hive` | Bees stay home in winter |
| `gameplay/villager_activity` | Villagers rest indoors during blizzards and festivals |
| `gameplay/snow_golem_melts` | Snow golems survive winter, melt in summer heat |
| `gameplay/can_pillager_patrol_spawn`, `can_start_raid` | Raid campaign season (summer and autumn) |
| `gameplay/surface_slime_spawn_chance` | Slime boom in wet spring swamps |
| `gameplay/turtle_egg_hatch_chance` | Turtles hatch in summer |
| `gameplay/increased_fire_burnout` | Fire dies fast in wet seasons, spreads in drought |
| `gameplay/water_evaporates` | Extreme droughts: water buckets evaporate in the hottest zones |
| `gameplay/bed_rule` | Seasonal sleep rules (long winter nights) |
| `gameplay/monsters_burn` | Weak winter sun stops undead burning on overcast days (optional) |

The attribute list has no grass colour, foliage colour, precipitation or crop growth ([attribute list](https://wiki.ronlab.site/content/minecraftwiki_en_all_maxi_2025-11/Environment_attribute)). Those still need the mod’s own code (colour providers, biome temperature, crop logic).

#### Year timeline (built in Phase 1, task 6)

- **The clock.** `data/almanac/world_clock/year.json` adds an `almanac:year` world clock. It always counts a *standard year* of 4 × 28 days (2,688,000 ticks), whatever the season length, so timelines are written once: with 28-day seasons it runs at game speed, with 56-day seasons at half speed. Its reading is the calendar's date plus the overworld's time of day, scaled to that year.
- **Keeping it in step** (`calendar/YearClock`). Between day rollovers the clock runs by itself at the overworld clock's rate times the season-length scale, so it costs a few field reads a tick. It is reset only when the two part ways: sleeping, `/time`, `/almanac date`, a new season length, or someone moving it with `/time of almanac:year`. It pauses with the overworld clock and while `calendar.advance_seasons` is off (holding the middle of the frozen day), and speeds up with `/almanac fastforward` and, later, longer days (task 7), because it follows whatever rate the overworld clock has. All of this goes through vanilla's clock manager, which saves the clock and sends it to players, so clients need nothing extra. The calendar stays the authority; the clock only mirrors it.
- **The timeline** (`data/almanac/timeline/year.json`, added to `#minecraft:in_overworld`). One keyframe per mid-season, eased with `in_out_sine`, so the year changes smoothly. Every colour track multiplies, so it scales with vanilla's day/night changes instead of fighting them (Almanac's layer comes after vanilla's `day` timeline, and adding light to a night sky would turn it grey):
  - **Stars** ×1.4 in mid winter, ×1.1 in autumn, ×0.8 in summer: clear winter nights are noticeably starrier.
  - **Sunrises and sunsets** a deeper orange in autumn and pinker in winter.
  - **Sky and fog** a crisper, deeper blue in winter; **clouds** greyer in late autumn and winter.
  - **Sunlight** slightly warm in summer, golden in autumn, cool in winter.
  - **Firefly bushes** sing only from late spring to early autumn (an `and` on vanilla's night-time `or`). Their particles still show all year; Phase 3's ecology work can quiet them.
  - Datapacks can replace `almanac:year` or add their own timelines on the `almanac:year` clock.
- **Switching it off** (`visuals.year_timeline`, on in every preset). Fabric's resource conditions don't apply to tags in 26.3, so instead `EnvironmentAttributeSystemMixin` adds every timeline on the year clock through a switch: while the server doesn't keep the clock in step (the feature off), those layers pass vanilla's values through. The switch is part of the synced climate settings, so turning it off restores vanilla's sky on the server and every client at once, without a restart.
- **What stays global.** Timelines apply to the whole overworld, so the year timeline only holds changes that suit every climate. Per-zone looks (no winter crispness in a jungle, autumn fog in wet valleys, blizzard whiteouts) need the code-side attribute source.
- **Checking it:** `/time of almanac:year query almanac:year` shows the clock's place in the year (`/almanac date` shows the date it mirrors).

### What each update added, and how Almanac uses it

| Update | Useful additions | How Almanac uses them |
| --- | --- | --- |
| 1.21.5 Spring to Life | Leaf litter, dry grass, wildflowers, firefly bushes, cold and warm cow/pig/chicken variants | Autumn leaf fall, drought, spring blooms, summer fireflies, climate-based animal variants |
| 1.21.6–1.21.9 | Copper weathering, shelves | Copper oxidizes faster in wet seasons; shelves for cellar storage |
| 1.21.11 | Environment attributes, timelines | The whole seasonal sky, fog, sound and gameplay-rule layer (above) |
| 26.1 Tiny Takeover | World clocks, time markers, `environment_attribute` number provider ([Minecraft.net](https://www.minecraft.net/article/minecraft-26-1-pre-release-1)), crop support tags, bone-meal feature tag ([Minecraft.net](https://www.minecraft.net/pt-pt/article/minecraft-26-1-pre-release-1)), new baby mob models, no obfuscation | The `almanac:year` clock; loot tables that change with the season through the number provider; frozen soil through support tags; seasonal bone-meal results; spring baby booms look great |
| 26.2 Chaos Cubed | Sulfur caves and geysers ([Minecraft feedback](https://feedback.minecraft.net/hc/en-us/articles/46690753273997-Minecraft-Java-Edition-26-2)), Vulkan option | Sulfur caves are warm all year (a winter refuge); geysers count as heat sources. Vulkan means no direct OpenGL |
| 26.3 Wilderness Bound | Dappled Forest with red, orange and yellow Poplar leaves and colour-matched falling-leaf particles; cold animal variants there ([Minecraft.net](https://minecraft.net/en-us/article/minecraft-26-3-snapshot-1)); Shelf Mushrooms; Red Shrub; wool stairs and slabs; cushions; straw beds; abandoned camps; `block_transformer` and `compostable` components ([BisectHosting](https://www.bisecthosting.com/es-es/blog/minecraft-26-3-release-date-patch-notes-more)) | Poplar falling-leaf particles reused for autumn on every deciduous tree; Shelf Mushrooms as autumn forage; Dappled Forest as an always-autumn climate zone; straw beds and wool blocks as insulation; frozen ground via block transformers; leaf litter compostable |
| 26.4 Deep Freeze (port later) | Ice Caves, icicles, brittle ice, Freezing effect, Frostbite zombies ([eXputer](https://exputer.com/news/games/minecraft-deep-freeze-update-december-8/)) | Replace our icicles, thin ice and cold debuff with vanilla ones; Frostbite zombies join the winter horde |

## Feature brainstorm by system

Every idea here is built from vanilla assets plus code. Items marked **(new art)** use one of the three small textures listed above.

### Calendar and time

- Year of 4 seasons × early/mid/late, with an optional 24-term mode and configurable length (default 24–32 days per season).
- The calendar keeps two counts: the date, and elapsed days (one per day rollover, never changed by setting the date), which the weather plan and log use.
- Day length changes with season, by varying the overworld clock’s rate between day and night (the day stays 24,000 clock ticks). Long summer evenings and short winter days; midnight sun and polar night near the poles are visual-only. *(Built in Phase 1, task 7: see below.)*

#### Day length (built in Phase 1, task 7)

- **How.** Review decision #10: the day keeps its 24,000 clock ticks and only the overworld clock's rate changes. The *day half* (clock ticks 0–11,999: sunrise at 06:00 to 18:00, which holds all of vanilla's full daylight) runs at `0.5 / daylight` and the *night half* (12,000–23,999, with both twilights) at `0.5 / (1 − daylight)`, where `daylight` is today's share of the day that is light (`calendar/DayLength`, pure and unit-tested). The two always add up to 24,000 game ticks, so crops, furnaces, phantoms and everything else counted in game ticks see no change, and at the equinoxes both halves run at normal speed, exactly as in vanilla.
- **How long.** The clock is global, so the world follows one reference latitude, the temperate zone's 45°: 15.4 hours of daylight at midsummer (days run at 0.78×, nights at 1.40×), 8.6 at midwinter (the reverse), 12 at the equinoxes. `calendar.dayLengthStrength` scales the swing: 0 is vanilla, 1 that latitude (the default), 1.5 the most, and daylight is capped at 20–80% of the day. Both halves of a clock day use that date's daylight. `/almanac here` still shows the biome's own zone's daylight, which the climate uses for its day/night temperatures; `/almanac date` shows the world's.
- **One controller for the clock's rate** (`calendar/ClockRate`, the fix planned in the risks table). It is the only code that sets the overworld clock's rate, and it combines:
  - the *base rate*, the speed of time someone chose: a rate Almanac didn't set (`/time rate`, another mod) is taken as the new base, so `/time rate 2` doubles the speed of time with the day length on top and `/time rate 1` goes back to normal;
  - the seasonal day length (feature `calendar.day_length`; off means vanilla's even days);
  - `/almanac fastforward`, whose rate is used as it is while it runs, so it still lands on the time of day it started from, and which hands back to the controller when it ends.
  - The rate changes twice a day, through vanilla's clock manager, which saves it and sends it to every player, so the sun moves at the right speed on every client with no extra networking. The base rate is saved with the world, so a server that dies in the middle of a fast-forward restarts at the normal speed.
- **Everything else follows the clock.** Light, mob spawning, burning undead, beds, villager schedules and daylight detectors all read the clock, so they stay in agreement. The year clock follows the overworld clock's rate (task 6), and the weather authority already works out its timers at the current rate.
- **Polar day and night** stay out of the global clock: in planet mode they would be visual-only (review decision #10).
- **Climate zones decide the calendar.** Temperate gets four seasons; tropical gets wet/dry; monsoon biomes get a dramatic wet burst; deserts get a short rainy season; polar gets a long night.
- **Planet mode (optional, off by default).** Latitude follows the Z axis, with an equator, tropics and poles, and flipped seasons in the south. Day-length differences by latitude are visual-only. Normal worlds use biome-based zones instead.
- Real-calendar sync option for servers.
- Harvest moon in autumn: the vanilla moon drawn larger and warmer, with a crop bonus that night.

### Climate engine (the core)

- Temperature = biome base + lagged seasonal curve + latitude + altitude + time of day + weather + microclimate.
- **Seasonal lag.** Coldest weeks fall in mid-to-late winter, hottest in mid-to-late summer. Coastal biomes lag more and swing less; deserts swing hard day to night.
- **Microclimates.** Sky exposure, shelter from wind, canopy cover, nearby water, cave depth (caves stay a constant temperature), heat sources, and sun-facing slopes all shift the local number.
- **Year personalities.** Each year rolls traits like *mild winter, brutal winter, wet spring, drought summer, late frost, early snow*. Hints show up ahead of time through villager folklore, animal behavior and the almanac.
- **Regional weather fronts (late, optional).** The rain where you stand depends on your region instead of raining everywhere at once. See *Review decisions* #2.
- **Wind** with direction and strength, affecting particles, fire spread and snow drifts.

#### How the climate core works (built in Phase 1, task 2)

The math lives in `climate/`: pure Java, no Minecraft classes (a unit test enforces this), deterministic to the bit on every machine (`StrictMath`, SplitMix64 hashing, fixed sum order). Temperatures are in °C; times are fractions of the year (0 = first day of spring) and of the day (0 = sunrise, clock tick 0).

```
temperature = yearly mean + seasonal curve (with lag) + year character + time of day + altitude
moisture    = yearly wetness x the zone's rainy-season pattern x year character
daylight    = day length from the sunrise equation at the zone's typical latitude
```

- **The year's fixed points.** The solstices fall at the start of mid summer and mid winter. With a temperate lag of 0.08 of a year, the warmest weeks fall at the end of mid summer and the coldest in late winter. Early spring still has frosty nights.
- **Day/night.** Coldest at clock tick 23,500 (just before sunrise), warmest at tick 9,000 (mid-afternoon). Clouds shrink the swing by up to 60%, and so do polar night and midnight sun.
- **Altitude** matches vanilla exactly: 0.025 °C per block above y=80, the same as vanilla's 0.05 biome temperature per 40 blocks.
- **Vanilla scale.** 0 °C is vanilla's snow threshold (0.15), and one unit of vanilla temperature is 20 °C, so plains (0.8) come out at a 13 °C yearly mean.
- **Daily part vs hourly part.** `ClimateModel.dailyMean` changes once a day and can be cached per biome; time of day and altitude are cheap to add on top. This is what keeps the biome-temperature mixin cheap.
- **Climate seed.** Year personalities and weather are rolled from a climate seed derived from the world seed. The world seed itself is never sent to clients, so clients can't use it to find structures.
- **Not built yet:** microclimate (shelter, canopy, caves, heat sources, slopes). Wind came with the weather authority (task 5).

**Climate zones** (biome profiles pick one and can override any value):

| Zone | Yearly swing (±°C) | Day/night range (°C) | Lag (year) | Day-length latitude | Rain and snow |
| --- | --- | --- | --- | --- | --- |
| Temperate | 13 | 9 | 0.080 | 45° | All year, a little wetter in autumn |
| Boreal | 16 | 10 | 0.065 | 58° | Summer rain, dry snowy winters |
| Polar | 15 | 6 | 0.070 | 72° (midnight sun, polar night) | Little, mostly late summer and autumn |
| Arid | 9 | 18 | 0.050 | 28° | Two-thirds of the year's rain in a short spell around the end of winter |
| Tropical | 2 | 9 | 0.060 | 10° | Wet season when the sun is high, dry season when it is low |
| Monsoon | 4 | 8 | 0.070 | 20° | Long dry season, then a sudden very wet summer |
| Highland | 10 | 13 | 0.060 | 40° | Heaviest in late spring and early summer |
| Oceanic | 5 | 4 | 0.120 | 45° | Even, wetter in autumn and winter |

Each zone's rain pattern averages exactly 1 over the year, so it moves rain between seasons without changing a biome's yearly total.

**Year personalities.** Each year rolls its traits from the climate seed and the year number, so they are known in advance (for hints). Traits fade in and out over a quarter of their window; a winter trait reaches into the next year's early spring. Their temperature effect scales with the place's yearly swing (oceans and the tropics feel them much less). On top of the traits, every season of every year gets a small smooth wobble (±1.5 °C, ±15% wetness). `YearVariation` has a strength from 0 (every year identical) to 2; presets will set it.

| Trait | Odds | When | Effect at full strength (temperate) |
| --- | --- | --- | --- |
| Mild winter | 25% (or brutal) | late autumn to early spring | +4.5 °C |
| Brutal winter | 20% | late autumn to early spring | −5.5 °C, 10% wetter |
| Wet spring | 25% | spring | 60% wetter |
| Late frost | 15% | a few days in mid spring | −9 °C |
| Drought summer | 15% (or hot, or cool) | summer | +2 °C, 65% drier |
| Hot summer | 20% | summer | +3.5 °C, 15% drier |
| Cool summer | 15% | summer | −3 °C, 20% wetter |
| Warm autumn | 15% (or early snow) | early and mid autumn | +3.5 °C, 20% drier |
| Early snow | 15% | a few days in late autumn | −9 °C, 20% wetter |

On average a year has about 1.6 traits, and about one year in eight has none.

#### Biome profiles (built in Phase 1, task 3)

Every biome gets one climate profile: a zone plus the yearly mean temperature, seasonal swing, day/night range, lag, day-length latitude and moisture. The server builds the table when it starts and again after `/reload` (about 15 ms for vanilla's 67 biomes), then sends an exact copy to each player while they join (about 5 KB), so client and server compute the same temperatures.

- **Where profiles come from.** First the automatic classifier, then any JSON profile on top.
- **JSON location.** `data/<namespace>/almanac/biome_profiles/<biome>.json`; the file's namespace and path name the biome. Almanac ships hand-tuned profiles for all 56 vanilla overworld biomes in `data/minecraft/almanac/biome_profiles/`. A mod or datapack adds `data/<their_mod>/almanac/biome_profiles/<their_biome>.json`. Profiles for biomes that aren't installed are ignored, so packs can ship them for optional mods.
- **Format.** Every field is optional: `zone` (temperate, boreal, polar, arid, tropical, monsoon, highland, oceanic), `mean_temperature` (°C, −60 to 60), `seasonal_amplitude` (±°C, 0 to 40), `diurnal_range` (°C, 0 to 40), `seasonal_lag` (fraction of a year, 0 to 0.25), `latitude` (degrees), `moisture` (vanilla's downfall scale, 0 to 2). Naming a different zone brings that zone's swings, lag and latitude unless the file sets them too.
- **Packs merge field by field**, unlike most vanilla data: a datapack's file overrides only the fields it sets, so `{"mean_temperature": 16}` for swamp keeps Almanac's swamp lag and day/night range. A broken file (bad JSON, unknown zone, value out of range) is logged with its pack name and ignored; the packs below it still apply.
- **The classifier** reads a biome's base temperature, downfall, `has_precipitation`, frozen temperature modifier, and vanilla plus Fabric conventional (`c:`) biome tags. First match wins: Nether and End (no seasons) → caves (steady temperature) → oceans, beaches, rivers, mushroom islands (oceanic; frozen ones polar) → peaks, slopes, windswept and cold mountains (highland) → jungles and savannas (tropical) → deserts and badlands (arid) → taigas (boreal) → other snowy or icy biomes (polar, at or below 0 °C) → the rest by temperature and wetness. On vanilla's biomes it picks the same zone as the hand-tuned profile 54 times out of 56; the GameTest fails if that drifts. The two deliberate differences: bamboo jungle is monsoon, not tropical, and mangrove swamp is tropical (vanilla gives it a plain swamp's temperature).
- **Rivers and beaches** have mild oceanic climates (frozen rivers and snowy beaches are polar), so a river through a jungle never freezes. Rivers, beaches and stony shores are marked as thin water in the table (from their tags); for rain or snow they take the temperature of colder land beside them (see “Weather authority”).
- **Clients on a server without Almanac** classify biomes themselves from the synced biome data and tags; they can't see the server's datapack profiles.
- **`/almanac biome [biome]`** prints a biome's profile and whether it came from data files or the classifier; without an argument, the biome you're standing in.
- No config toggle: the table is the climate engine's input, costs nothing per tick, and is built once per (re)load.

#### Weather authority (built in Phase 1, task 5)

Almanac plans the weather and makes vanilla follow the plan (review decision #1). The plan also gives forecasts.

- **The plan.** Each day has four slots of 6,000 clock ticks: morning (06:00–12:00), afternoon, evening and night. `climate/WeatherSchedule` decides clear, rain or thunder for each from the climate seed, the elapsed-day counter and the time of year. Weather is one state per dimension (review decision #2), so the plan follows one temperate reference climate:
  - Rain in 18% of slots on average (vanilla rains about 16% of the time), 15% more in autumn and 15% less in spring.
  - Times the year's wetness (a wet spring 60% more, a drought summer 65% less) and the `weather.rainFrequency` setting (0 to 3). Never more than 85% of slots.
  - Rain comes in spells from a two-state Markov chain, as in classic weather generators (Richardson's WGEN): once it rains it keeps raining for 2.5 slots (15 hours) on average. Any slot is worked out on its own by replaying the 24 slots before it, in under a microsecond.
  - Thunder in 30% of rainy slots in mid summer and 2% in mid winter, more in the afternoon and less at night.
  - A sample year: rain in 17–24% of slots, thunder in 3–4%, nearly all of it in summer.
- **Wind.** A direction that wanders over about two days around a westerly, and a strength (calm to gale) that changes over hours, plus winter and storm winds. Only `/almanac here` and F3 show it so far; particles, fire spread and snow drifts will use it.
- **Elapsed days.** The calendar also counts elapsed days: one per day rollover, even when seasons don't advance, and never changed by `/almanac date`. The plan and the log count days with it, so setting the date never repeats or skips weather. Older saves start it at the current day.
- **Applying the plan.** When a slot begins, Almanac sets vanilla's weather the way `/weather` does, with timers that last until the planned weather changes (worked out at the clock's current rate, plus 100 ticks). It tops them up if they run low, for example when the clock slows down. Vanilla's random cycle never gets a turn.
- **Others can still change the weather.** Each tick Almanac compares vanilla's weather timers with the tick before (a few field reads). Vanilla only counts them down, so any other change came from `/weather`, sleeping or another mod. Almanac then steps back until that change runs out:
  - after `/weather clear` or `/weather rain`/`thunder`, until vanilla's timer for it ends;
  - after sleeping through rain (which clears it with no timer), until the end of the slot, so the morning after stays dry.
  - The hold is saved with the world, so `/weather clear 3d` survives a restart.
  - The `advance_weather` game rule turns Almanac's weather off, as it does vanilla's.
- **The log.** One int per day: each slot's weather as it actually was (the weather that held longest in it; unknown if no tick of it ran, like a night skipped by sleeping), plus flags for “changed by /weather, sleep or another mod” and “Almanac wasn't in charge”. The last 1,024 days (about 4 KB) are saved with the world. Phase 2's chunk catch-up reads it and uses the plan for unknown slots.
- **Rain or snow by climate** (review decision #3). Instead of changing biome temperature, three small mixins wrap the places that ask a biome what falls on it: `Level.precipitationAt` (wet entities, lightning, fire, happy ghasts healing), `ClientLevel.getPrecipitationAt` (what is drawn and heard) and `ServerLevel.tickPrecipitation` (cauldrons, and vanilla's own snow and ice). World generation never goes through them. The rules:
  - **Biomes where vanilla never rains** (`has_precipitation: false`: deserts, savannas, badlands) stay dry. *Decision:* their wet season will show in their colours (task 8), not as rain. Rain there would mean changing vanilla's rule on both sides for little gain.
  - **Snow below 0 °C** at the block, by the same temperature `/almanac here` shows, so the day/night swing and altitude count: a plains winter can bring snow at night and rain in the afternoon.
  - **Dry seasons:** nothing falls in a tropical or monsoon biome while its rain pattern is below 0.35 of its average (its dry season), like a vanilla desert while it rains elsewhere.
  - **Thin water:** rivers, beaches and stony shores take the temperature of the land beside them when that is colder, so a river through a snowy forest gets snow too. The land is the distinct climates in the 3×3 chunks around, sampled every 8 blocks at the surface, read only from chunks already loaded (never loading one), and cached per chunk for a day.
  - **Vanilla's own snow layers and ice** still form, but only where vanilla and Almanac both say it is cold, so no snow piles up in a snowy taiga's summer and warm biomes get none yet. Phase 2's snow system replaces them.
  - **Cost:** per tick and per thread, one temperature per climate profile in use; every call after that is a couple of map reads.
  - **Client and server agree:** they run the same code on the same synced inputs. Whether the feature is on is part of the synced climate settings, so a client follows the server, and draws vanilla's rain and snow on a server without Almanac.
- **Config:** features `weather.schedule` (on in Cozy, Survival and Hardcore; off in Scenery, which keeps vanilla's random weather) and `weather.seasonal_precipitation` (on in every preset: it changes what falls, not how often), and `weather.rainFrequency`.
- **Commands:** `/almanac weather` (gamemasters) shows the weather now and as planned, whether Almanac is in charge or waiting, today's plan and log, the plan for the next three days, and a summary of the log. `/almanac here` shows what falls there when it rains (and why), and the weather and wind.

### Weather and events

| Season | Events |
| --- | --- |
| Spring | Thunderstorms, snowmelt floods, mud season, late frosts, pollen (spore blossom particles), rainbows drawn in the sky after rain |
| Summer | Heat waves, droughts, wildfires (lightning ignites dry grass), desert dust storms, monsoon bursts, fireflies |
| Autumn | Morning fog, gales that strip leaves into leaf litter, first frost, harvest moon |
| Winter | Blizzards (whiteout, wind pushback), ice storms that glaze blocks, cold snaps, aurora drawn in the sky, sparkle particles on clear frozen mornings |

### Snow, ice and water

- **Snow depth builds over the winter** using vanilla snow layers, on natural surfaces only. Full snow blocks only in polar and high-altitude zones. Powder snow you sink into appears only in a few capped drift spots, in harsher presets.
- Leather boots let you walk on powder snow (a vanilla rule), so winter boots matter. Paths you walk often pack down a layer.
- **Melt order makes sense.** Sun-facing slopes and areas near heat melt first; rain on snow melts it fast; shaded north sides keep snow into spring.
- Thawed ground and river banks turn to vanilla mud for a while. (Raising river water is a late, Hardcore-only option.)
- **Ice thickens in stages.** Lakes freeze from the shore inward over days: Almanac’s thin-ice block (vanilla frosted-ice textures) that cracks under you, then ice, then packed ice. Fall through the thin stuff. Inland water only, near players.
- Ice fishing through holes with the vanilla rod.
- **Ice harvesting.** Mine ice in winter to stock an icehouse that keeps food cold into summer.
- Icicles on overhangs that break and fall (dripstone shape, ice texture). Frozen waterfalls turn to ice.
- Frozen ground can’t be tilled and digs slower in deep winter.
- Droughts dry out farmland and swap grass for dry grass.
- Cauldrons left outside fill with rain and snow (vanilla) and freeze solid in winter.

### Plants and farming

- **Crops grow by heat, not by season label.** Each crop has a temperature range, frost tolerance and water need. Each random growth tick succeeds with a chance set by temperature, which averages out like “growing degree days” with no per-block state, so a warm spring speeds everything up.
- **Frost nights damage crops.** Protect them with a roof, glass, a heat source nearby, or a heated greenhouse.
- **Winter wheat (later; needs planting dates).** Wheat planted in autumn overwinters and gives a bigger spring harvest. Same item, just a planting-season bonus.
- **Some seeds need a cold spell (later; needs planting dates).** Saplings and flowers planted in autumn sprout in spring, so winter has a job.
- Sweet berries and glow berries fruit only in season. Oak trees near players drop apples in autumn (through the near-player sampler, since natural leaves don’t tick).
- **Deciduous trees turn** gold, red and brown through autumn, then drop vanilla leaf litter you can rake and compost.
- Seasonal forage with vanilla items: wildflower and petal blooms in spring, wild melons and berries in summer, mushroom flushes after autumn rain, wild pumpkins in fall.
- Beekeeping: bees stay in the hive in the cold and only make honey while flowers bloom.
- Greenhouses detected as real rooms (glass, sealed, heated) instead of a special block.

### Animals and ecology (vanilla mobs)

- **Breeding seasons.** Farm animals breed best in spring; babies appear in the wild then too.
- **Climate variants.** Cold and warm cow, pig and chicken variants spawn based on the current temperature, not just the biome, through a temperature spawn-condition type used in the variant JSONs.
- Sheep sheared in winter give extra wool.
- **Migration.** Bird flocks pass overhead in autumn and spring **(new art)**; a capped spring baby boom spawns near players; new wild spawns are scarce in winter. (Wild animals never despawn, so reweighting land-animal spawns alone would barely show.)
- **Salmon runs.** Big vanilla salmon crowd rivers in autumn.
- **Dormancy.** Foxes curl up and sleep in dens, bats roost in caves, bees stay home, armadillos curl up in cold snaps, frogs and turtles stop spawning. Wake times follow snowmelt.
- Fireflies thicken on summer nights; mosquito swarms (tiny particles) bite in summer swamps.
- Wolves form bigger packs in winter and get bolder; foxes raid chicken coops when food is scarce.
- Livestock need hay in winter since there’s no grass to graze (optional).

### Hostile mobs and threats

- Longer winter nights mean more spawns; strays spread into cold areas and husks into heat waves.
- More spiders in autumn; slimes boom in wet spring swamps; drowned get bold during floods.
- **Pillager raids follow campaign season:** common in summer and autumn, rare in deep winter.
- **Seasonal elite mobs** (vanilla mobs scaled up, with gear and particles):
  - Spring: **Flood Captain**, a giant drowned leading a pack during floods.
  - Summer: **Wildfire**, blazes that ride the front of a wildfire.
  - Autumn: **Harvest Wraith**, a huge zombie in a carved pumpkin that brings a horde on the harvest moon.
  - Winter: **Frost Revenant**, a giant stray with slowing arrows that leads a horde in the worst blizzard of the year.
- Elite drops are vanilla items with custom names and enchantments, so they need no new art.

### Player survival (optional layer)

- **Feels-like temperature** from air temp, wind chill, wetness, sun and shelter. Being soaked in a cold wind is dangerous; shade and water cool you in a heat wave.
- Cold shows the vanilla frosty screen edges, but damage comes from Almanac’s own logic (vanilla appears to treat any leather armor piece as full freeze immunity). Heat gets a warm vignette drawn in code, extra hunger drain and slower mining.
- **Armor has insulation.** Leather is the warmest (and dyeable for a winter look). Metal armor gets cold in winter and hot in summer, so you think about what you wear.
- Warmth from campfires, fireplaces, torches, lanterns and hot food like stews; cooling from melons, water and shaded rooms.
- Breath clouds when it’s cold (vanilla white particles).
- Temperature gauge on the HUD, drawn in code.

### Food and storage

- **Spoilage (optional, late).** Food shows a freshness bar and tooltip, decays faster when warm and slower when cold, and turns into rotten flesh when it’s gone. When stacks merge, the older date wins; freshness is recalculated whenever a container is opened.
- **Room detection:** a sealed, mostly stone room underground becomes a root cellar; an insulated room packed with ice becomes an icehouse.
- Preserving with vanilla tools: food cooked in a smoker keeps longer; honey bottles never spoil.
- **“Hungry gap”** in late winter: wild food at its lowest right when stores run thin.

### Villagers and society

- **Seasonal schedules.** Farmers sow in spring and harvest in autumn; villagers stay inside during blizzards and switch to the snowy outfit in winter.
- **Supply-and-demand prices.** Wheat is cheap at harvest and pricey in late winter. Ice sells well in summer.
- **Festivals**, one or two per season, decorated with vanilla blocks: a spring flower fair, a summer solstice bonfire, a harvest festival with a biggest-pumpkin contest, a winter lantern night with snow golems and candles. Each gives temporary buffs and rare trades.
- Wandering trader stock depends on the season.
- Villager folklore hints at the coming year’s personality (“the bees are early this year...”).

### Underground, Nether and End

- Caves hold a steady temperature, so they become natural cellars and winter refuges. Cave mouths grow icicles in winter.
- Bats roost and foxes den in caves in winter, so caves feel different by season.
- **Nether cycle (optional):** a non-seasonal rhythm like ash storms or soul-fire surges, so the Nether isn’t frozen in time.
- **End cycle (optional):** a slow “void eclipse” rhythm that changes Enderman behavior or chorus growth.

### Building and redstone

- **Block insulation values** for rooms: stone and packed earth insulate, glass leaks heat, wool and hay insulate well.
- Fireplaces and campfires give a warmth radius; campfire smoke shows chimneys working.
- **Weather Station (new art):** one block that switches between temperature, rainfall, snow depth and tomorrow’s forecast, with a comparator output of 0–15.

### Visuals and audio

- Smooth colour blending per biome **and per tree type**: birch goes gold, oak goes russet, dark oak goes deep red, spruce stays green. *(Built in task 8: see “Seasonal colours” below.)*
- Frost as a pale tint on grass during cold spells and leaves paling under fresh snow (tints change at most about once a day, since each change re-meshes chunks); leaf litter piling up under trees. *(Task 8 pales grass and spruce on frosty nights, worked out from the climate each day. Leaves paling under snow comes with Phase 2's snow, leaf litter later.)*
- Sky changes drawn in code: aurora, the harvest moon, sharper winter stars, hazy summer horizons, rainbows. *(Brighter winter stars, autumn sunsets, a crisper winter sky and seasonal sunlight came with the year timeline in task 6, through vanilla attributes rather than drawing code.)*
- Soundscapes from vanilla sounds: frog choruses in spring, bees and firefly bushes in summer, dry grass rustle in drought, wolf howls and cracking ice in winter. *(Firefly bushes singing only in the warm half of the year came with task 6.)*
- A season-change title on screen with a vanilla bell chime.

#### Seasonal colours (built in Phase 1, task 8)

- **What changes.** Grass (grass blocks, short and tall grass, ferns, bushes, sugar cane, and the leaves of pink petals and wildflowers); the leaves of oak, birch, spruce, dark oak, jungle, acacia and mangrove trees, and vines; and water (in the world, in cauldrons and in splash particles). Cherry, azalea and pale oak leaves have coloured textures in vanilla, so they keep them; leaf litter, items and map colours don't change either.
- **Driven by the climate, not the calendar** (`climate/SeasonalTints`, pure and unit-tested). A biome's colours come from where today's temperature sits in its own yearly range (its *warmth*), whether it is warming or cooling, how much wetter or drier the last few days were than a typical day there, and how frosty the nights are. So:
  - Leaves go summer green → autumn colour → brown and dormant → light spring green → summer green. Plains and forests start turning in early autumn, peak in mid to late autumn and are brown by early winter; taiga turns a few weeks earlier. Leaves come out in early spring and are full by mid spring.
  - Each tree type has its own autumn colour: oak russet, birch gold, dark oak deep red, vines red-brown, acacia yellow. Spruce stays green, a little darker in winter.
  - Places whose coldest weeks stay above 14 °C (jungles, savannas, deserts) have no autumn. Their colours follow the rain instead: savanna grass greens up in the wet season and turns straw-coloured in the dry season, and jungles turn a little olive in theirs. *(Task 5's decision: dry biomes show their wet season in their colours, not as rain.)* A drought yellows grass and dulls leaves anywhere.
  - Frosty nights pale grass and spruce toward blue-grey; water darkens and greys as it nears freezing.
  - Year personalities carry through: a warm autumn keeps its leaves longer, a brutal winter browns them sooner.
  - Neighbouring groves turn a few days apart (smooth noise over about 20 blocks, from the climate seed), so a forest changes in patches instead of all at once.
- **Vanilla's colour first.** Every change is a fade of vanilla's own colour toward a target, so swamp and dark-forest grass keep their patterns and modded biomes' colours are respected. `visuals.colorStrength` sets how far: 0 vanilla, 1 the default, 1.5 vivid.
- **How it's drawn** (`client/SeasonalColors`, `client/SeasonalPalette`). One colour resolver per kind of tint (grass, each leaf type, water), registered with Fabric's `ColorResolverRegistry`, and tint sources registered with `BlockColorRegistry` in place of vanilla's for the blocks above, shaped exactly like vanilla's. Water is re-registered with Fabric's `FluidRenderingRegistry`, with vanilla's textures. The resolvers go through vanilla's biome blending and tint caches, and through Sodium's own blending, which takes any registered resolver. No mixins.
- **Redrawing, staggered.** The palette (every biome's tints for today) is rebuilt when the date changes, which takes well under a millisecond, but swapped in only once some tint has moved by 4/255 or more. Then the tint caches are cleared and the loaded chunk columns are marked for rebuilding nearest first, spread over about two seconds (at least 8 columns a tick). The world is redrawn about once a day in spring and autumn and rarely otherwise.
- **Each player decides.** The feature (`visuals.seasonal_colors`, on in every preset) and the strength are read from the player's own config file, so anyone can turn colours off, on any server. On a server without Almanac the colours stay vanilla.
- **Sky tint.** The global seasonal sky came with the year timeline (task 6). Per-zone sky and fog tints need the code-side attribute source, still to come.
- **Not yet:** frost follows the climate's nights, not the actual weather; leaves paling under snow comes with Phase 2's snow; leaf litter, modded leaves (a block tag for them to opt in) and per-zone sky tints are later work.
- **Checking it:** the F3 climate lines include a "Colours" line: warmth, cooling or warming, dormancy, wetness, frost, and the day the colours were drawn for.

### Progression and the almanac

- **A living almanac (new art).** A book, opened in the vanilla book screen, that fills itself in: first frost and last thaw dates, animals you’ve seen, crop needs, this year’s personality once revealed.
- **Forecasting.** Read the sky, animal behavior and the Weather Station; the almanac’s forecasts get better the more you observe.
- Seasonal advancements (using vanilla item icons): survive your first winter, see the aurora, catch a salmon run, win the pumpkin contest, beat each elite mob.

## Extra ideas

New ideas that fit the same rules (vanilla assets, code only). Good candidates for later phases.

**World and weather**

- **Seasonal fishing loot.** Different fish and treasure odds by season and water temperature; ice fishing gets its own table.
- **Rain soaks farmland** so you don’t need water nearby during a wet season, and dries it in drought.
- **Wind pushes arrows and snowballs** slightly during gales and blizzards.
- **Snow muffles sound.** Footsteps and mob noises get quieter under fresh snow (lower volume on vanilla sounds).
- **Lightning glass.** Lightning striking sand in summer storms leaves a small patch of glass.
- **Fog banks** roll in on cool autumn mornings over rivers and lakes, using vanilla fog settings.
- **Snow golems** last longer and throw harder in winter; they melt in summer heat (vanilla already damages them in hot biomes).

**Plants and animals**

- **Spring sap.** Late-winter freeze-thaw days let you collect a sweet sap from birch or oak into a bottle (reuse the honey bottle look), a short seasonal harvest.
- **Animal tracks.** Wild animals leave short trails of particles in fresh snow, so you can hunt by following them.
- **Pollination boost.** Crops near active beehives grow faster in spring and summer.
- **Dappled Forest support.** 26.3’s new always-autumn biome becomes its own climate zone: a cool, foggy autumn all year.

**Survival and society**

- **Wet clothes.** Rain and swimming make you wet; wet in winter is dangerous, wet in summer cools you. Dry off near a fire.
- **Seasonal sleep.** Beds skip less of the night in winter, so long nights stay long (optional).
- **Seasonal enchanting bonus.** A small chance boost on the winter solstice and summer solstice nights, as a fun calendar event.
- **Village stockpiles.** Villages fill barrels with crops in autumn and slowly empty them over winter, and you can trade into or raid them.
- **Trader warnings.** The wandering trader mentions incoming weather (“a blizzard’s coming from the north”).

**Meta**

- **Season recap.** At the end of each year, the almanac writes a short summary: coldest day, deepest snow, biggest harvest, elite mobs beaten.
- **Server season vote (optional).** Server admins can let players vote on next year’s personality.

## Execution: performance first

The trick that makes all of this affordable: **weather is a pure function of (world seed, region, day).** Any chunk can work out what happened while nobody was there, so nothing needs to tick when unloaded.

**How the climate engine fits together** (the original diagram didn’t survive export):

- **6 inputs:** biome base climate, the lagged seasonal curve, climate zone and latitude, altitude, time of day, and weather plus microclimate.
- **4 values:** temperature, moisture, wind and daylight.
- **6 consumers:** snow and ice, crops and plants, animals and mobs, the player’s body, villagers, and visuals.

The six inputs combine into four live numbers, and every gameplay system reads those numbers instead of checking the season’s name.

### Server performance

- **Deterministic weather history.** Each region’s daily weather is rolled from the seed and the year’s personality. Almanac applies that schedule to vanilla’s weather and logs what actually happened each day (including `/weather` overrides and sleep), so catch-up matches what players saw. A chunk that loads after 40 days away replays those 40 days in one quick calculation: snow depth = snowfall minus melt, crop growth = heat added up, ice thickness, and so on. Nothing ticks while unloaded, and no chunk is ever stuck in the wrong season.
- **Tiny per-chunk state.** Each chunk stores a last-updated timestamp and a few numbers (snow depth, ice stage) using Fabric’s data attachments. No big extra save data.
- **Cache climate coarsely, refine locally.** One climate value per chunk column. Block-level microclimate is only worked out where something cares: a crop, a player, a Weather Station.
- **Budgeted block changes.** Snow, ice, mud and leaf-litter changes go through a queue with a configurable per-tick cap near players, so a season change never causes a lag spike.
- **Own sparse sampling instead of random ticks.** Snow and melt don’t hook vanilla random ticking; the mod samples a few columns near each player on its own schedule.
- **Slow, staggered AI checks.** Animal behavior (dormancy, migration, packs) updates on a timer spread across entities, and ecology mostly works through spawn weights, which cost almost nothing.
- **Thread-safe math.** All climate functions are pure (same inputs, same answer, no world writes), so they’re safe to call from multithreaded chunk generation.

### Client performance

- Colour changes through standard colour providers. Chunks re-mesh in staggered batches, and only when the tint has shifted enough to notice, not every tick. *(Built in task 8.)*
- Particle budgets with distance culling and a settings slider.
- Sky effects (aurora, harvest moon, rainbows) are a few draw calls, skipped entirely when off-screen.
- The server sends compact state only: season progress, year traits, nearby weather fronts. No per-block traffic.
- Every visual system has an on/off toggle and a quality level.

### Working with the main Fabric optimization mods

The common performance stack is Sodium, Lithium, ScalableLux, C2ME, FerriteCore and ModernFix ([example stack](https://modrinth.com/modpack/superior-performance)). The rule: build on Fabric API hooks and standard vanilla systems, avoid mixins into the code these mods rewrite, and test the mod with all of them installed every release.

| Mod | What it changes | How the seasons mod stays compatible |
| --- | --- | --- |
| [Sodium](https://modrinth.com/mod/sodium) | Replaces the rendering engine; supports the Fabric Rendering API built in since 0.6 ([release notes](https://modrinth.com/mod/sodium/version/SzAjFUSx)) | Only standard colour providers and plain block models; no mixins into renderer internals. Test colour blending at biome borders, a known weak spot. |
| [Lithium](https://modrinth.com/mod/lithium) | Game logic, AI, block ticking, chunk loading | Use events and own scheduling instead of patching tick methods Lithium rewrites. |
| [ScalableLux](https://modrinth.com/mod/scalablelux) | Lighting engine | Budgeted block changes avoid floods of light updates. |
| [C2ME](https://modrinth.com/mod/c2me-fabric) | Multithreaded chunk generation, loading and saving | Pure climate functions; never write to the world from worldgen threads. Catch-up runs on the main thread when a chunk starts ticking. |
| [FerriteCore](https://modrinth.com/mod/ferrite-core) | Memory, mostly blockstate deduplication | Keep new blocks and blockstate properties to a minimum; never add properties to vanilla blocks. |
| [ModernFix](https://modrinth.com/mod/modernfix) | Launch time and memory | Load data lazily; no big work at startup. |
| [Iris](https://modrinth.com/mod/iris) | Shader packs | Seasonal colours and particles still render under shaders; optional values (season, snow cover) for shader packs to read. |

### Data-driven everything

- JSON profiles for crops, biomes, animals, events, festivals and elite mobs, all overridable by datapack.
- **Auto-classify unknown biomes** from their temperature, downfall and tags, so biomes from other mods get sensible seasons with no setup.
- Tooltips showing every crop’s temperature range, frost tolerance and best planting window.
- A small public API so other mods can read the climate at any spot and listen for season changes.

### Tooling and presets

- Fabric only, on Minecraft 26.3 (see Build target). Other loaders only later, if ever.
- Debug tools: `/almanac here` for a full climate breakdown, an F3 overlay, and a time-lapse command that fast-forwards a year. *(Built in Phase 1, task 4:)*
  - **`/almanac here`** (anyone) prints the spot's biome, zone and where its profile came from; the date, how far through the year it is and the clock time; this year's traits and which are in effect now; the temperature now and today's low and high; the parts it is made of (yearly mean, season, year, time of day, height); wetness as yearly × season × year; daylight and cloud cover; what falls there when it rains (and why: dry season, a biome that never gets rain, or the temperature it was decided by); and the weather now, as planned, and the wind (task 5).
  - **F3 lines** `almanac_calendar` (date and this year's traits) and `almanac_climate` (temperature, day mean, zone, wetness, daylight, and the temperature's parts where the camera is; since task 5 also the weather, what falls there when it rains, and the wind). Like every vanilla entry outside the default profile they start off; turn them on in the debug options screen (F3 + F6, search "almanac"). They read only the client's synced state, so they show exactly what the client uses.
  - **`/almanac fastforward <days> [seconds_per_day]`** and **`/almanac fastforward stop`** (operators). Speeds up the overworld clock through vanilla's clock rate (the same as `/time rate`), default 2 seconds per day, fastest 1.2 (vanilla's limit of 1000 clock ticks per tick, so each day rollover still happens on its own and the calendar counts every day). It stops at the same time of day it started from and goes back to the normal speed through the clock-rate controller (task 7). Only the clock speeds up; for a full-speed simulation of crops and mobs, vanilla's `/tick sprint` still works. The old rate is saved while it runs, so a crash can't leave the world's clock racing: the next start puts it back and logs a warning.
  - **`/almanac weather`** (operators, task 5): the weather plan and log; see “Weather authority”.
  - No config toggles: these do nothing until someone runs them or switches the F3 lines on.
  - **Client and server compute the same climate.** Both read the synced date, overworld clock, biome table, rain level and climate settings (climate seed and year-variation strength, a synced global attachment). The climate seed is SHA-256 of the world seed, so clients can't recover the world seed from it. The client GameTest checks the client's temperature matches the server's.
- Automated tests that skip months and check snow, crops and animals end up where expected, plus a benchmark that runs a year on a server and logs tick times.
- Difficulty presets: **Scenery** (visuals only), **Cozy** (+ crops and weather), **Survival** (+ body temp, spoilage, ecology), **Hardcore** (everything, harsh tuning).

#### Config screen and presets (built in Phase 1, task 9)

- **Opening it.** Vanilla's Options screen (from the title screen or the pause menu) gets an **Almanac...** button in a sixth row under Telemetry, added through Fabric's `ScreenEvents.AFTER_INIT`; vanilla's buttons move up so the six rows stay centred between the header and Done. No mixin, no Mod Menu, no keybind. If another mod has rearranged the Options screen so the Telemetry button can't be found, no button is added (the file and `/almanac config reload` still work). A client command was ruled out: a Fabric client command under `/almanac` would swallow the server's `/almanac` subcommands (see `docs/API_NOTES.md`).
- **Mod Menu (optional).** With Mod Menu installed, Almanac's entry in its list has a config button that opens the same screen (`client/config/AlmanacModMenu`, the `modmenu` entrypoint). Mod Menu is compile-only: the released jar doesn't contain it, players don't need it, and without it the entrypoint class is never loaded. The client GameTest runs with Mod Menu installed and checks the button opens Almanac's screen.
- **The screen** (`client/config/AlmanacConfigScreen`) is a vanilla `OptionsSubScreen` with an `OptionsList`: the preset (a cycle button, each preset explained in its tooltip), then Calendar, Weather, Visuals and Debugging sections with a full-width switch per feature and sliders or cycle buttons for the numbers. A switch reads "ON (preset)" while it follows the preset, or "ON"/"OFF" when set. Clicking goes first to the opposite of what the preset gives, then the other way, then back to the preset, so the first click always changes what happens. Footer: **Reset to Defaults** (every number to its default, every switch back to the preset; the preset stays) and **Done**.
- **Saving.** The screen edits a copy of the config. Done or Escape writes `config/almanac.json` (only if something changed) and swaps the copy in as the live config. In single player or a LAN world it then runs `Almanac.applyConfig` on the integrated server: the calendar takes a new season length at once (keeping the season and how far through it the world is), and the synced climate settings (rain or snow by climate, the year timeline) go to every client. Everything else reads the config every tick. If the file can't be written, a toast says so and the change still applies for this session.
- **Whose setting.** Each `Feature` has a scope: `WORLD` (the server's file decides, or the player's own in single player) or `PLAYER` (each player's own file, on any server). Only seasonal colours and their strength are per player so far. On someone else's server the world settings are shown but locked, with a tooltip saying the server decides; they still apply to the player's own worlds when changed from the title screen.
- **Servers.** `/almanac config` (operators) lists the preset and every feature, and whether it follows the preset or is set in the file. `/almanac config reload` reads the file again, shows any problems in it, and applies it like the screen does.
- **Tests.** Unit tests pin the preset table (each preset includes everything in the one before it), the click order, copies and the setters' ranges. The ordered server GameTest sequence switches to Scenery with 14-day seasons through `/almanac config reload` and back. The client GameTest opens the screen from the Options screen (checking a resize doesn't add a second button), picks Scenery and switches two features off the way a player would, presses Done, and checks the file, the integrated server's synced settings and that the colours went back to vanilla's.

#### Presets

What each preset turns on. Built features are set on their `Feature` entry; for the rest this is the plan, and each task confirms its row when it adds the feature. Tuning that differs between presets (how harsh, how fast) is listed in brackets.

| Feature | Scenery | Cozy | Survival | Hardcore |
| --- | --- | --- | --- | --- |
| Seasons pass, day length, seasonal sky, seasonal colours *(built)* | on | on | on | on |
| Rain or snow by climate *(built)* | on | on | on | on |
| Almanac's weather plan *(built)* | off | on | on | on |
| Tick time log *(built)* | off | off | off | off |
| Snow cover (layers on natural ground) and melt | on | on | on | on |
| Powder snow drifts (#5) | off | off | on | on |
| Freezing water and thin ice | off | on | on | on |
| Leaf litter and dry grass | on | on | on | on |
| Crops by temperature and season, greenhouses | off | on | on | on |
| Frost damage to crops | off | on (slows growth) | on (damages) | on (kills) |
| Weather Station, Almanac item, advancements | on | on | on | on |
| Climate spawns and animal variants, dormancy, bees, breeding season | off | off | on | on |
| Seasonal hostile mobs, raid season, elite mobs | off | off | on | on (stronger) |
| Fishing tables and salmon runs | off | on | on | on |
| Body temperature, armour insulation, wet clothes | off | off | on | on (harsher) |
| Spoilage, cellars and icehouses | off | off | on | on (faster) |
| Villager schedules, outfits and prices; festivals; folklore hints | off | on | on | on |
| Aurora, harvest moon, year recap | on | on | on | on |

Cozy stays the default, so the survival layer is opt-in unless the open question below decides otherwise.

#### Year benchmark and compatibility (built in Phase 1, task 10)

- **The benchmark** (`tools/benchmark-year.sh`): a dedicated server (`runBenchmarkServer`, its own folder `build/run/benchmark`) starts a new world from a fixed seed, force-loads 21 × 21 chunks around spawn (force-loaded chunks get random ticks and rain and snow ticks like chunks near a player), waits until every one is generated, makes it rain all year (`/weather rain 1d`, the busiest case for the rain-or-snow hooks), then runs `/almanac fastforward 112 1.2`: four 28-day seasons at the fastest speed, so a day rollover, the weather plan, the year clock and the colour palette change every 24 ticks. The tick logger reports every 5 seconds; the script sums the windows. `--features off` turns every Almanac feature off for the baseline, `--compat` adds the server-side optimization mods, `--weather natural` uses the world's own weather.
- **Results** (19 Dec 2026, 4-core cloud container, Almanac 1.0.0):

  | Run | Average tick | Median (highest 5 s window) | 99th percentile (highest window) | Worst tick | Ticks over 50 ms |
  | --- | --- | --- | --- | --- | --- |
  | All features off (baseline) | 4.27 ms | 4.7 ms | 10.1 ms | 14.8 ms | 0 |
  | Cozy, every feature on | 4.36 ms | 4.9 ms | 9.3 ms | 20.8 ms | 0 |
  | Cozy with Lithium, C2ME, ScalableLux, FerriteCore | 3.34 ms | 4.0 ms | 7.0 ms | 19.5 ms | 0 |

  The difference between the first two rows (0.09 ms a tick, about 2%) is within the noise between runs; Lithium and C2ME make the whole server faster. No "Can't keep up" warnings and no errors in any run. The only long ticks were before the measurement, while vanilla's `/forceload` generated the chunks (9 s, the same with Almanac's features off).
- **Optimization mods** (`tools/compat-mods.txt`, loaded with `-Pcompat` through Fabric Loader's `fabric.addMods`, never dependencies): Lithium 0.26.6, C2ME 0.4.2 alpha 126, ScalableLux 0.3.0 alpha 7 and FerriteCore 9.0.0 on servers and clients; Sodium 0.9.4 and Iris 1.12.3 on clients. ModernFix has no 26.3 build. With all of them (`tools/client-tests-headless.sh -Pcompat`, 93 mods), every client GameTest passes and the screenshots match the vanilla renderer's: Sodium's renderer draws Almanac's grass, leaf and water colours through every season, and the seasonal redraw reaches its chunk meshes. Two notes: Sodium logs that blocks with Almanac's tint sources "will not use per-vertex coloring", so for grass, leaves and water it blends biome colours per block, as vanilla does, instead of its smoother per-vertex blend (a Sodium-specific API could restore that, but it would be an optional dependency; not planned unless approved); and Iris turns off Sodium's own sky renderer, as it does for every mod. The server GameTests also pass with the server-side mods.
- **Every later feature** reruns the benchmark against `--features off` before it's done (Definition of done), and Phase 2's block-changing systems add their own busy case (snow cover catching up in many chunks at once).

## Risks and workarounds

These are the things most likely to break, lag or simply not work, with the planned fix for each. Claude Code should treat this as a checklist when building each system.

### Calendar and time

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| `/time set` or sleeping resets or skips seasons | Some seasons mods tie the season to world time, so `/time set 0` jumps back to spring | Keep Almanac’s own day counter, saved with the world; advance it once per day rollover; give it its own commands. The `almanac:year` clock only mirrors it for timelines (task 6) |
| Year timelines show the wrong time of year | The `almanac:year` clock drifts from the calendar after sleeping, `/time` or `/almanac date`, or someone sets it with `/time of almanac:year` | The calendar is the authority: each tick Almanac compares the clock with the calendar's place in the year and resets it when they differ by more than a couple of ticks (task 6) |
| Changing day length breaks things | Daylight farms, villager schedules, phantoms and time markers expect a 24,000-tick day | Never change the day’s tick length. Vary the overworld clock’s rate between day and night, so light and gameplay stay in agreement; don’t shift only the drawn sun |
| Day length by latitude can’t be per-player | The overworld clock is global | In planet mode, change only what each player sees (sun angle, light colour) by position; keep the real clock global |
| Season desync on join | A client connects mid-season with no state | Sync calendar and year traits on join and on change (data attachments sync this) |
| Fast-forward and day length fight over the clock | `/almanac fastforward` (task 4) and longer summer days (task 7) both set the overworld clock's rate | In task 7, put one clock-rate controller in charge: it multiplies the day-length rate by the fast-forward speed, and fast-forward asks it for a speed instead of calling `setRate` itself. The year clock already follows whatever rate the overworld clock has (task 6), so it needs no change. *(Built in task 7: `calendar/ClockRate`.)* |

### Weather, snow and ice

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Rain shows on the client but snow forms on the server, or the reverse | Vanilla picks rain vs snow from biome temperature on each side | One shared, deterministic temperature function on client and server, fed the same synced state |
| Vanilla starts placing its own snow and ice | The biome-temperature mixin that turns rain to snow also drives vanilla snow and ice formation | Turn off vanilla’s precipitation snow and ice placement while Almanac’s snow system is on; return the base climate inside `WorldGenRegion`. *(Task 5: Almanac wraps the callers instead of the temperature, so world generation is untouched, and until Phase 2 vanilla's snow and ice form only where vanilla and Almanac both say it is cold.)* |
| Snow buries builds, crops, rails, redstone and torches | Layers pile up anywhere | Build up snow only on natural surfaces listed in an `#almanac:snow_accumulates_on` tag; respect vanilla’s snow-layer survival tags (likely `#minecraft:snow_layer_cannot_survive_on`; check the exact name); cap depth (config). Vanilla doesn’t record player-placed blocks, so the allow-list replaces that check |
| Melting removes snow that players placed | The game can’t tell mod snow from player snow | Store a tiny per-column counter of mod-placed layers in chunk data; only melt that many |
| Frosted ice melts by itself | Vanilla melts frosted ice in light | Don’t use vanilla frosted ice: use Almanac’s own `thin_ice` block with the vanilla frosted-ice textures, so Frost Walker is unchanged and 26.4’s brittle ice can be swapped in at one place |
| Freezing ruins farms and boats | Water sources freeze inside bases and fish farms | Freeze only still water with open sky, and follow vanilla’s rule that block light of 10 or more prevents freezing, so a torch protects a farm; the almanac explains this. (Vanilla doesn’t record recently placed water.) |
| Floods destroy terrain permanently | Placing water sources is hard to undo | No water-raising floods by default: spring brings mud banks instead. Raising river water is a late, Hardcore-only option, tracked per chunk and removed in summer |
| Catch-up lag when a chunk loads after a long time | Weeks of snow and melt arrive at once | Apply catch-up through the budgeted queue over the next few seconds; compute it in one calculation, never tick by tick. Brand-new chunks get their starting snow from a worldgen feature that writes only to the chunk being generated, so fast travel shows no pop-in |
| Leaf litter fills the world | Litter is added every autumn | Cap litter per column; it decays in spring |
| A river through a snowy forest stays liquid and gets rain while the banks get snow | Rivers and beaches are thin biomes with mild oceanic profiles; vanilla marks only some of them frozen or snowy | Thin water biomes (river, beach, stony shore) take the temperature of the land beside them when it is colder, found from biomes in already-loaded chunks and cached per chunk; worldgen keeps the base climate. *(Done in task 5. Freezing rivers comes with Phase 2's ice.)* |
| Deserts and savannas never rain even in their wet season | Vanilla sets `has_precipitation: false` on them, and the client checks it before drawing rain | *Decided in task 5:* they stay dry as in vanilla, and their wet season shows in their colours (task 8). Tropical and monsoon biomes, which vanilla lets rain, get nothing in their dry season instead |
| `/weather`, sleeping or another mod fights Almanac's weather | Vanilla's weather can be changed from many places | Almanac notices any change it didn't make (vanilla's timers only count down) and steps back until that change runs out; the hold survives restarts |

### Plants and animals

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Crops grow twice or not at all | The mod’s heat-based growth and vanilla random-tick growth both run | Replace growth in the crop block’s random tick (one small mixin) and use a single catch-up formula for unloaded time |
| Mob spawns can’t change during play | Biome spawn lists are fixed when the world loads | Keep spawn lists, and filter or reweight each spawn attempt at runtime based on the current climate |
| Giant elite mobs get stuck | The scale attribute makes hitboxes and paths too big | Scale 1.5–2× at most; spawn only in open areas; despawn after a timeout |
| Animal variants don’t change in old herds | Variants are picked once at spawn | Fine as is: only new spawns follow the current climate |
| Migration is invisible | Wild animals never despawn, and passive spawning during play is rare | Show migration through bird flocks, a capped spring baby boom near players and scarce winter spawns |

### Survival and storage

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Spoiled food won’t stack and lags inventories | Each item gets a different age, and ticking every container is expensive | Store a creation day rounded to buckets (so items stack) and compute freshness only when the item is viewed or used; never tick containers. When stacks merge, the older date wins; recalculate a container’s contents when it’s opened |
| Room detection (cellars, greenhouses) is slow | Flood-filling rooms is expensive | Only check on demand, cap room size, and cache the result with a timeout (no hook catches every block change) |
| Body temperature is costly with many players | Searching nearby blocks for heat each tick | Update every second with a small-radius scan that skips chunk sections whose palette has no heat blocks (a place/break cache would miss pistons, explosions and fire) |

### Compatibility and performance

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Worldgen deadlocks or crashes with C2ME | Climate lookups run on worldgen threads or load unloaded chunks; another seasons mod hit a chunk-generation deadlock this way ([changelog](https://www.curseforge.com/minecraft/mc-mods/ecliptic-seasons/files/6664698)) | Climate math is pure and never loads chunks; during worldgen use the base climate only |
| Mixin clashes with Lithium | Both patch the same tick or AI methods | Inject at the specific block or entity method, never into tick dispatch; use MixinExtras; test with Lithium every release |
| Colour changes don’t appear, or blend wrong at biome edges with Sodium | Sodium caches chunk meshes and blends colours its own way | Re-mesh in batches when the tint changes enough; test biome borders with Sodium installed. *Task 8 uses only registered colour resolvers and tint sources and asks for rebuilds through vanilla's `setSectionRangeDirty`. Checked with Sodium 0.9.4 in task 10: colours and redraws work; Sodium blends Almanac's tints per block (like vanilla) rather than per vertex.* |
| Shader packs ignore seasonal sky colours | Iris shader packs draw their own sky | Accept it; grass, leaves, snow and gameplay still work. Optionally expose season values for shader packs to read |
| Custom drawing breaks on Vulkan | Direct OpenGL calls | Only use the game’s render pipelines and Fabric render events |
| Modded biomes behave oddly | They lack temperature tags | Auto-classify from temperature, downfall and tags; allow JSON overrides |
| A bad datapack JSON crashes the game | Typos in config files | Validate with codecs, log a clear error, fall back to defaults |

### Porting

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| 26.4 adds vanilla icicles and brittle ice that clash with ours | Two versions of the same thing | Keep icicles and thin ice behind a small interface so the 26.4 port swaps to vanilla blocks in one place |
| Every Minecraft update breaks rendering code | Rendering is the most-changed area each release ([Fabric blog](https://fabricmc.net/2026/09/15/263.html)) | Keep all rendering in the client package and prefer environment attributes, which are data and port easily |

## Build target: version and docs

**Build on Fabric for Minecraft 26.3, then port to 26.4 once the optimization mods catch up.** The 26.x line is by far the easiest for an AI to work on, and 26.3 is the newest version the main optimization mods already support.

**Why 26.x and not 1.21.x**

- **No obfuscation.** 26.1 was the first Minecraft version shipped without obfuscation, and it includes parameter names ([Fabric blog](https://fabricmc.net/2026/03/14/261.html), [Fabric docs](https://docs.fabricmc.net/26.2/develop/porting/mappings/)). Claude Code can read the real game source with real names instead of guessing through mappings.
- **One naming system.** Fabric stopped officially supporting its Yarn names, so everything (docs, Fabric API, the game) now uses Mojang’s official names ([Fabric blog](https://fabricmc.net/2026/03/14/261.html)). Older tutorials using names like `CreeperEntity` are outdated and should be ignored.
- **Simpler build.** The new `net.fabricmc.fabric-loom` Gradle plugin doesn’t remap Minecraft or mods, and dependencies use plain `implementation` instead of `modImplementation` ([Fabric docs](https://docs.fabricmc.net/develop/porting/next)).

**Why 26.3 and not 26.4 yet**

| Version | Released | Optimization mod support | Verdict |
| --- | --- | --- | --- |
| 26.4 “Deep Freeze” | Dec 8, 2026 ([Fabric blog](https://fabricmc.net/2026/12/08/264.html)); 26.4.1 since | As of 19 Dec 2026: Sodium 0.9.4, Lithium 0.27.1, Iris 1.12.5 (for 26.4.1), C2ME and ScalableLux alphas, Fabric API 0.170.0+26.4.1; Mod Menu 22 still a release candidate | Port after Phase 1 (see below) |
| **26.3 “Wilderness Bound”** | Sept 15, 2026 ([Fabric blog](https://fabricmc.net/2026/09/15/263.html)) | Sodium 0.9.4, Lithium, Iris, C2ME, ScalableLux, FerriteCore | **Phase 1 built here** |
| 26.2 | June 2026 | Mature | Older; adds nothing we need |
| 1.21.x | 2025 and earlier | Mature | Obfuscated; avoid |

**Worth knowing about 26.4 for later.** Deep Freeze adds vanilla icicles, brittle ice, a Freezing effect, Frostbite zombies and Ice Caves ([eXputer](https://exputer.com/news/games/minecraft-deep-freeze-update-december-8/)). When porting, swap our icicles, thin ice and cold effects to those vanilla versions and use Frostbite zombies in the winter elite event. Fabric API on 26.4 also adds datapack biome modifiers ([Fabric blog](https://fabricmc.net/2026/12/08/264.html)).

**Tooling for 26.3** ([Fabric blog](https://fabricmc.net/2026/09/15/263.html))

- At 26.3’s release Fabric recommended Loom 1.17 and Gradle 9.6.0. The project uses the latest stable versions that support 26.3: Loom 1.20.2, Gradle 9.9.4, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.3 (Dec 2026). The exact versions live in `gradle.properties`.
- Java 25 for Gradle; IntelliJ IDEA 2025.3 or newer if using IntelliJ ([Fabric blog](https://fabricmc.net/2026/03/14/261.html)).

**Rendering warning.** Since 26.2, players can switch the game to an experimental Vulkan backend, with OpenGL planned for removal later ([Fabric blog](https://fabricmc.net/2026/06/15/262.html)). The mod must never call OpenGL directly; all custom drawing (aurora, harvest moon, HUD) goes through Minecraft’s own rendering APIs and Fabric’s render events.

**26.3 changes that touch this mod** ([Fabric blog](https://fabricmc.net/2026/09/15/263.html))

- Fabric’s tillable and flattenable block registries were removed in favor of vanilla block transformers. Use those for “frozen ground can’t be tilled.”
- A new fluid flow callback fires when fluids spread, useful for floods and frozen waterfalls.
- Input moved from GLFW to SDL, so no hardcoded GLFW key constants.

**Docs and sources Claude Code should use, in this order**

1. **The decompiled game source**, generated by Loom (`./gradlew genSources`). Ground truth for any vanilla behavior.
2. **[Fabric Docs](https://docs.fabricmc.net/)**, picking the newest version in the site’s version menu. Key pages: [Data Attachments](https://docs.fabricmc.net/develop/data-attachments) (per-chunk and per-player data that saves and syncs), events, networking, commands, data generation, rendering, GameTest.
3. **Fabric blog version posts** for what changed in each version: [26.1](https://fabricmc.net/2026/03/14/261.html), [26.2](https://fabricmc.net/2026/06/15/262.html), [26.3](https://fabricmc.net/2026/09/15/263.html), [26.4](https://fabricmc.net/2026/12/08/264.html).
4. **Fabric API source and Javadocs** on GitHub (FabricMC/fabric), on the 26.3 branch.
5. **The Minecraft Wiki** for vanilla mechanics (snow layers, frosted ice, mob variants, data components).

## Roadmap

Build the engine first and release early: Phase 1 alone is a full-looking seasons mod, and every later phase plugs into the same engine.

The original roadmap diagram didn’t survive export; these are the phases.

**Phase 0 – Setup and verification.** Corrected docs, project skeleton, config skeleton, tick-time logger, test setup, and `docs/API_NOTES.md` with verified 26.3 APIs.

**Phase 1 – Seasons you can see (first release).** Calendar with its own day counter; climate core with year personalities; biome auto-classification; debug tools; Almanac as the weather authority, with rain or snow by climate; the year timeline for sky, fog and sound; day length through the clock rate; seasonal colours; config screen and presets.

**Phase 2 – The world reacts.** Budgeted block-change queue and chunk catch-up; snow build-up and melt; the thin-ice block; leaf litter and dry grass; crops by temperature with frost damage; simple greenhouses; the Weather Station.

**Phase 3 – Living world.** Climate-based spawns and animal variants; dormancy, bees and breeding season; seasonal hostile mobs and raid season; fishing tables and salmon runs; the Almanac item; advancements.

**Phase 4 – Survival.** Body temperature, armor insulation and wet clothes; cellars and icehouses; spoilage. The Survival and Hardcore presets become meaningful here.

**Phase 5 – Society and spectacle.** Villager schedules, outfits and prices; festivals; elite mobs; folklore hints; aurora and harvest moon; the year recap.

**Later or cut:** regional weather fronts, planet mode, water-raising floods, Nether and End cycles, wind affecting projectiles, Iris integration, server season vote.

Each phase ships as a working update, so players and testers can give feedback before the next layer goes on.

## Instructions for Claude Code

This section is written for Claude Code. Everything above is the design; this is how to build it.

### Setup

Done in Dec 2026: this doc is `docs/DESIGN.md`, the companion `CLAUDE.md` is in the repo root, and the project skeleton (split client and common sources) is in place. To continue, open the folder in Claude Code and say: *“Read CLAUDE.md and docs/DESIGN.md, then start the next task.”*

### Rules

- **Stack:** Java 25, Fabric Loader + Fabric API only, Minecraft 26.3, Mojang’s official names. Ignore tutorials that use Yarn names or `modImplementation`.
- **No other dependencies.** Not even config libraries. Config is a JSON file plus an in-game config screen built from vanilla widgets. Ask before adding any library.
- **Check before coding.** Read the decompiled vanilla source and the Fabric Docs for any API before using it. Never guess method names.
- **Prefer, in order:** Fabric API events and hooks → data attachments, data components, tags and datapack JSON → small mixins. Every mixin gets one line in `MIXINS.md` saying why it exists. No `@Overwrite`; use the MixinExtras injectors that come with Fabric Loader so other mods can patch the same spot.
- **Keep the climate math pure.** The climate engine lives in its own package with no Minecraft classes, so it’s thread-safe and can be unit-tested fast.
- **Performance rules:** no per-tick scans of the world; every block-changing system goes through the budgeted queue; never load or generate chunks to do seasonal work; never write to the world off the main thread; never call OpenGL directly (the game can run on Vulkan).
- **Client/server split:** rendering, colours, HUD and sounds live in the client source set. The mod must run on a dedicated server.
- **Art:** reuse vanilla textures, models and sounds by their resource IDs. Never copy vanilla asset files into the mod. The three new textures (Weather Station, Almanac, bird particle) are generated by a script in `tools/textures/` so they can be redrawn.
- **Everything toggleable.** Each feature has a config switch and is covered by the presets.
- **Data-driven.** Crop, biome, animal, event and festival settings live in JSON under `data/<namespace>/almanac/<kind>/` (for example `data/minecraft/almanac/biome_profiles/plains.json`) so datapacks and other mods can override and extend them.
- **Work in small steps.** One task at a time, a git commit per task, and an entry in `CHANGELOG.md`.
- **Vanilla systems first.** Sky, fog, light, ambient particles, ambient sounds and the gameplay rules in *Using the newest vanilla systems* go through environment attributes, timelines and an `almanac:year` world clock, not custom rendering or mixins.
- **Check the risks table.** Before building any system, read its rows in *Risks and workarounds* and build the workaround in from the start.

### Suggested code layout

```
almanac/
  calendar/     season, sub-season, day, year; save and sync
  climate/      pure math: curves, lag, zones, microclimate, weather history
  world/        snow, ice, water, budgeted block-change queue, chunk catch-up
  farming/      crop growth by heat, frost, greenhouses
  ecology/      spawn weights, breeding, dormancy, migration
  survival/     body temperature, armor insulation, spoilage, rooms
  society/      villager schedules, prices, festivals
  events/       year personalities, weather events, elite mobs
  content/      Weather Station, Almanac item, commands
  config/       config file, presets, config screen
  client/       colours, sky effects, particles, HUD, sounds
```

### Phase 0 tasks: setup and verification

1. **Docs.** Apply the review decisions to this doc and `CLAUDE.md`. *(Done.)*
2. **Project skeleton.** Builds and loads on the client and a dedicated server, mod ID `almanac`, split client and common sources. *(Done: verified on a dedicated server and on the client.)*
3. **Config skeleton.** JSON config file with a preset and per-feature overrides. Every later feature adds its toggle here. *(Done.)*
4. **Tick-time logger.** Optional debug logging of average and worst server tick times, so every feature can be checked for spikes from the start. *(Done.)*
5. **Test setup.** JUnit for the pure climate code *(done)*; GameTest setup for server and client logic *(done: server GameTests run in `./gradlew build`; client GameTests run with `./gradlew runClientGameTest`, or `tools/client-tests-headless.sh` without a screen, and can take screenshots)*.
6. **API notes.** Run `./gradlew genSources` and write `docs/API_NOTES.md`: verified 26.3 classes and methods for environment attributes, world clocks, timelines, data attachments, colour providers, render and HUD events, commands, biome temperature, weather and GameTest. Check it before reading the source, and add to it whenever something new is verified. *(Done: first pass covers what Phase 1 needs.)*

### Phase 1 tasks, in order

1. **Calendar.** Almanac’s own day counter (one day per overworld day rollover; sleeping counts as one day; `/time set` doesn’t change the season) → year, season, sub-season and day. Save it with the world, sync to clients, add `/almanac date`. *(Done: tested on a dedicated server. The date persists across restarts, the year rolls over, backward `/time set` is ignored, and a multi-day skip counts as one day. Covered by server GameTests and a client GameTest that checks the date reaches the client.)*
2. **Climate core.** Pure-Java seasonal curve with lag, climate zones, latitude, altitude, day/night swing and year personalities, with unit tests. *(Done: see “How the climate core works” under the climate engine. 42 unit tests. Nothing in the game reads it yet; biome profiles and the debug tools connect it.)*
3. **Biome profiles.** Auto-classify every biome (vanilla or modded) from temperature, downfall and tags into a climate zone; JSON overrides. *(Done: see “Biome profiles” under the climate engine. Hand-tuned JSON for all 56 vanilla overworld biomes, datapack profiles merged field by field, the table synced to clients on join and after `/reload`, and `/almanac biome`. Covered by unit tests, server GameTests and the client GameTest; checked on a dedicated server with a test datapack containing good and broken files.)*
4. **Debug tools.** `/almanac here` prints the full climate breakdown; extra lines on the F3 screen; a command to fast-forward days. *(Done: see “Tooling and presets”. `/almanac here`, two F3 lines, `/almanac fastforward`, and the climate settings (climate seed and year-variation strength) synced to clients. Covered by unit tests, server GameTests (including a three-day fast-forward that must land on the same time of day) and the client GameTest, which checks the client's climate matches the server's and screenshots the F3 lines. Checked on a dedicated server, including a server killed mid fast-forward.)*
5. **Weather authority.** A daily weather schedule from the climate engine applied to vanilla weather, a daily weather log, and rain vs snow by climate through the biome-temperature mixin (see *Review decisions* #1 and #3). *(Done: see “Weather authority” under the climate engine. A four-slot daily plan with Markov rain spells and wind, applied to vanilla's weather with `/weather`, sleep and the game rule respected; a 1,024-day log; rain, snow or nothing by Almanac's temperature through three wrapping mixins, with dry seasons and rivers that follow colder land. Covered by unit tests, server GameTests (the plan applied; `/weather`, another mod and waking up each taking over and handing back; the game rule; rivers beside snowy plains) and the client GameTest, which checks the client draws the snow the server decides and screenshots it. Checked on a dedicated server, including a `/weather clear 3d` that survived a restart.)*
6. **Year timeline.** The `almanac:year` world clock and one-year timelines for sky, fog, light and ambient sound. *(Done: see “Year timeline” under the vanilla systems. A standard-year clock kept in step with the calendar, following the overworld clock's rate and pause; a timeline in `#minecraft:in_overworld` for stars, sunrises, sky, fog, clouds, sunlight and summer-only firefly song; switched off at once through a synced setting and one mixin. Covered by unit tests, server GameTests (the clock in step after rollovers, skipped days, `/almanac date`, fast-forward and `/time pause`; winter stars over 1.5× summer's; fireflies quiet in winter; vanilla values back when switched off) and the client GameTest, which checks the client's clock and stars match the server's and screenshots winter and summer stars and summer and autumn sunsets. Checked on a dedicated server with `/time of almanac:year`.)*
7. **Day length.** Longer summer days and winter nights through the overworld clock’s rate. *(Done: see “Day length” under the calendar. The day and night halves of the clock run at rates that keep 24,000 game ticks a day, following 45° latitude (8.6 to 15.4 hours of daylight) scaled by `calendar.dayLengthStrength`; one clock-rate controller combines the day length, `/time rate` and fast-forward. Covered by unit tests, server GameTests (midsummer day and night rates, midwinter, `/time rate` kept, fast-forward landing and handing back) and the client GameTest (the client's clock rate matches the server's). Checked on a dedicated server, including a crash in the middle of a fast-forward.)*
8. **Seasonal colours.** Grass, foliage per tree type, water and sky tint, with staggered chunk re-meshing. *(Done: see “Seasonal colours” under visuals. Grass, eight kinds of leaves and water follow each biome's warmth, wet and dry seasons and frost, with autumn colours per tree type and grove-by-grove timing; registered colour resolvers and tint sources, no mixins; the world redrawn nearest-first over two seconds only when colours have moved enough. Sky tint came with task 6. Covered by unit tests and the client GameTest, which plants oak, birch, dark oak and spruce by a pond, checks the colours in summer, late autumn and winter and with the feature off, and screenshots each season. Checked on a dedicated server, and with Sodium and Iris in task 10.)*
9. **Config screen and presets.** In-game config screen built from vanilla widgets; Scenery/Cozy/Survival/Hardcore presets filled in. *(Done: see “Config screen and presets” and “Presets” under tooling. An **Almanac...** button on vanilla's Options screen opens a vanilla-widget screen with the preset, a switch per feature and sliders; Done saves and, in single player or LAN, applies at once (season length and synced settings included). World settings are locked on someone else's server. Scenery now leaves the weather to vanilla; the preset plan for every later feature is in the table. `/almanac config` and `/almanac config reload` for servers. 163 unit tests; the server sequence reloads the config; the client test drives the screen like a player. Tested on a dedicated server.)*
10. **Performance check.** Run a fast-forwarded year on a dedicated server and log tick times. Then repeat with whichever of Sodium, Lithium, ScalableLux, C2ME, FerriteCore, ModernFix and Iris have a build for the target version, in a separate test setup (never as real dependencies), and fix any conflicts. *(Done: see “Year benchmark and compatibility” under tooling. `tools/benchmark-year.sh` fast-forwards a year on 441 force-loaded chunks with rain all year: 4.36 ms a tick with every feature on against 4.27 ms with all off, no tick over 21 ms; 3.34 ms with Lithium, C2ME, ScalableLux and FerriteCore. `-Pcompat` loads the pinned optimization mods in any run; all client GameTests pass with Sodium and Iris, and the server GameTests with the server-side mods. No conflicts to fix. ModernFix has no 26.3 build.)*

**Phase 1 is complete and released as Almanac 1.0.0 for Minecraft 26.3 (19 Dec 2026, MIT license).**

Phases 2–5 follow the roadmap above, one feature at a time.

**Porting to 26.4:** reassess after Phase 1. If Sodium has a 26.4 build by then, port before Phase 2’s ice and cold work, so the mod doesn’t build icicles, thin ice and a freezing effect that 26.4 provides in vanilla. *(Reassessed 19 Dec 2026: Sodium, Lithium and Iris have 26.4 builds. The owner chose to release 1.0.0 on 26.3 first, then port to 26.4 as the next task, before Phase 2.)*

### Definition of done for any feature

- It can be turned off in config, and it’s described in `docs/DESIGN.md`.
- It has a unit test or GameTest.
- It works on a dedicated server and in single player.
- It causes no measurable tick-time spike in the year-long benchmark.
- It looks right with Sodium installed.

## Open questions

- [ ] Final mod name and mod ID. Check that “Almanac” isn’t taken on Modrinth and CurseForge.
- [ ] Default season length (24, 28 or 32 days)?
- [ ] Planet mode (latitude by Z coordinate) on or off by default?
- [ ] Survival layer (body temperature, spoilage) on by default, or opt-in through the Survival preset? (As built, opt-in: Cozy is the default preset.)
- [x] When to port to 26.4: reassess after Phase 1 (see *Phase 1 tasks*).
- [ ] License: open source (like MIT) or all rights reserved?
- [ ] Publish on Modrinth, CurseForge, or both?
- [ ] Should vanilla clients be able to join? (Currently no: custom blocks and items need the mod on both sides.)
- [x] Optional Mod Menu button (a compile-only soft integration), or config only through a command or keybind? Both: vanilla's Options screen has an Almanac... button, and Mod Menu's list has a config button when Mod Menu is installed (approved Dec 2026).
- [ ] Java package name (currently `io.github.bokoehler.almanac`).

## Sources

- Real seasons: [Seasonal lag (Wikipedia)](https://en.wikipedia.org/wiki/Seasonal_lag), [EarthSky](https://earthsky.org/earth/why-isnt-the-longest-day-of-the-year-the-hottest-day), [Tropical climate (Wikipedia)](https://en.wikipedia.org/wiki/Tropical_climate), [Met Office on monsoons](https://www.metoffice.gov.uk/blog/2025/met-office-explains-what-are-monsoons), [UCAR on monsoons](https://scied.ucar.edu/docs/about-monsoons), [IPCC AR4 on phenology](https://archive.ipcc.ch/publications_and_data/ar4/wg2/en/ch1s1-3-5-1.html), [USGS green wave](https://usgs.gov/news/science-snippet/early-deer-and-late-ones-get-herbs)
- Games: [Don’t Starve wiki](https://dontstarve.wiki.gg/wiki/Seasons/DST), [Stardew Valley wiki](https://stardewvalleywiki.com/Season), [Vintage Story wiki](https://wiki.vintagestory.at/Food_preservation/en)
- Performance: [Sodium 0.6 release notes](https://modrinth.com/mod/sodium/version/SzAjFUSx), [example Fabric performance stack](https://modrinth.com/modpack/superior-performance)
- Build target: [Fabric for 26.1](https://fabricmc.net/2026/03/14/261.html), [Fabric for 26.2](https://fabricmc.net/2026/06/15/262.html), [Fabric for 26.3](https://fabricmc.net/2026/09/15/263.html), [Fabric for 26.4](https://fabricmc.net/2026/12/08/264.html), [Fabric Docs: migrating mappings](https://docs.fabricmc.net/26.2/develop/porting/mappings/), [Fabric Docs: Data Attachments](https://docs.fabricmc.net/develop/data-attachments), [Sodium for 26.3](https://modrinth.com/version/2MZWfUts), [Deep Freeze overview](https://exputer.com/news/games/minecraft-deep-freeze-update-december-8/)
- Vanilla systems: [Java 1.21.11 changelog (environment attributes, timelines)](https://www.minecraft.net/article/minecraft-java-edition-1-21-11), [26.1 snapshot 3 (world clocks)](https://www.minecraft.net/article/minecraft-26-1-snapshot-3), [26.1 pre-release 1](https://www.minecraft.net/article/minecraft-26-1-pre-release-1), [26.2 release notes](https://feedback.minecraft.net/hc/en-us/articles/46690753273997-Minecraft-Java-Edition-26-2), [26.3 snapshot 1](https://minecraft.net/en-us/article/minecraft-26-3-snapshot-1), [environment attribute list](https://wiki.ronlab.site/content/minecraftwiki_en_all_maxi_2025-11/Environment_attribute)
