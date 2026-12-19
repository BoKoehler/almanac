# Almanac

A seasons mod for Minecraft 26.3 (Fabric). One climate engine works out temperature, moisture, wind and daylight everywhere. Weather, the sky, day length and plant colours follow it today; snow, ice, crops, animals and survival will in later versions. The design and roadmap are in [`docs/DESIGN.md`](docs/DESIGN.md).

## Status

**Version 1.0.0**, for Minecraft 26.3 (Fabric). This is Phase 1 of the roadmap, "seasons you can see":

- **A seasonal calendar** (`/almanac date`): spring, summer, autumn and winter, each 28 days by default. Sleeping counts as one day and `/time set` never changes the season.
- **A climate engine** gives every biome, including modded ones, its own temperature, rain and daylight through the year, and each year its own character (a mild winter, a wet spring, a drought). `/almanac here` and the F3 screen show it live.
- **Planned weather:** rain comes in spells, storms mostly on summer afternoons, and rain turns to snow wherever it's below freezing, from plains on winter nights to mountain tops. Jungles get a dry season.
- **Seasonal sky:** starrier winter nights, a crisper winter blue, deeper orange autumn sunsets, and firefly bushes that sing only in the warm months.
- **Longer summer days, shorter winter ones** (15.4 and 8.6 hours of daylight at the solstices), while every day still takes 20 minutes.
- **Grass, leaves and water change colour** with each biome's own seasons: russet oaks, golden birches and red dark oaks in autumn, brown leaves in winter, fresh green in spring.
- **Settings in game:** Options → **Almanac...** (or Mod Menu, if installed) with Scenery, Cozy, Survival and Hardcore presets and a switch for every feature.
- **No lag:** a whole fast-forwarded year costs about as much tick time as having Almanac's features off. Tested with Lithium, C2ME, ScalableLux, FerriteCore, Sodium and Iris.

Snow that piles up, crops by season, animals, body temperature and villagers come in later versions; see the roadmap in [`docs/DESIGN.md`](docs/DESIGN.md). Almanac is released under the [MIT license](LICENSE).

## Play-testing on your PC

### Option 1: use the built jar in your normal Minecraft

GitHub builds the mod on every push. To get the jar:

1. Sign in to GitHub and open the repo's **Actions** tab.
2. Click the newest run with a green check.
3. Under **Artifacts** at the bottom of the page, click **almanac-mod**. You get a zip; unzip it to get `almanac-<version>.jar`.

Then install it:

1. Install Fabric Loader for Minecraft 26.3 with the installer from https://fabricmc.net/use/installer/.
2. Download Fabric API for 26.3 from https://modrinth.com/mod/fabric-api.
3. Put the Fabric API jar and `almanac-<version>.jar` in your `.minecraft/mods` folder.
4. Start the Fabric 26.3 profile in the Minecraft launcher.

The same two jars go in the `mods` folder of a Fabric 26.3 server.

### Option 2: run from source

Needs a Java 25 JDK (for example Temurin from https://adoptium.net) and Git.

```bash
git clone https://github.com/bokoehler/almanac.git
cd almanac
./gradlew runClient
```

On Windows, use `gradlew.bat runClient` instead of `./gradlew runClient`. The first run downloads Minecraft and takes a few minutes. Other useful tasks:

- `./gradlew build` builds the jar into `build/libs/` and runs the unit tests and the server GameTests.
- `./gradlew runClientGameTest` opens the game and runs the client GameTests (screenshots go to `build/run/clientGameTest/screenshots/`). Without a screen, use `tools/client-tests-headless.sh`.
- `./gradlew runServer` starts a dedicated server in `run/` (accept the Minecraft EULA in `run/eula.txt` first).
- `./gradlew genSources` decompiles Minecraft so you (or Claude Code) can read the vanilla source.

### Performance and compatibility checks

- `tools/benchmark-year.sh` fast-forwards a whole year on a test server (a new world in `build/run/benchmark`, 441 chunks kept loaded, rain all year) and prints server tick times. `--features off` gives the baseline with every Almanac feature off; `--help` lists the other options. It needs Bash, so on Windows run it from Git Bash or WSL.
- Add `-Pcompat` to any run task to load the optimization mods pinned in `tools/compat-mods.txt` (Lithium, C2ME, ScalableLux and FerriteCore; client runs also get Sodium and Iris). They are downloaded into `build/compat-mods/` and checked against their SHA-512 hashes. They are never dependencies of Almanac. For example: `./gradlew runClient -Pcompat`, or `tools/benchmark-year.sh --compat`.

## Config

**In game:** Options → **Almanac...** (from the title screen or the pause menu), or the config button next to Almanac in [Mod Menu](https://modrinth.com/mod/modmenu) if you have it (optional). Pick a preset, click a feature to switch it (the first click always changes what happens; a third click goes back to following the preset), and move the sliders. Hover over anything for an explanation. Done or Escape saves, and in single player (or a world you opened to LAN) the changes apply at once. On someone else's server, the world settings are greyed out because the server's own config decides them; your own settings (seasonal colours) still apply.

**On a server:** edit `config/almanac.json` and run `/almanac config reload` (operators) to apply it without a restart. `/almanac config` lists what is on.

**Presets:**

| | Scenery | Cozy (default) | Survival | Hardcore |
| --- | --- | --- | --- | --- |
| Seasons, day length, seasonal sky and colours, rain or snow by climate | on | on | on | on |
| Almanac's seasonal weather plan | off (vanilla's weather) | on | on | on |

Survival and Hardcore play like Cozy for now; body temperature, spoilage, ecology and harsher tuning arrive in later phases (see `docs/DESIGN.md` → "Presets").

`config/almanac.json` is created on first launch:

- `preset`: `SCENERY`, `COZY` (default), `SURVIVAL` or `HARDCORE`. Decides which features are on by default.
- `features`: one entry per feature, set to `preset` (follow the preset), `on` or `off`.
- `calendar.daysPerSeason`: how many days each season lasts (default 28, 3 to 120). Changing it keeps the current season and how far through it you are.
- `calendar.dayLengthStrength`: how much day length changes with the seasons: 0 vanilla, 1 like 45° latitude (8.6 hours of daylight at midwinter, 15.4 at midsummer; the default), up to 1.5. The feature `calendar.day_length` turns it off.
- `weather.rainFrequency`: how often it rains compared with normal (default 1, about as often as vanilla; 0 never, up to 3).
- Weather features: `weather.schedule` (Almanac decides the weather; off means vanilla's random weather) and `weather.seasonal_precipitation` (rain or snow by Almanac's temperature).
- `visuals.year_timeline`: the seasonal sky, sunlight, stars, sunsets and firefly song. Off means vanilla's sky all year.
- `visuals.seasonal_colors`: seasonal grass, leaf and water colours. Each player's own file decides, also on a server; off means vanilla's colours.
- `visuals.colorStrength`: how strong the seasonal colours are: 0 vanilla, 1 the default, up to 1.5 for more vivid autumns.
- `debug`: settings for debugging tools. Turn on `debug.tick_logger` to log server tick times every `tickLogIntervalSeconds`.

## Commands

- `/almanac date`: shows the season, sub-season (early, mid, late), day and year, and today's hours of daylight and night.
- `/almanac date set <spring|summer|autumn|winter> [day]` (operators): jumps to that season of the current year.
- `/almanac date add <days>` (operators): moves the calendar forward.
- `/almanac biome [biome]`: shows a biome's climate profile (zone, yearly mean, seasonal swing, day/night range, moisture); without a biome, the one you're standing in.
- `/almanac here`: everything about the climate where you stand: temperature now and today's range, what it's made of, wetness, daylight, this year's character, what falls there when it rains, and the weather and wind.
- `/almanac weather` (operators): the weather now and as planned, today's plan and what actually happened, and the plan for the next three days.
- `/almanac fastforward <days> [seconds_per_day]` (operators): a time-lapse. The sun races across the sky and the calendar counts every day; it stops at the same time of day, `days` later. Default 2 seconds per day, fastest 1.2. `/almanac fastforward stop` stops it early.
- `/almanac config` (operators): the preset and which features are on. `/almanac config reload` reads `config/almanac.json` again and applies it at once.

**F3 screen:** press F3 + F6, search "almanac" and switch on `almanac_calendar` and `almanac_climate` to see the date, the live climate, the weather and what the seasonal colours are drawn from on the debug screen.

**Year clock:** `/time of almanac:year query almanac:year` shows where the `almanac:year` clock, which drives the seasonal sky, stands in the year. Almanac keeps it in step with the date, so setting it by hand is undone at once; use `/almanac date` instead.

**Day length:** `/time rate` still works: Almanac keeps the speed you choose and adds the seasonal day length on top (`/time rate 1` is normal speed). `/almanac fastforward` goes back to that speed when it ends.

**Weather:** `/weather` still works. Almanac steps back until it runs out, then goes back to its plan; sleeping through rain keeps the rest of the morning dry. The `advance_weather` game rule stops Almanac's weather as it stops vanilla's. Deserts, savannas and badlands never get rain, as in vanilla.

One calendar day passes each time the overworld rolls over to a new day. Sleeping, or skipping time forward with `/time`, counts as one day. Setting the time backward never changes the date.

## Biome climates for datapacks and mods

Every biome has a climate profile. Almanac ships tuned profiles for all vanilla overworld biomes, and works one out automatically for any other biome from its temperature, rainfall and tags (vanilla and `c:` conventional tags). To set or change one, add `data/<namespace>/almanac/biome_profiles/<biome>.json` to a datapack or mod, for example `data/minecraft/almanac/biome_profiles/swamp.json`:

```json
{
  "zone": "temperate",
  "mean_temperature": 13.0,
  "seasonal_amplitude": 13.0,
  "diurnal_range": 6.0,
  "seasonal_lag": 0.09,
  "latitude": 45.0,
  "moisture": 0.9
}
```

Every field is optional, and a datapack's file only changes the fields it sets. Zones: `temperate`, `boreal`, `polar`, `arid`, `tropical`, `monsoon`, `highland`, `oceanic`. Mistakes are reported in the log and the broken file is ignored. `docs/DESIGN.md` → "Biome profiles" explains every field.

## Working on it with Claude Code

Open the folder in Claude Code and say: *"Read CLAUDE.md and docs/DESIGN.md, then start the next task."*
