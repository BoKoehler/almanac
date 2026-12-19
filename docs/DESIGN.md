# The ultimate Minecraft seasons mod: design log

Dec 19, 2026 · @Lowell Keohler

## Project brief

**Almanac** (working title) aims to be the most in-depth seasons mod for Minecraft: the most features, the most dynamic world, and still fast. This doc holds everything decided so far, and the last sections tell Claude Code how to build it.

**Hard requirements**

1. **Standalone.** No required dependencies besides Fabric Loader and Fabric API. No features that depend on other mods.
2. **Fully optimized.** No lag spikes on season change, nothing ticking in unloaded chunks, and every heavy system budgeted and toggleable.
3. **Works with the main Fabric optimization mods:** Sodium, Lithium, ScalableLux, C2ME, FerriteCore, ModernFix and Iris. Tested with them installed.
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
- **How Almanac uses them:** an `almanac:year` world clock with one-year timelines for the smooth global parts (sky tint, sunrise colour, star brightness, fog). Then a code-side attribute source feeds the climate engine’s per-zone, per-year values on top. Claude Code should read the attribute system in the game source to find the cleanest hook.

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
- Day length changes with season and latitude. Long summer evenings, short winter days, and midnight sun and polar night near the poles.
- **Climate zones decide the calendar.** Temperate gets four seasons; tropical gets wet/dry; monsoon biomes get a dramatic wet burst; deserts get a short rainy season; polar gets a long night.
- **Planet mode (optional).** Latitude follows the Z axis, with an equator, tropics and poles, and flipped seasons in the south. Normal worlds use biome-based zones instead.
- Real-calendar sync option for servers.
- Harvest moon in autumn: the vanilla moon drawn larger and warmer, with a crop bonus that night.

### Climate engine (the core)

- Temperature = biome base + lagged seasonal curve + latitude + altitude + time of day + weather + microclimate.
- **Seasonal lag.** Coldest weeks fall in mid-to-late winter, hottest in mid-to-late summer. Coastal biomes lag more and swing less; deserts swing hard day to night.
- **Microclimates.** Sky exposure, shelter from wind, canopy cover, nearby water, cave depth (caves stay a constant temperature), heat sources, and sun-facing slopes all shift the local number.
- **Year personalities.** Each year rolls traits like *mild winter, brutal winter, wet spring, drought summer, late frost, early snow*. Hints show up ahead of time through villager folklore, animal behavior and the almanac.
- **Regional weather fronts.** Storms move across the map instead of raining everywhere at once.
- **Wind** with direction and strength, affecting particles, fire spread and snow drifts.

### Weather and events

| Season | Events |
| --- | --- |
| Spring | Thunderstorms, snowmelt floods, mud season, late frosts, pollen (spore blossom particles), rainbows drawn in the sky after rain |
| Summer | Heat waves, droughts, wildfires (lightning ignites dry grass), desert dust storms, monsoon bursts, fireflies |
| Autumn | Morning fog, gales that strip leaves into leaf litter, first frost, harvest moon |
| Winter | Blizzards (whiteout, wind pushback), ice storms that glaze blocks, cold snaps, aurora drawn in the sky, sparkle particles on clear frozen mornings |

### Snow, ice and water

- **Snow depth builds over the winter** using vanilla snow layers, then full snow blocks. Drifts deeper than that turn to powder snow you sink into and freeze in.
- Leather boots let you walk on powder snow (a vanilla rule), so winter boots matter. Paths you walk often pack down a layer.
- **Melt order makes sense.** Sun-facing slopes and areas near heat melt first; rain on snow melts it fast; shaded north sides keep snow into spring.
- Meltwater raises rivers and causes spring floods; thawed ground turns to vanilla mud for a while.
- **Ice thickens in stages.** Lakes freeze from the shore inward over days: frosted ice that cracks under you, then ice, then packed ice. Fall through the thin stuff.
- Ice fishing through holes with the vanilla rod.
- **Ice harvesting.** Mine ice in winter to stock an icehouse that keeps food cold into summer.
- Icicles on overhangs that break and fall (dripstone shape, ice texture). Frozen waterfalls turn to ice.
- Frozen ground can’t be tilled and digs slower in deep winter.
- Droughts dry out farmland, swap grass for dry grass and lower rivers.
- Cauldrons left outside fill with rain and snow (vanilla) and freeze solid in winter.

### Plants and farming

- **Crops grow by heat, not by season label.** Each crop has a temperature range, frost tolerance and water need. Growth adds up by “growing degree days,” so a warm spring speeds everything up.
- **Frost nights damage crops.** Protect them with a roof, glass, a heat source nearby, or a heated greenhouse.
- **Winter wheat.** Wheat planted in autumn overwinters and gives a bigger spring harvest. Same item, just a planting-season bonus.
- **Some seeds need a cold spell.** Saplings and flowers planted in autumn sprout in spring, so winter has a job.
- Sweet berries and glow berries fruit only in season. Oak leaves drop apples in autumn.
- **Deciduous trees turn** gold, red and brown through autumn, then drop vanilla leaf litter you can rake and compost.
- Seasonal forage with vanilla items: wildflower and petal blooms in spring, wild melons and berries in summer, mushroom flushes after autumn rain, wild pumpkins in fall.
- Beekeeping: bees stay in the hive in the cold and only make honey while flowers bloom.
- Greenhouses detected as real rooms (glass, sealed, heated) instead of a special block.

### Animals and ecology (vanilla mobs)

- **Breeding seasons.** Farm animals breed best in spring; babies appear in the wild then too.
- **Climate variants.** Cold and warm cow, pig and chicken variants spawn based on the current temperature, not just the biome.
- Sheep sheared in winter give extra wool.
- **Migration.** Wild animal spawns drift toward warmer biomes in winter; bird flocks pass overhead in autumn and spring **(new art)**.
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
- Cold uses the vanilla freezing effect and frosty screen edges. Heat gets a warm vignette drawn in code, extra hunger drain and slower mining.
- **Armor has insulation.** Leather is the warmest (and dyeable for a winter look). Metal armor gets cold in winter and hot in summer, so you think about what you wear.
- Warmth from campfires, fireplaces, torches, lanterns and hot food like stews; cooling from melons, water and shaded rooms.
- Breath clouds when it’s cold (vanilla white particles).
- Temperature gauge on the HUD, drawn in code.

### Food and storage

- **Spoilage (optional).** Food shows a freshness bar and tooltip, decays faster when warm and slower when cold, and turns into rotten flesh when it’s gone.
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

- Smooth colour blending per biome **and per tree type**: birch goes gold, oak goes russet, dark oak goes deep red, spruce stays green.
- Morning frost as a pale tint on grass; leaves pale under fresh snow; leaf litter piling up under trees.
- Sky changes drawn in code: aurora, the harvest moon, sharper winter stars, hazy summer horizons, rainbows.
- Soundscapes from vanilla sounds: frog choruses in spring, bees and firefly bushes in summer, dry grass rustle in drought, wolf howls and cracking ice in winter.
- A season-change title on screen with a vanilla bell chime.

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

*Diagram: Every system reads one climate engine (climate engine · 6 inputs, 4 values, 6 consumers)*

The six inputs combine into four live numbers, and every gameplay system reads those numbers instead of checking the season’s name.

### Server performance

- **Deterministic weather history.** Each region’s daily weather is rolled from the seed and the year’s personality. A chunk that loads after 40 days away replays those 40 days in one quick calculation: snow depth = snowfall minus melt, crop growth = heat added up, ice thickness, and so on. Nothing ticks while unloaded, and no chunk is ever stuck in the wrong season.
- **Tiny per-chunk state.** Each chunk stores a last-updated timestamp and a few numbers (snow depth, ice stage) using Fabric’s data attachments. No big extra save data.
- **Cache climate coarsely, refine locally.** One climate value per chunk column. Block-level microclimate is only worked out where something cares: a crop, a player, a Weather Station.
- **Budgeted block changes.** Snow, ice, mud and leaf-litter changes go through a queue with a configurable per-tick cap near players, so a season change never causes a lag spike.
- **Own sparse sampling instead of random ticks.** Snow and melt don’t hook vanilla random ticking; the mod samples a few columns near each player on its own schedule.
- **Slow, staggered AI checks.** Animal behavior (dormancy, migration, packs) updates on a timer spread across entities, and ecology mostly works through spawn weights, which cost almost nothing.
- **Thread-safe math.** All climate functions are pure (same inputs, same answer, no world writes), so they’re safe to call from multithreaded chunk generation.

### Client performance

- Colour changes through standard colour providers. Chunks re-mesh in staggered batches, and only when the tint has shifted enough to notice, not every tick.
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
- Debug tools: `/almanac here` for a full climate breakdown, an F3 overlay, and a time-lapse command that fast-forwards a year.
- Automated tests that skip months and check snow, crops and animals end up where expected, plus a benchmark that runs a year on a server and logs tick times.
- Difficulty presets: **Scenery** (visuals only), **Cozy** (+ crops and weather), **Survival** (+ body temp, spoilage, ecology), **Hardcore** (everything, harsh tuning).

## Risks and workarounds

These are the things most likely to break, lag or simply not work, with the planned fix for each. Claude Code should treat this as a checklist when building each system.

### Calendar and time

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| `/time set` or sleeping resets or skips seasons | Some seasons mods tie the season to world time, so `/time set 0` jumps back to spring | Keep Almanac’s own day counter on the `almanac:year` clock, saved with the world; advance it once per day rollover; give it its own commands |
| Changing day length breaks things | Daylight farms, villager schedules, phantoms and time markers expect a 24,000-tick day | Never change the day’s tick length. Shift the sun angle and sky light visually through attributes, and optionally vary the overworld clock’s rate between day and night |
| Day length by latitude can’t be per-player | The overworld clock is global | In planet mode, change only what each player sees (sun angle, light colour) by position; keep the real clock global |
| Season desync on join | A client connects mid-season with no state | Sync calendar and year traits on join and on change (data attachments sync this) |

### Weather, snow and ice

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Rain shows on the client but snow forms on the server, or the reverse | Vanilla picks rain vs snow from biome temperature on each side | One shared, deterministic temperature function on client and server, fed the same synced state |
| Snow buries builds, crops, rails, redstone and torches | Layers pile up anywhere | Respect the `#cannot_support_snow_layer` tag; skip columns with crops, rails, redstone or player-placed blocks nearby; cap depth (config) |
| Melting removes snow that players placed | The game can’t tell mod snow from player snow | Store a tiny per-column counter of mod-placed layers in chunk data; only melt that many |
| Frosted ice melts by itself | Vanilla melts frosted ice in light | Small mixin: frosted ice checks the climate before melting |
| Freezing ruins farms and boats | Water sources freeze inside bases and fish farms | Freeze only still water with open sky, away from heat sources and covered areas; never freeze water players placed recently |
| Floods destroy terrain permanently | Placing water sources is hard to undo | Floods only raise existing river water by one block, tracked per chunk and removed in summer; off by default in Cozy |
| Catch-up lag when a chunk loads after a long time | Weeks of snow and melt arrive at once | Apply catch-up through the budgeted queue over the next few seconds; compute it in one calculation, never tick by tick |
| Leaf litter fills the world | Litter is added every autumn | Cap litter per column; it decays in spring |

### Plants and animals

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Crops grow twice or not at all | The mod’s heat-based growth and vanilla random-tick growth both run | Replace growth in the crop block’s random tick (one small mixin) and use a single catch-up formula for unloaded time |
| Mob spawns can’t change during play | Biome spawn lists are fixed when the world loads | Keep spawn lists, and filter or reweight each spawn attempt at runtime based on the current climate |
| Giant elite mobs get stuck | The scale attribute makes hitboxes and paths too big | Scale 1.5–2× at most; spawn only in open areas; despawn after a timeout |
| Animal variants don’t change in old herds | Variants are picked once at spawn | Fine as is: only new spawns follow the current climate |

### Survival and storage

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Spoiled food won’t stack and lags inventories | Each item gets a different age, and ticking every container is expensive | Store a creation day rounded to buckets (so items stack) and compute freshness only when the item is viewed or used; never tick containers |
| Room detection (cellars, greenhouses) is slow | Flood-filling rooms is expensive | Only check on demand, cap room size, cache the result, and recheck only when a block inside the room changes |
| Body temperature is costly with many players | Searching nearby blocks for heat each tick | Update every second, and use a per-chunk cache of heat-source positions updated when blocks are placed or broken |

### Compatibility and performance

| Problem | Why it happens | Workaround |
| --- | --- | --- |
| Worldgen deadlocks or crashes with C2ME | Climate lookups run on worldgen threads or load unloaded chunks; another seasons mod hit a chunk-generation deadlock this way ([changelog](https://www.curseforge.com/minecraft/mc-mods/ecliptic-seasons/files/6664698)) | Climate math is pure and never loads chunks; during worldgen use the base climate only |
| Mixin clashes with Lithium | Both patch the same tick or AI methods | Inject at the specific block or entity method, never into tick dispatch; use MixinExtras; test with Lithium every release |
| Colour changes don’t appear, or blend wrong at biome edges with Sodium | Sodium caches chunk meshes and blends colours its own way | Re-mesh in batches when the tint changes enough; test biome borders with Sodium installed |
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
| 26.4 “Deep Freeze” | Dec 8, 2026 ([Fabric blog](https://fabricmc.net/2026/12/08/264.html)) | No Sodium build found yet | Port later |
| **26.3 “Wilderness Bound”** | Sept 15, 2026 ([Fabric blog](https://fabricmc.net/2026/09/15/263.html)) | Sodium 0.9.3 beta out ([Modrinth](https://modrinth.com/version/2MZWfUts)) | **Start here** |
| 26.2 | June 2026 | Mature | Older; adds nothing we need |
| 1.21.x | 2025 and earlier | Mature | Obfuscated; avoid |

**Worth knowing about 26.4 for later.** Deep Freeze adds vanilla icicles, brittle ice, a Freezing effect, Frostbite zombies and Ice Caves ([eXputer](https://exputer.com/news/games/minecraft-deep-freeze-update-december-8/)). When porting, swap our icicles, thin ice and cold effects to those vanilla versions and use Frostbite zombies in the winter elite event. Fabric API on 26.4 also adds datapack biome modifiers ([Fabric blog](https://fabricmc.net/2026/12/08/264.html)).

**Tooling for 26.3** ([Fabric blog](https://fabricmc.net/2026/09/15/263.html))

- Loom 1.17, Gradle 9.6.0, Fabric Loader 0.19.5 or newer, latest Fabric API for 26.3.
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

*Diagram: Five phases, each playable on its own (roadmap · 5 phases)*

Each phase ships as a working update, so players and testers can give feedback before the next layer goes on.

## Instructions for Claude Code

This section is written for Claude Code. Everything above is the design; this is how to build it.

### Setup

1. Export this doc as Markdown and save it in the repo as `docs/DESIGN.md`.
2. Put the companion `CLAUDE.md` file (sent as almanac-claude-instructions.md; rename it) in the repo root. Claude Code reads it automatically every session.
3. Generate the starting project with the official Fabric template generator for Minecraft 26.3, with split client and common sources.
4. Open the folder in Claude Code and say: *“Read CLAUDE.md and docs/DESIGN.md, then start Task 1.”*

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
- **Data-driven.** Crop, biome, animal, event and festival settings live in JSON under `data/almanac/` so datapacks can override them.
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

### Phase 1 tasks, in order

1. **Project skeleton.** Template project builds, loads in the client and on a dedicated server, with an empty config and the `almanac` mod ID.
2. **Calendar.** Turn world time into year, season, sub-season and day. Save it with the world, sync to clients, add `/almanac date`.
3. **Climate core.** Pure-Java seasonal curve with lag, climate zones, latitude, altitude and day/night swing, with unit tests.
4. **Biome profiles.** Auto-classify every biome (vanilla or modded) from temperature, downfall and tags into a climate zone; JSON overrides.
5. **Debug tools.** `/almanac here` prints the full climate breakdown; extra lines on the F3 screen; a command to fast-forward days.
6. **Day length.** Longer summer days and winter nights, by latitude.
7. **Seasonal colours.** Grass, foliage per tree type, water and sky tint, with staggered chunk re-meshing.
8. **Config and presets.** Config file, in-game config screen, Scenery/Cozy/Survival/Hardcore presets.
9. **Performance check.** Run a fast-forwarded year on a dedicated server and log tick times. Then repeat with Sodium, Lithium, ScalableLux, C2ME, FerriteCore, ModernFix and Iris in a separate test setup (never as real dependencies) and fix any conflicts.

Phases 2–5 follow the roadmap above, one feature at a time.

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
- [ ] Survival layer (body temperature, spoilage) on by default, or opt-in through the Survival preset?
- [ ] When to port to 26.4: as soon as Sodium ships for it, or after Phase 1?
- [ ] License: open source (like MIT) or all rights reserved?
- [ ] Publish on Modrinth, CurseForge, or both?

## Sources

- Real seasons: [Seasonal lag (Wikipedia)](https://en.wikipedia.org/wiki/Seasonal_lag), [EarthSky](https://earthsky.org/earth/why-isnt-the-longest-day-of-the-year-the-hottest-day), [Tropical climate (Wikipedia)](https://en.wikipedia.org/wiki/Tropical_climate), [Met Office on monsoons](https://www.metoffice.gov.uk/blog/2025/met-office-explains-what-are-monsoons), [UCAR on monsoons](https://scied.ucar.edu/docs/about-monsoons), [IPCC AR4 on phenology](https://archive.ipcc.ch/publications_and_data/ar4/wg2/en/ch1s1-3-5-1.html), [USGS green wave](https://usgs.gov/news/science-snippet/early-deer-and-late-ones-get-herbs)
- Games: [Don’t Starve wiki](https://dontstarve.wiki.gg/wiki/Seasons/DST), [Stardew Valley wiki](https://stardewvalleywiki.com/Season), [Vintage Story wiki](https://wiki.vintagestory.at/Food_preservation/en)
- Performance: [Sodium 0.6 release notes](https://modrinth.com/mod/sodium/version/SzAjFUSx), [example Fabric performance stack](https://modrinth.com/modpack/superior-performance)
- Build target: [Fabric for 26.1](https://fabricmc.net/2026/03/14/261.html), [Fabric for 26.2](https://fabricmc.net/2026/06/15/262.html), [Fabric for 26.3](https://fabricmc.net/2026/09/15/263.html), [Fabric for 26.4](https://fabricmc.net/2026/12/08/264.html), [Fabric Docs: migrating mappings](https://docs.fabricmc.net/26.2/develop/porting/mappings/), [Fabric Docs: Data Attachments](https://docs.fabricmc.net/develop/data-attachments), [Sodium for 26.3](https://modrinth.com/version/2MZWfUts), [Deep Freeze overview](https://exputer.com/news/games/minecraft-deep-freeze-update-december-8/)
- Vanilla systems: [Java 1.21.11 changelog (environment attributes, timelines)](https://www.minecraft.net/article/minecraft-java-edition-1-21-11), [26.1 snapshot 3 (world clocks)](https://www.minecraft.net/article/minecraft-26-1-snapshot-3), [26.1 pre-release 1](https://www.minecraft.net/article/minecraft-26-1-pre-release-1), [26.2 release notes](https://feedback.minecraft.net/hc/en-us/articles/46690753273997-Minecraft-Java-Edition-26-2), [26.3 snapshot 1](https://minecraft.net/en-us/article/minecraft-26-3-snapshot-1), [environment attribute list](https://wiki.ronlab.site/content/minecraftwiki_en_all_maxi_2025-11/Environment_attribute)
