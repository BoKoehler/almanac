package io.github.bokoehler.almanac.climate;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonalTintsTest {
	private static final int DAYS = 112;
	private static final YearVariation NORMAL = YearVariation.none();

	// Vanilla's colours for the biomes below, from the colour maps.
	private static final int FOREST_FOLIAGE = 0x59AE30;
	private static final int JUNGLE_FOLIAGE = 0x30BB0B;
	private static final int BIRCH = 0x80A755;
	private static final int SPRUCE = 0x619961;
	private static final int SAVANNA_GRASS = 0xBFB755;
	private static final int PLAINS_GRASS = 0x91BD59;
	private static final int WATER = 0x3F76E4;

	private static final ClimateProfile FOREST = BiomeClassifier.classify(facts(0.7, 0.8));
	private static final ClimateProfile PLAINS = BiomeClassifier.classify(facts(0.8, 0.4));
	private static final ClimateProfile TAIGA = BiomeClassifier.classify(facts(0.25, 0.8, BiomeKind.TAIGA));
	private static final ClimateProfile SNOWY = BiomeClassifier.classify(
			new BiomeFacts(0.0, 0.5, true, true, EnumSet.of(BiomeKind.SNOWY)));
	private static final ClimateProfile JUNGLE = BiomeClassifier.classify(facts(0.95, 0.9, BiomeKind.JUNGLE));
	private static final ClimateProfile SAVANNA = BiomeClassifier.classify(facts(2.0, 0.0, BiomeKind.SAVANNA));

	private static BiomeFacts facts(double temperature, double downfall, BiomeKind... kinds) {
		return new BiomeFacts(temperature, downfall, true, false, kinds.length == 0 ? Set.of() : EnumSet.of(kinds[0], kinds));
	}

	private static TintSeason day(ClimateProfile profile, int day) {
		return SeasonalTints.season(profile, NORMAL, 1, (day + 0.5) / DAYS);
	}

	private static int tint(TintKind kind, ClimateProfile profile, int day, int vanilla) {
		return SeasonalTints.transform(kind, day(profile, day), 0.0, 1.0).apply(vanilla);
	}

	private static int red(int c) {
		return (c >> 16) & 0xFF;
	}

	private static int green(int c) {
		return (c >> 8) & 0xFF;
	}

	private static int blue(int c) {
		return c & 0xFF;
	}

	/** The day of the year with the strongest autumn colour (most red compared with green). */
	private static int peakAutumnDay(TintKind kind, ClimateProfile profile, int vanilla) {
		int best = 0;
		int bestScore = Integer.MIN_VALUE;
		for (int day = 0; day < DAYS; day++) {
			int c = tint(kind, profile, day, vanilla);
			int score = red(c) - green(c);
			if (score > bestScore) {
				bestScore = score;
				best = day;
			}
		}
		return best;
	}

	/** The first day of the year whose tint has more red than green, or -1. */
	private static int firstRedDay(TintKind kind, ClimateProfile profile, int vanilla) {
		for (int day = DAYS / 2; day < DAYS; day++) {
			int c = tint(kind, profile, day, vanilla);
			if (red(c) > green(c)) {
				return day;
			}
		}
		return -1;
	}

	@Test
	void strengthZeroAndTheNeutralSeasonLeaveVanillaColours() {
		for (TintKind kind : TintKind.values()) {
			for (int day = 0; day < DAYS; day += 7) {
				assertEquals(TintTransform.IDENTITY, SeasonalTints.transform(kind, day(FOREST, day), 0.3, 0.0));
			}
			assertEquals(TintTransform.IDENTITY, SeasonalTints.transform(kind, TintSeason.NEUTRAL, 0.0, 1.0), kind.name());
		}
	}

	@Test
	void forestsTurnInAutumnAndAreGreenInSummer() {
		int midSummer = 42;
		int summer = tint(TintKind.OAK, FOREST, midSummer, FOREST_FOLIAGE);
		assertTrue(TintTransformTest.channelDifference(0xFF000000 | FOREST_FOLIAGE, summer) <= 12,
				String.format("summer oak should look vanilla: %06X", summer & 0xFFFFFF));

		int peak = peakAutumnDay(TintKind.OAK, FOREST, FOREST_FOLIAGE);
		assertTrue(peak >= 63 && peak < 84, "oak colour should peak in mid or late autumn, day " + peak);

		int oak = tint(TintKind.OAK, FOREST, peak, FOREST_FOLIAGE);
		assertTrue(red(oak) > green(oak) + 40 && green(oak) > blue(oak), String.format("russet oak: %06X", oak & 0xFFFFFF));

		int birch = tint(TintKind.BIRCH, FOREST, peakAutumnDay(TintKind.BIRCH, FOREST, BIRCH), BIRCH);
		assertTrue(red(birch) > blue(birch) + 80 && green(birch) > blue(birch) + 60, String.format("gold birch: %06X", birch & 0xFFFFFF));

		int darkOak = tint(TintKind.DARK_OAK, FOREST, peakAutumnDay(TintKind.DARK_OAK, FOREST, FOREST_FOLIAGE), FOREST_FOLIAGE);
		assertTrue(red(darkOak) > 2 * green(darkOak), String.format("deep red dark oak: %06X", darkOak & 0xFFFFFF));
	}

	@Test
	void leavesAreBrownInWinterAndFreshInSpring() {
		int winter = tint(TintKind.OAK, FOREST, 98, FOREST_FOLIAGE);
		assertTrue(red(winter) >= green(winter) - 10 && blue(winter) < green(winter),
				String.format("dormant oak should be brown: %06X", winter & 0xFFFFFF));
		int lateSpring = tint(TintKind.OAK, FOREST, 24, FOREST_FOLIAGE);
		assertTrue(green(lateSpring) > red(lateSpring) + 40, String.format("late spring oak is green: %06X", lateSpring & 0xFFFFFF));
	}

	@Test
	void spruceStaysGreenAllYear() {
		for (ClimateProfile profile : new ClimateProfile[] {FOREST, TAIGA, SNOWY}) {
			for (int day = 0; day < DAYS; day++) {
				int c = tint(TintKind.SPRUCE, profile, day, SPRUCE);
				assertTrue(green(c) >= red(c) && green(c) >= blue(c) - 10, String.format("day %d: %06X", day, c & 0xFFFFFF));
			}
		}
	}

	@Test
	void colderClimatesTurnEarlier() {
		int taiga = firstRedDay(TintKind.OAK, TAIGA, FOREST_FOLIAGE);
		int forest = firstRedDay(TintKind.OAK, FOREST, FOREST_FOLIAGE);
		assertTrue(taiga > 0 && forest > 0, "both turn: taiga " + taiga + ", forest " + forest);
		assertTrue(taiga < forest, "taiga day " + taiga + " should be before forest day " + forest);
	}

	@Test
	void junglesNeverTurnButDryOutInTheDrySeason() {
		int wettest = 0;
		int driest = 0;
		double most = Double.NEGATIVE_INFINITY;
		double least = Double.POSITIVE_INFINITY;
		for (int day = 0; day < DAYS; day++) {
			TintSeason season = day(JUNGLE, day);
			assertEquals(0.0, season.deciduous(), 1e-9);
			int c = tint(TintKind.JUNGLE, JUNGLE, day, JUNGLE_FOLIAGE);
			assertTrue(green(c) > red(c) + 30, String.format("jungle stays green, day %d: %06X", day, c & 0xFFFFFF));
			if (season.wetness() > most) {
				most = season.wetness();
				wettest = day;
			}
			if (season.wetness() < least) {
				least = season.wetness();
				driest = day;
			}
		}
		int wet = tint(TintKind.JUNGLE, JUNGLE, wettest, JUNGLE_FOLIAGE);
		int dry = tint(TintKind.JUNGLE, JUNGLE, driest, JUNGLE_FOLIAGE);
		assertTrue(red(dry) > red(wet) + 20, String.format("dry season browner: dry %06X, wet %06X", dry & 0xFFFFFF, wet & 0xFFFFFF));
	}

	@Test
	void savannaGrassGreensUpInTheWetSeason() {
		int wetDay = 42;
		int dryDay = 98;
		assertTrue(day(SAVANNA, wetDay).wetness() > 0.4, "summer is the savanna's wet season");
		assertTrue(day(SAVANNA, dryDay).wetness() < -0.4, "winter is the savanna's dry season");
		int wet = tint(TintKind.GRASS, SAVANNA, wetDay, SAVANNA_GRASS);
		int dry = tint(TintKind.GRASS, SAVANNA, dryDay, SAVANNA_GRASS);
		assertTrue(green(wet) - red(wet) > green(dry) - red(dry) + 30,
				String.format("wet %06X should be much greener than dry %06X", wet & 0xFFFFFF, dry & 0xFFFFFF));
	}

	@Test
	void coldWinterNightsBringFrostAndDarkerWater() {
		assertTrue(day(SNOWY, 98).frost() > 0.9, "polar winter nights are far below freezing");
		assertEquals(0.0, day(SNOWY, 42).frost(), 1e-9, "polar summer nights stay above freezing");
		assertEquals(0.0, day(JUNGLE, 98).frost(), 1e-9);

		int winterGrass = tint(TintKind.GRASS, SNOWY, 98, PLAINS_GRASS);
		int summerGrass = tint(TintKind.GRASS, SNOWY, 42, PLAINS_GRASS);
		assertTrue(blue(winterGrass) > blue(summerGrass) + 25, "frost pales the grass toward blue-grey");

		int winterWater = tint(TintKind.WATER, TAIGA, 98, WATER);
		int summerWater = tint(TintKind.WATER, TAIGA, 42, WATER);
		assertEquals(0xFF000000 | WATER, summerWater, "summer water is vanilla");
		assertTrue(blue(winterWater) < blue(summerWater) - 20 && green(winterWater) < green(summerWater),
				String.format("cold water is darker: %06X", winterWater & 0xFFFFFF));
	}

	@Test
	void coloursChangeGraduallyFromDayToDay() {
		ClimateProfile[] profiles = {FOREST, PLAINS, TAIGA, SNOWY, JUNGLE, SAVANNA, ClimateProfile.of(ClimateZone.OCEANIC, 10.0, 1.0)};
		int steps = DAYS * 4;
		for (ClimateProfile profile : profiles) {
			for (TintKind kind : TintKind.values()) {
				TintTransform previous = null;
				for (int i = 0; i <= steps; i++) {
					TintSeason season = SeasonalTints.season(profile, NORMAL, 1, (double) i / steps);
					TintTransform transform = SeasonalTints.transform(kind, season, 0.0, 1.0);
					if (previous != null) {
						double change = transform.maxDifference(previous);
						assertTrue(change < 12.0, profile.zone() + " " + kind + " jumps by " + change + " at step " + i);
					}
					previous = transform;
				}
			}
		}
	}

	@Test
	void aWarmerDayMeansLessAutumnColour() {
		TintSeason early = new TintSeason(18.0, 0.8, 1.0, 1.0, 0.0, 0.0);
		TintSeason later = new TintSeason(10.0, 0.6, 1.0, 1.0, 0.0, 0.0);
		int warm = SeasonalTints.transform(TintKind.OAK, early, 0.0, 1.0).apply(FOREST_FOLIAGE);
		int cool = SeasonalTints.transform(TintKind.OAK, later, 0.0, 1.0).apply(FOREST_FOLIAGE);
		assertTrue(red(cool) - green(cool) > red(warm) - green(warm) + 30);
	}

	@Test
	void groveTimingShiftsTheTurn() {
		TintSeason turning = new TintSeason(14.0, 0.75, 1.0, 1.0, 0.0, 0.0);
		int early = SeasonalTints.transform(TintKind.OAK, turning, -1.0, 1.0).apply(FOREST_FOLIAGE);
		int late = SeasonalTints.transform(TintKind.OAK, turning, 1.0, 1.0).apply(FOREST_FOLIAGE);
		assertTrue(red(early) - green(early) > red(late) - green(late) + 15,
				String.format("early grove %06X should be redder than late grove %06X", early & 0xFFFFFF, late & 0xFFFFFF));
		TintTransform[] all = SeasonalTints.transforms(TintKind.OAK, turning, 1.0);
		assertEquals(SeasonalTints.PATCH_STEPS, all.length);
		assertNotEquals(all[0], all[SeasonalTints.PATCH_STEPS - 1]);
	}

	@Test
	void strongerSettingMeansStrongerColour() {
		TintSeason peak = day(FOREST, peakAutumnDay(TintKind.OAK, FOREST, FOREST_FOLIAGE));
		int half = SeasonalTints.transform(TintKind.OAK, peak, 0.0, 0.5).apply(FOREST_FOLIAGE);
		int full = SeasonalTints.transform(TintKind.OAK, peak, 0.0, 1.0).apply(FOREST_FOLIAGE);
		int max = SeasonalTints.transform(TintKind.OAK, peak, 0.0, 9.0).apply(FOREST_FOLIAGE);
		assertTrue(red(half) - green(half) < red(full) - green(full));
		assertTrue(red(full) - green(full) <= red(max) - green(max));
		assertEquals(SeasonalTints.transform(TintKind.OAK, peak, 0.0, SeasonalTints.MAX_STRENGTH),
				SeasonalTints.transform(TintKind.OAK, peak, 0.0, 9.0), "strength is capped");
	}

	@Test
	void typicalRainIsBelowAverageWhereRainComesInOneSeason() {
		for (PrecipitationRegime regime : PrecipitationRegime.values()) {
			assertTrue(regime.typicalFactor() > 0.0 && regime.typicalFactor() <= 1.0 + 1e-9, regime.name());
		}
		assertTrue(PrecipitationRegime.TEMPERATE.typicalFactor() > 0.95);
		assertTrue(PrecipitationRegime.ARID.typicalFactor() < 0.6);
	}
}
