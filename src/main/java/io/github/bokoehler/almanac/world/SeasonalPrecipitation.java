package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.climate.Altitude;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.climate.ClimateModel;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.YearVariation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Rain or snow by Almanac's temperature (the design's review decision #3).
 *
 * <p>Vanilla picks rain or snow from a biome's fixed temperature. Instead of changing that temperature
 * (which also drives world generation and runs on worldgen threads), small mixins wrap the few places
 * that ask a biome what falls on it while it rains: {@code Level.precipitationAt} (wet entities,
 * lightning, fire), {@code ClientLevel.getPrecipitationAt} (what is drawn and heard), and
 * {@code ServerLevel.tickPrecipitation} (cauldrons, and vanilla's own snow layers and ice, which now
 * form only where vanilla and Almanac both say it is cold). World generation keeps the base climate.
 *
 * <ul>
 *   <li>Biomes where vanilla never rains ({@code has_precipitation: false}: deserts, savannas,
 *       badlands) stay dry; their wet season shows in their colours instead.</li>
 *   <li>Snow falls below {@value #SNOW_BELOW} °C, by the same temperature {@code /almanac here} shows.</li>
 *   <li>In the dry season of a tropical or monsoon biome nothing falls, as in a vanilla desert.</li>
 *   <li>Rivers, beaches and stony shores take the temperature of the land beside them when that is
 *       colder, so a river through a snowy forest gets snow too. Only chunks that are already loaded are
 *       looked at.</li>
 * </ul>
 *
 * <p>Server and client run the same code on the same synced inputs, so what a player sees falling is
 * what the server decides. The per-place temperatures are worked out once per tick per climate profile
 * and cached per thread, so a call costs a couple of map reads.
 */
public final class SeasonalPrecipitation {
	/** Snow falls below this temperature, in °C. */
	public static final double SNOW_BELOW = 0.0;
	/** Nothing falls where the zone's rainy-season factor is below this: tropical and monsoon dry seasons. */
	public static final double DRY_SEASON_BELOW = 0.35;

	/** How long a neighbour search with unloaded chunks beside it is trusted, in ticks. */
	private static final int INCOMPLETE_NEIGHBOURS_TTL = 200;
	/** How long a complete neighbour search is trusted, so {@code /fillbiome} is noticed within a day. */
	private static final int COMPLETE_NEIGHBOURS_TTL = 24_000;
	private static final int NEIGHBOUR_CACHE_SIZE = 4096;
	private static final ClimateProfile[] NO_PROFILES = new ClimateProfile[0];

	private static final ThreadLocal<Frame> FRAMES = new ThreadLocal<>();
	private static final ThreadLocal<Map<Level, NeighbourCache>> NEIGHBOURS = ThreadLocal.withInitial(WeakHashMap::new);

	private SeasonalPrecipitation() {
	}

	/**
	 * What falls at {@code pos}, given what vanilla would let fall there. Called from the mixins while
	 * it rains.
	 */
	public static Biome.Precipitation adjust(Level level, Biome biome, BlockPos pos, Biome.Precipitation vanilla) {
		if (vanilla == Biome.Precipitation.NONE) {
			return vanilla;
		}
		Frame frame = frame(level);
		if (frame == null) {
			return vanilla;
		}
		BiomeClimateTable.Entry entry = BiomeClimates.entry(level, biome);
		Place place = frame.place(entry.profile());
		if (place.seasonalWetness() < DRY_SEASON_BELOW) {
			return Biome.Precipitation.NONE;
		}
		return frame.temperature(level, entry, place, pos) < SNOW_BELOW ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}

	/**
	 * Whether Almanac lets vanilla's own snow layers and ice form at {@code pos}: cold enough, or the
	 * feature is off. Vanilla still has to agree.
	 */
	public static boolean coldEnough(Level level, Biome biome, BlockPos pos) {
		Frame frame = frame(level);
		if (frame == null) {
			return true;
		}
		BiomeClimateTable.Entry entry = BiomeClimates.entry(level, biome);
		return frame.temperature(level, entry, frame.place(entry.profile()), pos) < SNOW_BELOW;
	}

	/** The temperature rain or snow is decided by at {@code pos}, in °C, or NaN if the feature is off. */
	public static double temperature(Level level, Holder<Biome> biome, BlockPos pos) {
		Frame frame = frame(level);
		if (frame == null) {
			return Double.NaN;
		}
		BiomeClimateTable.Entry entry = BiomeClimates.entry(level, biome);
		return frame.temperature(level, entry, frame.place(entry.profile()), pos);
	}

	/** Whether nothing falls at a biome right now because it is in its dry season. */
	public static boolean drySeason(Level level, Holder<Biome> biome) {
		Frame frame = frame(level);
		return frame != null && frame.place(BiomeClimates.entry(level, biome).profile()).seasonalWetness() < DRY_SEASON_BELOW;
	}

	public static boolean enabled(Level level) {
		return WorldClimate.settings(level).seasonalPrecipitation();
	}

	/** This tick's inputs for this thread and level, or {@code null} when the feature is off. */
	private static @Nullable Frame frame(Level level) {
		Frame frame = FRAMES.get();
		long gameTime = level.getGameTime();
		long clock = level.getOverworldClockTime();
		BiomeClimateTable table = BiomeClimates.table(level);
		if (frame != null && frame.level == level && frame.gameTime == gameTime && frame.clock == clock && frame.table == table) {
			return frame.enabled ? frame : null;
		}
		ClimateSettings settings = WorldClimate.settings(level);
		frame = new Frame(level, gameTime, clock, table, settings.seasonalPrecipitation(), settings.variation(),
				AlmanacCalendar.today(level), level.getRainLevel(1.0F));
		FRAMES.set(frame);
		return frame.enabled ? frame : null;
	}

	/** The temperature at y=80 and the rainy-season factor of one profile, this tick. */
	private record Place(double temperatureAt80, double seasonalWetness) {
	}

	private static final class Frame {
		final Level level;
		final long gameTime;
		final long clock;
		final @Nullable BiomeClimateTable table;
		final boolean enabled;
		private final YearVariation variation;
		private final CalendarDate date;
		private final double dayFraction;
		private final double cloudiness;
		private final Map<ClimateProfile, Place> places = new IdentityHashMap<>();

		Frame(Level level, long gameTime, long clock, @Nullable BiomeClimateTable table, boolean enabled,
				YearVariation variation, CalendarDate date, double cloudiness) {
			this.level = level;
			this.gameTime = gameTime;
			this.clock = clock;
			this.table = table;
			this.enabled = enabled;
			this.variation = variation;
			this.date = date;
			this.dayFraction = DayCounter.fractionOfDay(clock);
			this.cloudiness = cloudiness;
		}

		Place place(ClimateProfile profile) {
			Place place = places.get(profile);
			if (place == null) {
				ClimateBreakdown breakdown = ClimateModel.breakdown(profile, variation, date.year(),
						date.yearProgress(dayFraction), dayFraction, Altitude.REFERENCE_Y, cloudiness);
				place = new Place(breakdown.temperature(), breakdown.seasonalWetness());
				places.put(profile, place);
			}
			return place;
		}

		double temperature(Level level, BiomeClimateTable.Entry entry, Place place, BlockPos pos) {
			double altitude = Altitude.offset(pos.getY());
			double temperature = place.temperatureAt80() + altitude;
			if (!entry.thinWater() || temperature < SNOW_BELOW) {
				return temperature;
			}
			for (ClimateProfile land : neighbours(level, table, pos)) {
				temperature = Math.min(temperature, place(land).temperatureAt80() + altitude);
			}
			return temperature;
		}
	}

	// ---- Land beside rivers and beaches ----

	private static ClimateProfile[] neighbours(Level level, @Nullable BiomeClimateTable table, BlockPos pos) {
		Map<Level, NeighbourCache> caches = NEIGHBOURS.get();
		NeighbourCache cache = caches.get(level);
		if (cache == null || cache.table != table) {
			cache = new NeighbourCache(table);
			caches.put(level, cache);
		}
		int chunkX = SectionPos.blockToSectionCoord(pos.getX());
		int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
		long key = ChunkPos.pack(chunkX, chunkZ);
		Neighbours found = cache.get(key);
		long now = level.getGameTime();
		if (found == null || now > found.validUntil() || now < found.validUntil() - COMPLETE_NEIGHBOURS_TTL) {
			found = search(level, chunkX, chunkZ, now);
			cache.put(key, found);
		}
		return found.profiles();
	}

	/**
	 * The distinct land climates in the 3x3 chunks around a chunk, sampled every 8 blocks at the
	 * surface. Never loads a chunk: off the server thread the server reports none loaded.
	 */
	private static Neighbours search(Level level, int chunkX, int chunkZ, long now) {
		List<ClimateProfile> found = new ArrayList<>(4);
		boolean complete = true;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX + dx, chunkZ + dz);
				if (chunk == null) {
					complete = false;
					continue;
				}
				for (int localZ = 4; localZ < 16; localZ += 8) {
					for (int localX = 4; localX < 16; localX += 8) {
						int x = SectionPos.sectionToBlockCoord(chunkX + dx) + localX;
						int z = SectionPos.sectionToBlockCoord(chunkZ + dz) + localZ;
						int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, localX, localZ);
						Holder<Biome> biome = chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
						BiomeClimateTable.Entry entry = BiomeClimates.entry(level, biome);
						if (!entry.thinWater() && !containsSame(found, entry.profile())) {
							found.add(entry.profile());
						}
					}
				}
			}
		}
		ClimateProfile[] profiles = found.isEmpty() ? NO_PROFILES : found.toArray(NO_PROFILES);
		return new Neighbours(profiles, now + (complete ? COMPLETE_NEIGHBOURS_TTL : INCOMPLETE_NEIGHBOURS_TTL));
	}

	private static boolean containsSame(List<ClimateProfile> profiles, ClimateProfile profile) {
		for (ClimateProfile existing : profiles) {
			if (existing == profile) {
				return true;
			}
		}
		return false;
	}

	private record Neighbours(ClimateProfile[] profiles, long validUntil) {
	}

	/** Least recently used chunks are forgotten first. One per level per thread, so never shared. */
	private static final class NeighbourCache extends LinkedHashMap<Long, Neighbours> {
		final @Nullable BiomeClimateTable table;

		NeighbourCache(@Nullable BiomeClimateTable table) {
			super(256, 0.75F, true);
			this.table = table;
		}

		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Neighbours> eldest) {
			return size() > NEIGHBOUR_CACHE_SIZE;
		}
	}
}
