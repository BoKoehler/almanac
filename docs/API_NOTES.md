# API notes (Minecraft 26.3, Fabric API 0.170.0+26.3)

Facts checked against the decompiled 26.3 source (`./gradlew genSources`) and the Fabric API source jars. Check here before reading the source, and add to it whenever you verify something new. Each entry names the class it came from. "Not verified" means nobody has read the source for it yet.

Mojang names throughout. `ResourceLocation` is now `net.minecraft.resources.Identifier` (`Identifier.fromNamespaceAndPath(ns, path)`, `Identifier.withDefaultNamespace(path)`).

## Time and world clocks

- **Clocks are a data registry:** `Registries.WORLD_CLOCK`, JSON under `data/<ns>/world_clock/<name>.json`. Vanilla has `minecraft:overworld` and `minecraft:the_end`, both `{}`. Key: `net.minecraft.world.clock.WorldClocks.OVERWORLD`.
- **One manager for all clocks:** `net.minecraft.world.clock.ServerClockManager` (a `SavedData`, id `minecraft:world_clocks`). Get it with `server.clockManager()` or `serverLevel.clockManager()`.
  - Every clock ticks each server tick when the `GameRules.ADVANCE_TIME` gamerule (`advance_time`, formerly `doDaylightCycle`) is on: `partialTick += rate`, whole ticks go into `totalTicks`.
  - `setTotalTicks(clock, ticks)`, `addTicks(clock, int)`, `setRate(clock, float)`, `setPaused(clock, boolean)` and `moveToTimeMarker(clock, markerKey)` exist. **Each call broadcasts a `ClientboundSetTimePacket` to every player and invalidates every level's attribute tick cache**, so call them on events (a day rollover), never every tick.
  - Rate and paused state are saved and synced to clients (`ClockNetworkState`), so day length through `setRate` needs no extra networking.
- **Reading time:** `Level#getOverworldClockTime()` (overworld clock total ticks, works on both sides) and `Level#getDefaultClockTime()` (the level's own `dimension_type.default_clock`). `getDayTime()` is gone. A day is still 24,000 clock ticks.
- **Sleeping:** `ServerLevel` (around line 377) calls `clockManager().moveToTimeMarker(defaultClock, ClockTimeMarkers.WAKE_UP_FROM_SLEEP)`. The marker is at tick 0 of the 24,000-tick `minecraft:day` timeline, so sleeping always moves the clock **forward** to the next day boundary.
- **`/time` command** (`TimeCommand`, permission `Commands.LEVEL_GAMEMASTERS`) works on any clock via `/time of <clock> ...`:
  - `/time set <ticks>` → `setTotalTicks` (absolute; can move backward).
  - `/time set day|noon|night|midnight` → `moveToTimeMarker`, which always moves **forward** to the next occurrence (`ClockTimeMarker#resolveTimeToMoveTo`).
  - `/time add`, `/time pause|resume`, `/time rate <float>`, `/time query time`.
- **Almanac consequence:** detect day rollovers from `getOverworldClockTime() / 24000`. Forward crossings (natural, sleep, `/time add`) count as one day, however many days they skip; backward jumps (`/time set 0`) count as none. Verified on a dedicated server (Dec 2026): `/time set day` before tick 1000 of a day stays in the same day, so it only advances the calendar when it crosses a day boundary (for example `/time set night` then `/time set day`).
- **Global attachments:** `server.globalAttachments()` holds the calendar; it persists with the world and survived a server restart in testing.

- **Clock rate:** `ServerClockManager#setRate(clock, float rate)` (what `/time rate` uses, 0.00001 to 1000), `addTicks(clock, int)`, `setPaused(clock, boolean)`; `getInstance(clock)` gives `totalTicks()`, `partialTick()`, `rate()`, `isPaused()`. Each change broadcasts the new clock state to every player and invalidates environment-attribute tick caches. A clock instance adds `rate` to a fractional `partialTick` each tick and moves `totalTicks` by the whole part, so a rate of exactly `n` moves it exactly `n` ticks. The rate is saved with the world (`ServerClockManager` is `SavedData`).
- `ServerClockManager.tick()` only advances clocks while the overworld's `GameRules.ADVANCE_TIME` is on (`server.overworld().getGameRules()`; `MinecraftServer#getGlobalGameRules()` is deprecated and returns the same). The GameTest server uses default game rules, so time runs there.
- `Level#getOverworldClockTime()` works in every dimension (clocks are server-wide).
- **What a client sees of a clock** (`ServerClockInstance#packNetworkState`): total ticks, partial tick, and the rate, sent as **0 while the clock is paused or `advance_time` is off**. So with time frozen a client reads rate 0 even though the server's `rate()` is unchanged; compare rates only while time runs.
- `/time rate <float>` reports "Clock <id> will now advance at <rate>x normal rate"; there is no `/time query` for a rate (queries are `time`, a timeline's ticks and its `repetition`), which is why `/almanac date` prints the clock's speed.
- **Almanac owns the overworld clock's rate** (task 7): `calendar/ClockRate` is the only code that calls `setRate` on it (fast-forward goes through it). A rate it didn't set is taken as the player's chosen base rate.

## Timelines

- **Data registry** `Registries.TIMELINE`, JSON under `data/<ns>/timeline/`. Vanilla: `day`, `moon`, `early_game`, `villager_schedule`.
- **Format** (from `data/minecraft/timeline/day.json`): `"clock": "minecraft:overworld"`, optional `"period_ticks": 24000`, optional `"time_markers": { "<id>": ticks or {"ticks": n, "show_in_commands": true} }`, and `"tracks": { "<attribute id>": { "keyframes": [{"ticks": n, "value": v}, ...], "ease": "constant"|..., "modifier": "or"|"and"|"maximum"|... } }`.
- **Which timelines apply:** `dimension_type.timelines`. The overworld uses the tag `#minecraft:in_overworld` (`universal`, `day`, `moon`, `early_game`); the Nether and End use `#minecraft:in_nether` / `#minecraft:in_end` (both contain `#minecraft:universal`). **Add Almanac's year timeline to `data/minecraft/tags/timeline/in_overworld.json` (append, `"replace": false`) instead of overriding the dimension type.**
- A timeline can bind to any clock, including a custom `almanac:year` clock. Verified (task 6): `data/almanac/world_clock/year.json` containing `{}` adds a clock, and `/time of almanac:year ...` works on it.
- **Track format details** (`AttributeTrack`, `KeyframeTrack`): `"modifier"` defaults to `override`; the names are the attribute type's operation ids: floats `add`, `subtract`, `multiply`, `minimum`, `maximum`, `alpha_blend`; booleans `and`, `or`, `nand`, `nor`, `xor`, `xnor`; colours `add`, `subtract`, `multiply`, `alpha_blend`, `blend_to_gray` (RGB colours as `"#rrggbb"`, ARGB as `"#aarrggbb"`). `"ease"` defaults to `linear`; others include `constant`, `in_out_sine`, `in_out_cubic` and `{"cubic_bezier": [x1, y1, x2, y2]}`. Keyframes must be in tick order and within `[0, period_ticks]`; with a period the track wraps from the last keyframe to the first.
- **Sampling:** `AttributeTrackSampler` reads the clock's whole `totalTicks()` (not the partial tick) modulo the period, and caches the value per attribute-cache tick.
- **Layer order** per attribute: dimension constants, biomes, then each timeline in the order `dimension_type.timelines` lists them (a tag's own entries, then entries appended by later packs, so Almanac's come after vanilla's `day`), then weather. A timeline's `multiply` therefore scales whatever `day` produced, including its night darkening; `alpha_blend` towards a colour would lighten the night sky.
- **Syncing:** clocks and timelines are synchronized registries (`RegistryDataLoader`); clients get timelines through `Timeline.NETWORK_CODEC`, which keeps only `syncable()` attributes. Every clock's state is in the join packet (`ServerClockManager#createFullSyncPacket`), and a client advances each clock by its synced rate between updates (rate 0 while paused or `advance_time` is off).
- **Fabric resource conditions** (`fabric:load_conditions`, fabric-resource-conditions-api-v1 6.2.3) apply to recipes, advancements, loot tables and dynamic registry entries, but **not to tags** in this version (no tag-loader mixin). So a tag entry can't be switched by config; Almanac switches its timeline in code instead.

## Environment attributes

- **Registry:** `BuiltInRegistries.ENVIRONMENT_ATTRIBUTE` (`Registries.ENVIRONMENT_ATTRIBUTE`), filled by `EnvironmentAttributes.bootstrap` with `Registry.register(...)`. It is a normal built-in registry, so **a mod can register its own attributes** during init (not yet tried).
- **Evaluation:** `net.minecraft.world.attribute.EnvironmentAttributeSystem`. Layers per attribute, applied in order:
  1. dimension constants (`dimension_type.attributes`),
  2. biome positional layer (biome `attributes`, blended spatially),
  3. timeline time-based layers (`dimension_type.timelines`, sampled from their clocks),
  4. weather layers (`WeatherAttributes.addBuiltinLayers`) where the level has weather.
- **Layer kinds:** `EnvironmentAttributeLayer.Constant`, `.TimeBased` (`applyTimeBased(value, cacheTickId)`), `.Positional`. Builder methods: `addConstantLayer`, `addTimeBasedLayer`, `addPositionalLayer`, `addTimelineLayer`.
- **Where systems are built:**
  - `ServerLevel` constructor: `EnvironmentAttributeSystem.builder().addDefaultLayers(this).build()`.
  - `ClientLevel`: `addEnvironmentAttributeLayers(builder)`, which calls `addDefaultLayers(this)` and then adds lightning-flash layers for `SKY_COLOR` and `SKY_LIGHT_FACTOR`.
  - `WorldGenRegion`: `addStaticLayers` only, with no timelines or weather. This is safe for worldgen threads.
- **Cleanest hook for Almanac's code-side layer:** a mixin at the tail of the private static `EnvironmentAttributeSystem.addDynamicLayers(Builder, Level)`. It runs for both server and client levels and never for `WorldGenRegion`. Task 6's `EnvironmentAttributeSystemMixin` already wraps the `HolderSet.forEach` call in it (bytecode: `invokeinterface net/minecraft/core/HolderSet.forEach`, the lambda captures only the builder and the clock manager) to add year-clock timelines through a switch; add the code-side layer to the same mixin.
- `EnvironmentAttributeLayer` is sealed, but `Constant`, `TimeBased` and `Positional` are non-sealed functional interfaces, so a lambda works: `builder.addTimeBasedLayer(attribute, (value, cacheTickId) -> ...)`. `Timeline#createTrackSampler(attribute, clockManager)` gives the vanilla layer for one track, to wrap or delegate to.
- **Caching:** `getDimensionValue` caches per tick; `getValue(attr, pos)` on a positional attribute recomputes every call (time-based layers still cache their own argument per tick). Levels invalidate the cache every tick (`ServerLevel` and `ClientLevel` tick) and on every clock change, so a switch read inside a layer takes effect within a tick.
- **Attribute list** (`EnvironmentAttributes`, 26.3): visual `fog_color`, `fog_start_distance`, `fog_end_distance`, `sky_fog_end_distance`, `cloud_fog_end_distance`, `water_fog_*`, `sky_color`, `sunrise_sunset_color` (ARGB), `cloud_color` (ARGB), `cloud_height`, `sun_angle`, `moon_angle`, `star_angle`, `moon_phase`, `star_brightness` (0–1), `block_light_tint`, `sky_light_color`, `sky_light_factor`, `night_vision_color`, `ambient_light_color`, `default_dripstone_particle`, `ambient_particles`; audio `background_music`, `music_volume`, `ambient_sounds`, `firefly_bush_sounds`; gameplay `sky_light_level`, `can_start_raid`, `water_evaporates`, `bed_rule`, `straw_bed_rule`, `respawn_anchor_works`, `nether_portal_spawns_piglin`, `fast_lava`, `increased_fire_burnout`, `eyeblossom_open`, `turtle_egg_hatch_chance`, `piglins_zombify`, `snow_golem_melts`, `creaking_active`, `surface_slime_spawn_chance`, `cat_waking_up_gift_chance`, `bees_stay_in_hive`, `monsters_burn`, `can_pillager_patrol_spawn`, `natural_mob_spawns`, `creature_world_gen_spawn_probability`, `villager_activity`, `baby_villager_activity`. Gameplay attributes without `syncable()` never reach clients.
- `FireflyBushBlock#animateTick` plays its idle sound only while `audio/firefly_bush_sounds` is true and the bush sees the sky; its firefly particles depend only on light (block brightness 13 or less), not on the attribute.
- **Reading:** `level.environmentAttributes()`, then `getDimensionValue(attr)` or `getValue(attr, Vec3, interpolator)`. `invalidateTickCache()` clears the per-tick cache.
- **Loot tables:** `EnvironmentAttributeCheck` (predicate) and `EnvironmentAttributeProvider` / `EnvironmentAttributeValue` (number providers) exist.

## Biome temperature and precipitation

From `net.minecraft.world.level.biome.Biome`:

- `getPrecipitationAt(pos, seaLevel)` → NONE if `!hasPrecipitation()`, otherwise SNOW if `coldEnoughToSnow`, else RAIN.
- `warmEnoughToRain(pos, seaLevel)` = `getTemperature(pos, seaLevel) >= 0.15F`. `coldEnoughToSnow` is its negation.
- `shouldFreeze(level, pos[, checkNeighbors])`: not warm enough to rain, block light < 10, water source; with neighbors, needs at least one non-water side.
- `shouldSnow(level, pos)`: precipitation is SNOW, block light < 10, air or snow, and snow can survive.
- **The private `getTemperature(pos, seaLevel)` caches per position in a `ThreadLocal` map of 1,024 entries per biome that is never cleared.** A seasonal offset must be applied after this cache (for example by modifying the value inside `warmEnoughToRain` and `shouldMeltFrozenOceanIcebergSlightly`), or results go stale.
- `getHeightAdjustedTemperature`: base temperature through the temperature modifier, then cooling above `seaLevel + 17` with noise.
- Public: `getBaseTemperature()`, `hasPrecipitation()`, `getGrassColor(x, z)`, `getFoliageColor()`, `getDryFoliageColor()`, `getWaterColor()`.
- **Downfall is not public:** `climateSettings` is private, and so is the `ClimateSettings` record. No mixin needed to read it: encode the biome with the public `Biome.NETWORK_CODEC` (climate settings, attributes and effects) through `registries.createSerializationContext(JsonOps.INSTANCE)` and read the `downfall` and `temperature_modifier` keys of the resulting JSON object (`world/BiomeFactsReader`). Fine for a once-per-reload table; far too slow for a hot path.
- Vanilla's snow level is `seaLevel + 17`, which is y=80 in the overworld.

## Biome tags

- Vanilla `net.minecraft.tags.BiomeTags`: `IS_OCEAN`, `IS_DEEP_OCEAN`, `IS_BEACH`, `IS_RIVER`, `IS_MOUNTAIN`, `IS_BADLANDS`, `IS_HILL`, `IS_TAIGA`, `IS_JUNGLE`, `IS_FOREST`, `IS_SAVANNA`, `IS_OVERWORLD`, `IS_NETHER`, `IS_END`. `IS_OVERWORLD` holds all 56 vanilla overworld biomes.
- Fabric conventional tags, `net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags` (`c:` namespace): `IS_NETHER`, `IS_END`, `IS_CAVE`, `IS_UNDERGROUND`, `IS_OCEAN`, `IS_DEEP_OCEAN`, `IS_SHALLOW_OCEAN`, `IS_BEACH`, `IS_STONY_SHORES`, `IS_RIVER`, `IS_MUSHROOM`, `IS_MOUNTAIN`, `IS_MOUNTAIN_PEAK`, `IS_MOUNTAIN_SLOPE`, `IS_WINDSWEPT`, `IS_PLATEAU`, `IS_HILL`, `IS_JUNGLE`, `IS_SAVANNA`, `IS_DESERT`, `IS_BADLANDS`, `IS_SWAMP`, `IS_TAIGA`, `IS_SNOWY`, `IS_SNOWY_PLAINS`, `IS_ICY`, `IS_AQUATIC_ICY`, `IS_HOT`, `IS_COLD`, `IS_WET`, `IS_DRY`, `IS_TEMPERATE`. Mangrove swamp is not in `c:is_hot`.
- `holder.is(tagKey)` reads the bound tags. Tags are bound by `SERVER_STARTING` (from the world stem) and again before `END_DATA_PACK_RELOAD` fires (see below).

## Data reload listeners

- Fabric `DataResourceLoader.get().registerReloadListener(Identifier id, Function<HolderLookup.Provider, PreparableReloadListener> factory)` (module `fabric-resource-loader-v1`). The factory runs on every reload.
- Fabric `reloader.SimpleReloadListener<T>`: `prepare(SharedState)` runs off-thread, `apply(T, SharedState)` on the game thread. `SharedState.resourceManager()`.
- **Fabric data store:** in `apply`, `state.get(DataResourceLoader.DATA_RESOURCE_STORE_KEY).put(key, value)` with a `DataResourceStore.Key<T>`. Read it later with `((DataResourceStore) server).getOrThrow(key)` (a mixin makes `MinecraftServer` implement it; there is no injected interface, so cast). The store belongs to the server's `ReloadableServerResources`, so a world-creation preview reload can't leak into a running server, unlike a static field.
- Vanilla `SimpleJsonResourceReloadListener<T>(Codec<T>, FileToIdConverter)` only sees the top pack's file and logs "Couldn't parse data file" on errors. `FileToIdConverter.json(prefix)`: `listMatchingResources(manager)` (top file per id) and `listMatchingResourceStacks(manager)` (every pack's file per id, lowest pack first). `fileToId(file)` strips the prefix and extension. `Resource.sourcePackId()` names the pack.
- Parse JSON like vanilla with `net.minecraft.util.StrictJsonParser.parse(reader)`.
- **Reload order** (`MinecraftServer.reloadResources`): listeners apply → `this.resources` swapped → `updateComponentsAndStaticRegistryTags()` (tags rebound) → players get new tags. Fabric's `END_DATA_PACK_RELOAD` then runs on the server thread (`handleAsync(..., server)`), so tags and the data store are current inside it.
- `pack.mcmeta` in 26.3: `{"pack": {"description": ..., "min_format": 121, "max_format": 121}}`. Data pack format 121, resource pack format 97.1 (from the client jar's `version.json`). `pack_format` and `supported_formats` are still read for old packs.
- New folders in `world/datapacks` are enabled automatically at server start ("Found new data pack ..., loading it automatically").

## Biome lookups

- `LevelReader.getNoiseBiome` (behind `level.getBiome(pos)`) asks for the chunk with `load = false` and, if it isn't loaded, falls back to `getUncachedNoiseBiome`, which computes the biome from the biome source. So `getBiome` never loads or generates a chunk, though an unloaded position costs a biome-source evaluation.
- `Biome#getPrecipitationAt(pos, seaLevel)` is public; `Level#getSeaLevel()`.
- `ChunkSource#getChunkNow(x, z)` returns a loaded chunk or null and never loads. `ServerChunkCache#getChunkNow` returns null off the server thread, so it is safe to call from anywhere. `ChunkAccess#getNoiseBiome(quartX, quartY, quartZ)` reads a chunk's own biomes (quart = block >> 2, y clamped to the chunk's height).
- `Registry#wrapAsHolder(value)` turns a bare `Biome` back into a `Holder<Biome>` (`level.registryAccess().lookupOrThrow(Registries.BIOME)`).

## Weather

- Weather state lives in `net.minecraft.world.level.saveddata.WeatherData` (server-wide): `server.getWeatherData()` and `serverLevel.getWeatherData()`.
- `WeatherData` getters and setters: `get/setClearWeatherTime`, `get/setRainTime`, `get/setThunderTime`, `is/setRaining`, `is/setThundering`. One `WeatherData` is shared by every level where `Level#canHaveWeather()` (sky light, no ceiling, not the End): in vanilla only the overworld.
- `MinecraftServer#setWeatherParameters(clearTime, rainTime, raining, thundering)` sets all five fields, with `thunderTime = rainTime`. `/weather clear [d]` calls it with `(d, 0, false, false)`, `/weather rain [d]` with `(0, d, true, false)`, `/weather thunder [d]` with `(0, d, true, true)`. Default durations: `ServerLevel.RAIN_DELAY` 12,000–180,000 for clear, `RAIN_DURATION` 12,000–24,000 for rain, `THUNDER_DURATION` 3,600–15,600 for thunder. A bare number is ticks.
- `ServerLevel#advanceWeatherCycle()` (private, every level tick, only while `GameRules.ADVANCE_WEATHER` (`advance_weather`) is on):
  - while `clearWeatherTime > 0`: counts it down and forces clear; the rain and thunder timers are held at 0 or 1;
  - otherwise the rain and thunder timers count down on their own; at 0 the state flips and a new random duration is drawn. So when a clear spell ends it starts raining at once.
  - Then `rainLevel`/`thunderLevel` move 0.01 per tick towards the flags and are broadcast. Every level with weather runs this, so with two such levels the timers count down twice per tick.
- Sleeping: after the clock moves to the wake-up marker, `if (advance_weather && isRaining()) resetWeatherCycle()`, which sets the rain and thunder timers to 0 and both flags false, leaving `clearWeatherTime` alone. `resetWeatherCycle()` is public.
- **Where rain or snow is decided** (callers of `Biome#getPrecipitationAt(pos, seaLevel)`, which returns NONE without `has_precipitation`, else SNOW below vanilla's 0.15, else RAIN):
  - `Level#precipitationAt(pos)`: NONE unless raining, sky visible and at or above the motion-blocking heightmap; behind `isRainingAt` and happy ghast healing.
  - `ClientLevel#getPrecipitationAt(pos)`: NONE if the chunk isn't loaded; used by `WeatherEffectRenderer` (per column, at the camera's y) and the rain splash particles and sounds.
  - `ServerLevel#tickPrecipitation(pos)`: `biome.shouldFreeze(level, belowPos)` (ice), `biome.shouldSnow(level, topPos)` (snow layers; it calls `getPrecipitationAt` itself), and `biome.getPrecipitationAt(belowPos, seaLevel)` for `Block#handlePrecipitation` (cauldrons).
  - World generation calls `coldEnoughToSnow`/`shouldFreeze`/`shouldSnow` on `WorldGenRegion` directly, never the three methods above.

- `Level#getRainLevel(partialTick)` and `getThunderLevel(partialTick)` (0 to 1) work on both sides; `isRaining()` is rain level above 0.2.

## Saved data and attachments

- **Vanilla `SavedData`:** `record SavedDataType<T extends SavedData>(Identifier id, Supplier<T> constructor, Codec<T> codec, DataFixTypes dataFixType)`. Load with `server.getDataStorage().computeIfAbsent(TYPE)`; call `setDirty()` after changes.
- **Fabric data attachments** (`net.fabricmc.fabric.api.attachment.v1`):
  - Targets: `Entity`, `BlockEntity`, `ServerLevel`, `ChunkAccess`, and **`GlobalAttachments`** (server-wide; `server.globalAttachments()` on the server, `level.globalAttachments()` on either side).
  - Register: `AttachmentRegistry.create(id, builder -> builder.persistent(codec).initializer(supplier).syncWith(streamCodec, AttachmentSyncPredicate.all()))`. `createPersistent(id, codec)` and `createDefaulted(id, supplier)` are shortcuts.
  - Sync predicates: `all()`, `targetOnly()`, `allButTarget()`. Global attachments are sent to each player on join (`AttachmentSync`) and again on every `setAttached`.
  - Prefer immutable values (records) and replace them with `setAttached`. For chunk targets that hold mutable data, call `chunk.markUnsaved()` yourself.
  - Global attachments are saved through a `SavedData` that the API registers on `MinecraftServer`.
  - `removeAttached(type)` deletes a value (used for the weather hold).

## Fabric events and commands

- **Lifecycle:** `ServerLifecycleEvents` (`SERVER_STARTING`, `SERVER_STARTED`, `SERVER_STOPPING`, `SERVER_STOPPED`, `SYNC_DATA_PACK_CONTENTS`, `START/END_DATA_PACK_RELOAD`, `BEFORE_SAVE`, `AFTER_SAVE`).
- **Ticks:** `ServerTickEvents` (`START/END_SERVER_TICK`, `START/END_LEVEL_TICK`). Client: `ClientTickEvents`, `ClientLevelEvents`, `ClientLifecycleEvents`, `ClientChunkEvents`. Server: `ServerLevelEvents`, `ServerChunkEvents`, `ServerEntityEvents`. The old "World" names are now "Level".
- **Commands:** `CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> ...)` with `Commands.literal(...)`.
  - Permission: `.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))`; `Commands.LEVEL_ALL` always passes.
  - Feedback: `source.sendSuccess(() -> component, broadcastToOps)`, `source.sendFailure(component)`.
  - `Component.translatableWithFallback(key, fallback, args...)` shows readable English on a dedicated server console, which has no language files.
- **Networking:** `PayloadTypeRegistry.clientboundPlay()` (`RegistryFriendlyByteBuf`) / `serverboundPlay()`, and `clientboundConfiguration()` / `serverboundConfiguration()` (`FriendlyByteBuf`); `.register(type, StreamCodec<? super B, T>)`, so one `StreamCodec<ByteBuf, T>` serves both phases.
  - Send while a player joins: `ServerConfigurationConnectionEvents.CONFIGURE.register((ServerConfigurationPacketListenerImpl listener, MinecraftServer server) -> ...)` with `ServerConfigurationNetworking.canSend(listener, TYPE)` / `send(listener, payload)`. Runs on a netty thread.
  - Send in play: `ServerPlayNetworking.canSend(player, TYPE)` / `send(player, payload)`.
  - Client: `ClientConfigurationNetworking.registerGlobalReceiver(TYPE, (payload, context) -> ...)` and `ClientPlayNetworking.registerGlobalReceiver(...)`. Connection events: `ClientConfigurationConnectionEvents` (`INIT`, `START`, `COMPLETE`, `READY`, `DISCONNECT`) and `ClientPlayConnectionEvents.DISCONNECT`.
  - In singleplayer the payload object is handed over in memory, not encoded, so test codecs separately.
- **Client commands don't mix with a server command of the same root (checked in Fabric API's `ClientCommandInternals`, task 9):** a client command is tried first and handed to the server only when it fails with "unknown command" or a parse error. A client `/almanac config` would make `/almanac date` fail with "incorrect argument" on the client instead of reaching the server. Use another root, or none.
- **Codecs:** `ByteBufCodecs.VAR_INT`, `VAR_LONG`, `INT`, `LONG`, `BOOL`, `DOUBLE`; `StreamCodec.composite(...)` (7 fields checked); `ByteBufCodecs.map(IntFunction<M>, keyCodec, valueCodec[, maxSize])`; `ByteBufCodecs.idMapper(IntFunction, ToIntFunction)`; `ResourceKey.streamCodec(registryKey)`; `codec.map(to, from)`.
- **DFU codecs:** `optionalFieldOf` is strict: a present but invalid value fails the whole record (checked by `ProfileOverrideCodecTest`). `Codec.doubleRange(min, max)` errors name the value. `Codec.STRING.comapFlatMap(parse, toString)` for enums with a custom error.
- **Command arguments:** `ResourceArgument.resource(buildContext, Registries.BIOME)` and `ResourceArgument.getResource(context, name, Registries.BIOME)` → `Holder.Reference<Biome>`. Biome at a command source: `source.getLevel().getBiome(BlockPos.containing(source.getPosition()))`.

## Client: colours, HUD, F3

- **Block tints (verified in task 8):**
  - Vanilla `net.minecraft.client.color.block.BlockColors` maps each block to a `List<BlockTintSource>` (one per tint index). `BlockTintSource` has `color(BlockState)` (in hand), `colorInWorld(BlockState, BlockAndTintGetter, BlockPos)` (defaults to `color`), `colorAsTerrainParticle(...)` (defaults to `colorInWorld`) and `relevantProperties()`. `BlockAndTintGetter` is `net.minecraft.client.renderer.block.BlockAndTintGetter` in 26.3.
  - `BlockColors.createDefault()`: grass (`BlockTintSources.grass()`) for fern, short grass, potted fern and bush; `doubleTallGrass()` (reads the lower half) for tall grass and large fern; `grassBlock()` (particles untinted) for grass blocks; a blank layer plus grass for pink petals and wildflowers; `sugarCane()`; constants for spruce (`-10380959`) and birch (`-8345771`) leaves; `foliage()` (in hand `-12012264`) for oak, jungle, acacia, dark oak and mangrove leaves and vines; `dryFoliage()` for leaf litter; `water()` for water cauldrons; `waterParticles()` for water and bubble columns.
  - The biome tints go through `BlockAndTintGetter.getBlockTint(pos, ColorResolver)`; `ColorResolver` is `int getColor(Biome, double x, double z)`. Vanilla's are `BiomeColors.GRASS_COLOR_RESOLVER` (`Biome::getGrassColor`), `FOLIAGE_COLOR_RESOLVER`, `DRY_FOLIAGE_COLOR_RESOLVER` and `WATER_COLOR_RESOLVER`.
  - `ClientLevel` keeps a `BlockTintCache` per resolver (per block position, 256 chunks); `calculateBlockTint` averages the resolver over a (2r+1)² square, r = the biome blend option. `clearTintCaches()` empties all of them, Fabric's custom ones included.
  - Fabric: `BlockColorRegistry.register(List<BlockTintSource>, Block...)` may override vanilla (applied when `BlockColors.createDefault` returns). `ColorResolverRegistry.register(ColorResolver)` must run during client init: each `ClientLevel` creates caches for the registered resolvers when it is built, and an unregistered resolver throws.
- **Water rendering (verified in task 8):** fluids draw through `FluidModel` (`still`, `flowing`, `overlay` materials and a `BlockTintSource`); vanilla's water model in `FluidStateModelSet` uses `block/water_still`, `block/water_flow`, `block/water_overlay` and `BlockTintSources.water()`. Fabric's `FluidRenderingRegistry.register(Fluid still, Fluid flow, FluidModel.Unbaked)` replaces a fluid's model (baked in Fabric's `FluidStateModelSet.bake` wrapper). `Material` is `net.minecraft.client.resources.model.sprite.Material`.
- **Rebuilding chunk meshes (verified in task 8):** `Minecraft.levelExtractor` (public) is a `LevelExtractor` with `setSectionDirty(x, y, z)`, `setSectionRangeDirty(minX, minY, minZ, maxX, maxY, maxZ)` and `allChanged()` (clears tint caches and rebuilds everything). Whether a client chunk is loaded: `level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) != null` (`ClientLevel.hasChunk` always returns true). Not yet checked with Sodium, which replaces the chunk renderer.
- **HUD:** Fabric `HudElementRegistry` and `VanillaHudElements`.
- **World rendering:** Fabric `LevelRenderEvents`, `LevelExtractionEvents`.
- **F3 lines:** vanilla `net.minecraft.client.gui.components.debug.DebugScreenEntries.register(Identifier, DebugScreenEntry)`, made public by Fabric's transitive access wideners.
  - `DebugScreenEntry#display(DebugScreenDisplayer, @Nullable Level serverOrClientLevel, @Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk)`; the displayer has `addLine`, `addPriorityLine` and `addToGroup`.
  - New entries can be switched on in the debug options screen; they are probably off by default (not yet checked).

## Config screen widgets (verified in task 9)

- **`OptionsSubScreen(lastScreen, Options, title)`:** `init()` adds the title, then `addContents()` (creates `list`, an `OptionsList`, and calls the abstract `addOptions()`), then `addFooter()` (a 200-wide Done button), all in a `HeaderAndFooterLayout`. `onClose()` applies unsaved slider values and calls `minecraft.gui.setScreen(lastScreen)`; `removed()` saves `options.txt`. Both can be overridden.
- **`OptionsList`:** `addBig(AbstractWidget)` (310 wide), `addSmall(AbstractWidget, @Nullable AbstractWidget)` (150 each), `addHeader(Component)`. Rows are 25 high. `AbstractScrollArea.setScrollAmount(double)`, `maxScrollAmount()`. Its entry classes are protected; reach a row's widgets through `children()` and `ContainerEventHandler.children()`. Scrolling over a widget in the list scrolls the list.
- **`OptionInstance.createButton(options)`** calls `options.save()` on every change, so settings that don't live in `options.txt` should use the widgets directly:
  - `CycleButton.builder(Function<T, Component> valueText, T initial).withValues(T...).withTooltip(T -> Tooltip).create(Component name, (button, value) -> ...)` (150 × 20, text "name: value"; shift-click goes back).
  - `AbstractSliderButton(x, y, width, height, message, value0to1)`: implement `updateMessage()` and `applyValue()`; the position is the protected `value`.
  - `Button` is abstract in 26.3: `Button.builder(message, onPress).width(w).tooltip(t).build()` makes a `Button.Plain`; subclass `Button.Plain` (protected constructor, `Button.DEFAULT_NARRATION`) for a button class of your own.
  - `CommonComponents.optionNameValue(name, value)`, `optionStatus(boolean)` (ON/OFF), `OPTION_ON`, `OPTION_OFF`, `GUI_DONE`. `Tooltip.create(Component)` wraps text and keeps `\n` line breaks; inactive widgets still show their tooltip.
  - `LinearLayout.horizontal().spacing(8)` and `layout.addToFooter(...)` for a row of footer buttons.
- **Screens and toasts:** `minecraft.gui.screen()` is the open screen, `minecraft.gui.setScreen(screen)` opens one. `Minecraft.hasSingleplayerServer()` / `getSingleplayerServer()` (an `IntegratedServer`; `server.execute(...)` runs on its thread). `SystemToast.add(minecraft.gui.toastManager(), SystemToast.SystemToastId.WORLD_ACCESS_FAILURE, title, message)`.
- **Vanilla's Options screen:** header with the title and a row of the FOV slider and Online button; a two-column `GridLayout` of ten buttons (skin, sounds, video, controls, language, chat, resource packs, accessibility, telemetry, credits; padding 4, so rows are 24 apart); Done (200 wide) in the footer. `new OptionsScreen(lastScreen, options)`. It overrides `repositionElements()` to re-arrange its layout, so a resize keeps its widgets.
- **Fabric screen events (`fabric-screen-api-v1` 5.2.8):** `ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> ...)` fires after `Screen.init(int, int)` and after `Screen.resize`. `Screens.getWidgets(screen)` is a live list: adding or removing updates the screen's renderables, children and narratables. Because the Options screen keeps its widgets on resize, remove a widget added earlier before adding it again. Read a button's text key with `widget.getMessage().getContents() instanceof TranslatableContents t ? t.getKey() : null`.

## Mod Menu (verified in task 9 against Mod Menu 21.0.3 for 26.3)

- Maven `https://maven.terraformersmc.com/releases/`, artifact `com.terraformersmc:modmenu:21.0.3` (Modrinth lists 21.0.0 to 21.0.3 for 26.3). Its jar needs Fabric Loader ≥ 0.19.2 and is `"environment": "client"`.
- API: a class implementing `com.terraformersmc.modmenu.api.ModMenuApi`, named in the `modmenu` entrypoint of `fabric.mod.json`, overriding `ConfigScreenFactory<?> getModConfigScreenFactory()`; `ConfigScreenFactory<S extends Screen>` has `S create(Screen parent)`. Mod Menu reads the entrypoint with `getEntrypointContainers("modmenu", ModMenuApi.class)`, so without Mod Menu the class is never loaded.
- Build: `clientCompileOnly` for the integration, plus `gametestImplementation` so the client GameTest runs with Mod Menu. There it can call `ModMenu.hasConfigScreen(modId)`, `ModMenu.getConfigScreen(modId, parent)` and `ModMenuApi.createModsScreen(parent)`.
- With no `icon` in `fabric.mod.json`, Mod Menu logs "broken icon" and shows a question mark.

## GameTest

Set up and verified Dec 2026 (Loom 1.20.2 `FabricApiTesting`, Fabric API `fabric-gametest-api-v1` 4.0.41 and `fabric-client-gametest-api-v1` 6.0.17).

- **Loom:** `fabricApi { configureTests { createSourceSet = true; modId = "almanac_gametest"; eula = true } }` in `build.gradle`.
  - `createSourceSet` makes a `gametest` source set (`src/gametest/java`, `src/gametest/resources`) that sees both main and client code. It is a separate test mod with its own `fabric.mod.json` and is never in the release jar.
  - `runGameTest` runs a GameTest server in `build/run/gameTest` and is wired into `check`, so `./gradlew build` runs it. A failed required test fails the build. Our `build.gradle` deletes that folder's `world` and `config` first so every run starts fresh.
  - `runClientGameTest` starts a real client in `build/run/clientGameTest` (cleared on every run). `eula = true` only matters for this run. It is not part of `build`.
- **Server tests:** register a class under the `fabric-gametest` entrypoint. Test methods are public, non-static, return void, take one `GameTestHelper`, carry `@net.fabricmc.fabric.api.gametest.v1.GameTest` (defaults: `maxTicks = 20`, empty structure) and must end in `helper.succeed()` or `startSequence()...thenSucceed()`. Test IDs are `<mod id>:<class_name>_<method_name>` in snake case.
  - **Tests in one batch run at the same time on one server.** Batches are per test environment. Anything that changes global state (the clock, the calendar, the config) must be a single sequence, or the tests interfere. The first calendar test failed exactly this way.
  - Useful: `helper.getLevel().getServer()`, `helper.assertValueEqual(actual, expected, name)`, `startSequence().thenExecute(...).thenIdle(n)`, `server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "cmd")` (the console source has owner permissions).
  - Set the overworld clock with `server.clockManager().setTotalTicks(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD), ticks)`.
- **Client tests:** a class implementing `FabricClientGameTest` (`runTest(ClientGameTestContext)`) under the `fabric-client-gametest` entrypoint.
  - `context.worldBuilder().create()` gives a `TestSingleplayerContext` (close it with try-with-resources). The default test world is a superflat world.
  - Its `getConnection().waitForChunksRender()` waits for chunks to render. `getServer().runCommand(...)` / `computeOnServer(...)` reach the integrated server.
  - `context.computeOnClient(client -> ...)` and `waitFor(predicate, timeoutTicks)` reach the client.
  - `context.setScreen(() -> screen)` opens a screen (`() -> null` closes it). `context.clickScreenButton(translationKey)` presses a `Button` whose whole text is that translation, or a `CycleButton` with that name, but only among the screen's own widgets: widgets inside an `OptionsList` aren't found (press those with `button.onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0))` on the client thread).
  - `context.takeScreenshot(name)` writes `build/run/clientGameTest/screenshots/NNNN_<name>.png` (854x480).
- **Without a screen (cloud sessions, CI):** the 26.3 client tries OpenGL first, then Vulkan.
  - Under Xvfb the OpenGL backend fails with "Couldn't find matching GLX visual": `GlBackend` asks SDL for an sRGB-capable framebuffer (`SDL_GL_SetAttribute(22, 1)`), and none of Xvfb's 80 GLX visuals is sRGB-capable. Forcing a visual with `SDL_VIDEO_X11_VISUALID` only moves the failure to "Could not create GL context".
  - **Vulkan through Mesa's software driver (lavapipe, package `mesa-vulkan-drivers`) works**: set `VK_ICD_FILENAMES=/usr/share/vulkan/icd.d/lvp_icd.json` and run under `xvfb-run`. `tools/client-tests-headless.sh` does this.

## F3 debug entries (verified)

- `DebugScreenEntries.register(Identifier, DebugScreenEntry)`; the entry implements `display(DebugScreenDisplayer, @Nullable Level serverOrClientLevel, @Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk)` and calls `displayer.addLine(String)`. `isAllowed(reducedDebugInfo)` hides it under reduced debug info by default.
- Entries outside the default profile start as `NEVER`. Players switch them on in the debug options screen (`keyDebugDebugOptions`, F3 + F6), which lists each entry by its identifier's path, so name entries `almanac_...`. Enabled entries are drawn sorted by id.
- In a client GameTest: `client.debugEntries.setStatus(id, DebugScreenEntryStatus.ALWAYS_ON)` and `client.debugEntries.setOverlayVisible(true)`.
- The F3 font draws `°`.

## Players and commands (verified)

- `ServerPlayer#sendOverlayMessage(Component)` shows text above the hotbar; `hasDisconnected()`. `CommandSourceStack#getPlayer()` is null for the console.
- `CommandDispatcher#execute(command, source)` returns the command's result (throws `CommandSyntaxException`); `Commands#performPrefixedCommand(source, command)` returns nothing and reports errors to the source.
- Brigadier `DoubleArgumentType.doubleArg(min, max)`.

## Benchmark and compatibility runs (verified in task 10)

- **Loading extra mods in a dev run:** Fabric Loader's `-Dfabric.addMods=<paths>` (separated by `File.pathSeparator`) adds mods without making them dependencies. Each path can be a jar, an extracted mod folder (has `fabric.mod.json`), a folder of jars (searched recursively, hidden folders skipped) or `@file` (one path per line). Read in `ArgumentModCandidateFinder` (Loader 0.20.1). Loom 1.20.2 does not use the property itself. Mods built for 26.3 run in a dev run unchanged: 26.x is unobfuscated, so nothing is remapped.
- **Loom runs:** `loom { runs { benchmarkServer { server(); name "..."; runDir "..."; ideConfigGenerated false } } }` creates `runBenchmarkServer`. Run tasks extend `AbstractRunTask` (a `JavaExec`), so `tasks.withType(AbstractRunTask).configureEach { jvmArgs(...) }` reaches every run, `runGameTest` and `runClientGameTest` included. Dedicated-server runs read commands from standard input.
- **Force-loaded chunks tick like chunks near a player:** `TicketType.FORCED` has `FLAG_SIMULATION`, at `ChunkMap.FORCED_TICKET_LEVEL` (entity ticking). `ServerChunkCache` ticks every simulated chunk (`forEachBlockTickingChunk` → `DistanceManager.forEachEntityTickingChunk`) with no player-distance check, so they get random ticks and rain/snow ticks (`ServerLevel#tickChunk` → `tickPrecipitation`). Natural mob spawning still needs a player nearby.
- **`/forceload add`** takes at most 256 chunks per command. It generates the chunks it adds before returning, so the command itself can be one very long tick (up to 9 s here while adding 441 chunks in four commands).
- **`execute if loaded <pos>`** is true only once the chunk is `ENTITY_TICKING` and its entities are loaded (`ExecuteCommand#isChunkLoaded`). A datapack function of `execute unless loaded ... run return 0` lines ending in `return 1` tells a script when generation is done: the console logs "Function <id> returned 1".
- **Data pack format in 26.3:** `SharedConstants.DATA_PACK_FORMAT_MAJOR = 121`. `pack.mcmeta` needs `"min_format"` and `"max_format"` (no `pack_format`) for formats this new. A pack in `world/datapacks/` when a new world is created is enabled automatically.
- **Dedicated server properties for benchmarks:** `pause-when-empty-seconds=0` (the default 60 pauses ticking on an empty server), `max-tick-time=-1` (no watchdog while chunks generate). `save-off` stops autosaves during the measurement.
- **Sodium 0.9.4 (26.3)** runs on the Vulkan backend (lavapipe included). Its `LevelColorCache` keeps a box-blurred slice per `ColorResolver` and calls any registered resolver, so custom resolvers registered with Fabric's `ColorResolverRegistry` work; chunk meshes are rebuilt by vanilla's `levelExtractor.setSectionRangeDirty`. Blocks whose tint source isn't one of vanilla's are logged as "will not use per-vertex coloring": Sodium then colours them per block, like vanilla. Iris 1.12.3 turns off Sodium's sky mixin.
- **Fast-forward ceiling:** `/time rate`'s maximum is 1000 clock ticks per server tick, so a day takes at least 1.2 s and a 112-day year about 135 s.

## Not verified yet

- Whether a custom world clock (`almanac:year`) ticks on its own like the vanilla ones (it should, since `ServerClockManager.init` creates an instance for every registry entry) and how it is saved.
- How a custom world clock is saved (see above).
