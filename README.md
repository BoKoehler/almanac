# Almanac

A seasons mod for Minecraft 26.3 (Fabric). One climate engine works out temperature, moisture, wind and daylight everywhere, and weather, snow, ice, plants, animals and survival all react to it. Work in progress: the design and roadmap are in [`docs/DESIGN.md`](docs/DESIGN.md).

## Status

Phase 1, tasks 1–9 of 10. The mod keeps a seasonal calendar (`/almanac date`), has its climate engine (the math for temperature, rain and daylight through the year), gives every biome a climate (`/almanac biome`), and shows the live climate wherever you stand (`/almanac here` and the F3 screen). It now decides the weather: rain comes in spells, storms mostly on summer afternoons, and the year's character makes springs wetter or summers drier. Rain turns to snow wherever Almanac's temperature is below freezing (a plains winter night, a mountain top), and jungles have a dry season. The sky follows the year: starrier winter nights, a crisper winter blue, deeper orange autumn sunsets, and firefly bushes that sing only in the warm half of the year. Summer days are long and winter days short (15.4 and 8.6 hours of daylight at the solstices), while every day still takes 20 minutes. Grass, leaves and water change colour with each biome's own seasons: oaks turn russet, birches gold and dark oaks deep red in autumn, leaves brown in winter and come back light green in spring, savanna grass greens up in the wet season, and frost pales the grass on cold nights. Everything can be changed in game: **Options → Almanac...** opens Almanac's settings (presets, a switch per feature, sliders), and changes apply at once. Next up: a performance check over a fast-forwarded year.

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
