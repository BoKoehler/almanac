# Mixins

Every mixin in Almanac, with one line on why it exists. Mixins are the last resort: prefer Fabric API events and hooks, then data attachments, data components, tags and datapack JSON. Never use `@Overwrite`; use the MixinExtras injectors bundled with Fabric Loader so other mods can patch the same spot.

Configs: `src/main/resources/almanac.mixins.json` (common, package `io.github.bokoehler.almanac.mixin`) and `src/client/resources/almanac.client.mixins.json` (client, package `io.github.bokoehler.almanac.mixin.client`).

| Mixin | Target | Side | Why |
| --- | --- | --- | --- |
| `LevelMixin` | `Level#precipitationAt` (wraps its `Biome#getPrecipitationAt` call) | common | Rain, snow or nothing by Almanac's temperature for wet entities, lightning, fire and the rest of `isRainingAt` (`SeasonalPrecipitation`) |
| `ServerLevelMixin` | `ServerLevel#tickPrecipitation` (wraps `Biome#shouldFreeze`, `Biome#shouldSnow` and `Biome#getPrecipitationAt`) | common | Cauldrons fill with what Almanac says falls; vanilla's own ice and snow layers form only where Almanac also says it is cold, until Phase 2's snow system replaces them |
| `EnvironmentAttributeSystemMixin` | `EnvironmentAttributeSystem#addDynamicLayers` (wraps its `HolderSet#forEach` over the dimension's timelines) | common | Timelines on the `almanac:year` clock apply only while the year timeline is on, so switching it off restores vanilla's sky at once (tags can't be switched by config); the future code-side attribute layer goes here too |
| `ClientLevelMixin` | `ClientLevel#getPrecipitationAt` (wraps its `Biome#getPrecipitationAt` call) | client | Draws and plays the rain or snow the server decides, by the same temperature |
