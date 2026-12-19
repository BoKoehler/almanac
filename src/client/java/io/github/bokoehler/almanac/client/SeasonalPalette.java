package io.github.bokoehler.almanac.client;

import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.SeasonalTints;
import io.github.bokoehler.almanac.climate.TintKind;
import io.github.bokoehler.almanac.climate.TintPatches;
import io.github.bokoehler.almanac.climate.TintSeason;
import io.github.bokoehler.almanac.climate.TintTransform;
import io.github.bokoehler.almanac.climate.YearVariation;
import io.github.bokoehler.almanac.world.BiomeClimates;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * One day's seasonal colours for every biome: the change to apply to each vanilla tint, per tint kind and
 * grove timing. Built on the client thread once a day; read by the chunk-building threads, which is safe
 * because nothing changes after construction.
 */
final class SeasonalPalette {
	/** Vanilla colours everywhere: used before joining a world and while the feature is off. */
	static final SeasonalPalette VANILLA = new SeasonalPalette(Map.of(), Map.of(), new TintPatches(0L), null);

	private final Map<Biome, TintTransform[][]> tints;
	private final Map<Biome, TintSeason> seasons;
	private final TintPatches patches;
	private final @Nullable CalendarDate date;

	private SeasonalPalette(Map<Biome, TintTransform[][]> tints, Map<Biome, TintSeason> seasons, TintPatches patches,
			@Nullable CalendarDate date) {
		this.tints = tints;
		this.seasons = seasons;
		this.patches = patches;
		this.date = date;
	}

	/** Today's colours for every biome in {@code level}'s registry. Cheap: about a thousand small sums. */
	static SeasonalPalette build(Level level, CalendarDate date, YearVariation variation, long climateSeed, double strength) {
		Map<Biome, TintTransform[][]> tints = new IdentityHashMap<>();
		Map<Biome, TintSeason> seasons = new IdentityHashMap<>();
		Map<ClimateProfile, TintTransform[][]> byProfile = new HashMap<>();
		double yearFraction = date.yearProgress(0.5);
		level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(holder -> {
			ClimateProfile profile = BiomeClimates.profile(level, holder);
			TintSeason season = SeasonalTints.season(profile, variation, date.year(), yearFraction);
			seasons.put(holder.value(), season);
			tints.put(holder.value(), byProfile.computeIfAbsent(profile, p -> transforms(season, strength)));
		});
		return new SeasonalPalette(tints, seasons, new TintPatches(climateSeed), date);
	}

	private static TintTransform[][] transforms(TintSeason season, double strength) {
		TintKind[] kinds = TintKind.values();
		TintTransform[][] result = new TintTransform[kinds.length][];
		for (TintKind kind : kinds) {
			result[kind.ordinal()] = SeasonalTints.transforms(kind, season, strength);
		}
		return result;
	}

	/** The seasonal colour for a vanilla tint at one spot. Called from chunk-building threads. */
	int apply(TintKind kind, Biome biome, double x, double z, int vanilla) {
		TintTransform[][] biomeTints = tints.get(biome);
		if (biomeTints == null) {
			return vanilla;
		}
		return biomeTints[kind.ordinal()][patches.index(x, z)].apply(vanilla);
	}

	/**
	 * The most any tint differs between this palette and {@code other}, in 0–255 steps: infinite when they
	 * cover different biomes (a new world, or the server's biome list changed).
	 */
	double maxDifference(SeasonalPalette other) {
		if (!tints.keySet().equals(other.tints.keySet())) {
			return Double.POSITIVE_INFINITY;
		}
		double worst = 0.0;
		for (Map.Entry<Biome, TintTransform[][]> entry : tints.entrySet()) {
			TintTransform[][] mine = entry.getValue();
			TintTransform[][] theirs = other.tints.get(entry.getKey());
			if (mine == theirs) {
				continue;
			}
			for (int kind = 0; kind < mine.length; kind++) {
				for (int step = 0; step < mine[kind].length; step++) {
					worst = Math.max(worst, mine[kind][step].maxDifference(theirs[kind][step]));
				}
			}
		}
		return worst;
	}

	/** What today's colours were worked out from for {@code biome}, or {@code null} with vanilla colours. */
	@Nullable TintSeason season(Holder<Biome> biome) {
		return seasons.get(biome.value());
	}

	/** The day these colours are for, or {@code null} for vanilla colours. */
	@Nullable CalendarDate date() {
		return date;
	}

	boolean isVanilla() {
		return tints.isEmpty();
	}
}
