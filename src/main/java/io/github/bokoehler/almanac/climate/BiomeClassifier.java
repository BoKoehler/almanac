package io.github.bokoehler.almanac.climate;

/**
 * Works out a climate profile for any biome from its temperature, downfall and tags. Vanilla biomes
 * ship hand-tuned profiles as JSON; this covers modded biomes, and fills in any value a JSON profile
 * leaves out.
 *
 * <p>Rules, first match wins:
 * <ol>
 * <li>Nether and End biomes get a constant climate with no seasons.
 * <li>Caves stay at a steady temperature all year.
 * <li>Oceans, beaches, shores, rivers and mushroom islands are oceanic (frozen variants are polar).
 *     Water keeps them mild, so a river through a jungle never freezes.
 * <li>Peaks, slopes, windswept and cold mountains are highland.
 * <li>Jungles and savannas are tropical; deserts and badlands are arid.
 * <li>Taigas are boreal; anything else snowy or icy is polar.
 * <li>The rest go by temperature and wetness: hot and wet is tropical, hot and dry is arid, cool is
 *     boreal, everything else temperate.
 * </ol>
 *
 * <p>Mean temperatures follow vanilla's scale ({@link VanillaTemperature}: 0.15 is 0 °C, 1 unit is
 * 20 °C), except where that scale is unrealistic: vanilla gives jungles 0.95 (16 °C) and deserts 2.0
 * (37 °C), so tropical and arid zones use fixed means instead.
 */
public final class BiomeClassifier {
	private BiomeClassifier() {
	}

	public static ClimateProfile classify(BiomeFacts facts) {
		double linear = VanillaTemperature.toCelsius(facts.temperature());
		double moisture = facts.downfall();
		boolean icy = facts.frozen() || facts.isAny(BiomeKind.SNOWY, BiomeKind.ICY) || facts.temperature() < 0.1;

		if (facts.is(BiomeKind.NETHER)) {
			double mean = facts.is(BiomeKind.COLD) ? 15.0 : facts.is(BiomeKind.HOT) || facts.temperature() >= 1.0 ? 40.0 : 28.0;
			return seasonless(ClimateZone.ARID, mean, 0.0);
		}
		if (facts.is(BiomeKind.END)) {
			return seasonless(ClimateZone.POLAR, 5.0, 0.0);
		}
		if (facts.is(BiomeKind.CAVE)) {
			return seasonless(ClimateZone.TEMPERATE, Math.clamp(linear, 6.0, 22.0), moisture);
		}

		if (facts.isAny(BiomeKind.OCEAN, BiomeKind.DEEP_OCEAN)) {
			if (icy) {
				return amplitude(ClimateProfile.of(ClimateZone.POLAR, -4.0, moisture), 8.0, 3.0);
			}
			if (facts.is(BiomeKind.HOT)) {
				return amplitude(ClimateProfile.of(ClimateZone.OCEANIC, 22.0, moisture), 3.0, ClimateZone.OCEANIC.diurnalRange());
			}
			return ClimateProfile.of(ClimateZone.OCEANIC, facts.is(BiomeKind.COLD) ? 5.0 : 11.0, moisture);
		}
		if (facts.isAny(BiomeKind.BEACH, BiomeKind.STONY_SHORE)) {
			if (icy) {
				return ClimateProfile.of(ClimateZone.POLAR, polarMean(linear), moisture);
			}
			if (facts.is(BiomeKind.COLD) || facts.is(BiomeKind.STONY_SHORE)) {
				return amplitude(ClimateProfile.of(ClimateZone.OCEANIC, 4.0, moisture), 7.0, ClimateZone.OCEANIC.diurnalRange());
			}
			double mean = facts.is(BiomeKind.HOT) ? 20.0 : 14.0;
			return amplitude(ClimateProfile.of(ClimateZone.OCEANIC, mean, moisture), 6.0, ClimateZone.OCEANIC.diurnalRange());
		}
		if (facts.is(BiomeKind.RIVER)) {
			if (icy) {
				return ClimateProfile.of(ClimateZone.POLAR, polarMean(linear), moisture);
			}
			return ClimateProfile.of(ClimateZone.OCEANIC, 10.0, moisture);
		}
		if (facts.is(BiomeKind.MUSHROOM)) {
			return ClimateProfile.of(ClimateZone.OCEANIC, 14.0, moisture);
		}

		boolean savanna = facts.is(BiomeKind.SAVANNA);
		if (!savanna && (facts.isAny(BiomeKind.PEAK, BiomeKind.SLOPE, BiomeKind.WINDSWEPT)
				|| facts.isAny(BiomeKind.MOUNTAIN, BiomeKind.HILL) && (facts.temperature() < 0.6 || facts.is(BiomeKind.HOT)))) {
			return ClimateProfile.of(ClimateZone.HIGHLAND, Math.clamp(linear + 2.0, -15.0, 16.0), moisture);
		}
		if (facts.is(BiomeKind.JUNGLE)) {
			return ClimateProfile.of(ClimateZone.TROPICAL, 25.0, moisture);
		}
		if (savanna) {
			double mean = facts.isAny(BiomeKind.PLATEAU, BiomeKind.WINDSWEPT) ? 22.0 : 25.0;
			return ClimateProfile.of(ClimateZone.TROPICAL, mean, Math.max(moisture, 0.3));
		}
		if (facts.is(BiomeKind.DESERT)) {
			return ClimateProfile.of(ClimateZone.ARID, 24.0, Math.max(moisture, 0.1));
		}
		if (facts.is(BiomeKind.BADLANDS)) {
			return ClimateProfile.of(ClimateZone.ARID, 20.0, Math.max(moisture, 0.1));
		}
		if (facts.is(BiomeKind.TAIGA)) {
			return ClimateProfile.of(ClimateZone.BOREAL, Math.clamp(linear, -10.0, 6.0), moisture);
		}
		if (icy) {
			return ClimateProfile.of(ClimateZone.POLAR, polarMean(linear), moisture);
		}

		boolean wet = moisture >= 0.7 || facts.is(BiomeKind.WET);
		boolean dry = !facts.hasPrecipitation() || facts.is(BiomeKind.DRY) || moisture <= 0.1;
		if (facts.temperature() >= 1.5 || facts.is(BiomeKind.HOT)) {
			return wet && !dry
					? ClimateProfile.of(ClimateZone.TROPICAL, 25.0, moisture)
					: ClimateProfile.of(ClimateZone.ARID, 24.0, Math.max(moisture, 0.1));
		}
		if (facts.temperature() >= 0.95 && wet) {
			return ClimateProfile.of(ClimateZone.TROPICAL, 25.0, moisture);
		}
		if (facts.temperature() < 0.35 || facts.is(BiomeKind.COLD)) {
			return ClimateProfile.of(ClimateZone.BOREAL, Math.clamp(linear, -10.0, 6.0), moisture);
		}
		return ClimateProfile.of(ClimateZone.TEMPERATE, Math.min(linear, 18.0), moisture);
	}

	/** Snowy and icy biomes average at or below freezing, even if a mod tags a warm biome snowy. */
	private static double polarMean(double linear) {
		return Math.clamp(linear, -15.0, 0.0);
	}

	/** A climate with no seasons and no day/night swing: caves, the Nether, the End. */
	public static ClimateProfile seasonless(ClimateZone zone, double meanTemperature, double moisture) {
		return new ClimateProfile(zone, meanTemperature, 0.0, 0.0, zone.seasonalLag(), zone.latitude(), moisture);
	}

	private static ClimateProfile amplitude(ClimateProfile profile, double seasonalAmplitude, double diurnalRange) {
		return new ClimateProfile(profile.zone(), profile.meanTemperature(), seasonalAmplitude, diurnalRange,
				profile.seasonalLag(), profile.latitude(), profile.moisture());
	}
}
