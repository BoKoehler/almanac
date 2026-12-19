package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The classifier only decides biomes that ship no profile (modded ones, mostly), so these use facts a
 * modded biome could plausibly report. The GameTest compares it against the hand-tuned vanilla profiles.
 */
class BiomeClassifierTest {
	private static BiomeFacts facts(double temperature, double downfall, BiomeKind... kinds) {
		return new BiomeFacts(temperature, downfall, true, false, kinds.length == 0 ? Set.of() : EnumSet.of(kinds[0], kinds));
	}

	@Test
	void theNetherAndTheEndHaveNoSeasons() {
		ClimateProfile nether = BiomeClassifier.classify(new BiomeFacts(2.0, 0.0, false, false, Set.of(BiomeKind.NETHER, BiomeKind.HOT)));
		assertEquals(ClimateZone.ARID, nether.zone());
		assertEquals(40.0, nether.meanTemperature());
		assertEquals(0.0, nether.seasonalAmplitude());
		assertEquals(0.0, nether.diurnalRange());
		assertEquals(0.0, nether.moisture());

		ClimateProfile end = BiomeClassifier.classify(new BiomeFacts(0.5, 0.5, false, false, Set.of(BiomeKind.END)));
		assertEquals(ClimateZone.POLAR, end.zone());
		assertEquals(0.0, end.seasonalAmplitude());
	}

	@Test
	void cavesKeepASteadyTemperature() {
		ClimateProfile cave = BiomeClassifier.classify(facts(0.5, 0.4, BiomeKind.CAVE));
		assertEquals(7.0, cave.meanTemperature(), 1e-9);
		assertEquals(0.0, cave.seasonalAmplitude());
		assertEquals(0.0, cave.diurnalRange());
		assertEquals(22.0, BiomeClassifier.classify(facts(5.0, 0.4, BiomeKind.CAVE)).meanTemperature());
	}

	@Test
	void waterBiomesStayMildUnlessFrozen() {
		assertEquals(ClimateZone.OCEANIC, BiomeClassifier.classify(facts(0.5, 0.5, BiomeKind.OCEAN)).zone());
		assertEquals(22.0, BiomeClassifier.classify(facts(0.5, 0.5, BiomeKind.OCEAN, BiomeKind.HOT)).meanTemperature());

		ClimateProfile frozenOcean = BiomeClassifier.classify(new BiomeFacts(0.0, 0.5, true, true, Set.of(BiomeKind.OCEAN)));
		assertEquals(ClimateZone.POLAR, frozenOcean.zone());
		assertTrue(frozenOcean.meanTemperature() < 0);

		// A river through a jungle must never freeze, whatever its land neighbours do.
		ClimateProfile river = BiomeClassifier.classify(facts(0.5, 0.5, BiomeKind.RIVER));
		assertEquals(ClimateZone.OCEANIC, river.zone());
		assertTrue(river.meanTemperature() - river.seasonalAmplitude() > 0);
		assertEquals(ClimateZone.POLAR, BiomeClassifier.classify(facts(0.0, 0.5, BiomeKind.RIVER, BiomeKind.SNOWY)).zone());
	}

	@Test
	void mountainsAreHighlandButWarmHillsAreNot() {
		ClimateProfile peak = BiomeClassifier.classify(facts(-0.7, 0.9, BiomeKind.MOUNTAIN, BiomeKind.PEAK));
		assertEquals(ClimateZone.HIGHLAND, peak.zone());
		assertEquals(-15.0, peak.meanTemperature());
		assertEquals(ClimateZone.HIGHLAND, BiomeClassifier.classify(facts(0.2, 0.3, BiomeKind.HILL)).zone());
		assertEquals(ClimateZone.TEMPERATE, BiomeClassifier.classify(facts(0.7, 0.6, BiomeKind.HILL)).zone());
		assertEquals(ClimateZone.TROPICAL, BiomeClassifier.classify(facts(2.0, 0.0, BiomeKind.SAVANNA, BiomeKind.WINDSWEPT)).zone());
	}

	@Test
	void namedLandTypesGetTheirZone() {
		assertEquals(ClimateZone.TROPICAL, BiomeClassifier.classify(facts(0.95, 0.9, BiomeKind.JUNGLE)).zone());
		ClimateProfile desert = BiomeClassifier.classify(new BiomeFacts(2.0, 0.0, false, false, Set.of(BiomeKind.DESERT)));
		assertEquals(ClimateZone.ARID, desert.zone());
		assertEquals(0.1, desert.moisture(), 1e-9, "a desert still gets its short rainy spell");
		assertEquals(ClimateZone.ARID, BiomeClassifier.classify(facts(2.0, 0.0, BiomeKind.BADLANDS)).zone());
		assertEquals(ClimateZone.BOREAL, BiomeClassifier.classify(facts(0.25, 0.8, BiomeKind.TAIGA)).zone());
		assertEquals(ClimateZone.POLAR, BiomeClassifier.classify(facts(0.0, 0.5, BiomeKind.SNOWY)).zone());
		assertEquals(0.3, BiomeClassifier.classify(facts(2.0, 0.0, BiomeKind.SAVANNA)).moisture(), 1e-9);
	}

	@Test
	void untaggedBiomesGoByTemperatureAndWetness() {
		assertEquals(ClimateZone.TROPICAL, BiomeClassifier.classify(facts(0.95, 0.9)).zone(), "rainforest");
		assertEquals(ClimateZone.ARID, BiomeClassifier.classify(new BiomeFacts(2.0, 0.0, false, false, Set.of())).zone(), "wasteland");
		assertEquals(ClimateZone.ARID, BiomeClassifier.classify(facts(1.2, 0.3, BiomeKind.HOT)).zone(), "hot scrub");
		assertEquals(ClimateZone.TROPICAL, BiomeClassifier.classify(facts(1.2, 0.9, BiomeKind.HOT, BiomeKind.WET)).zone(), "hot swamp");
		assertEquals(ClimateZone.BOREAL, BiomeClassifier.classify(facts(0.25, 0.6)).zone(), "cold woods");
		assertEquals(ClimateZone.POLAR, BiomeClassifier.classify(facts(0.0, 0.3)).zone(), "tundra");

		ClimateProfile meadow = BiomeClassifier.classify(facts(0.7, 0.6));
		assertEquals(ClimateZone.TEMPERATE, meadow.zone());
		assertEquals(11.0, meadow.meanTemperature(), 1e-9);
		assertEquals(18.0, BiomeClassifier.classify(facts(1.2, 0.4)).meanTemperature(), 1e-9, "temperate means are capped");
		assertEquals(0.0, BiomeClassifier.classify(facts(2.0, 0.5, BiomeKind.SNOWY)).meanTemperature(), 1e-9, "snowy means are capped");
	}

	@Test
	void anyInputGivesAUsableProfile() {
		BiomeKind[] all = BiomeKind.values();
		for (int i = 0; i < 20_000; i++) {
			double temperature = ClimateHash.signed(ClimateHash.hash(1, i, 0)) * 3.0;
			double downfall = ClimateHash.unit(ClimateHash.hash(1, i, 1)) * 1.2;
			EnumSet<BiomeKind> kinds = EnumSet.noneOf(BiomeKind.class);
			for (int k = 0; k < 3; k++) {
				if (ClimateHash.unit(ClimateHash.hash(1, i, 2 + k)) < 0.5) {
					kinds.add(all[(int) (ClimateHash.unit(ClimateHash.hash(1, i, 10 + k)) * all.length)]);
				}
			}
			BiomeFacts facts = new BiomeFacts(temperature, downfall, ClimateHash.unit(ClimateHash.hash(1, i, 5)) < 0.8, ClimateHash.unit(ClimateHash.hash(1, i, 6)) < 0.05, kinds);
			ClimateProfile profile = BiomeClassifier.classify(facts);
			assertEquals(profile, BiomeClassifier.classify(facts), "same facts, same profile");
			assertTrue(Double.isFinite(profile.meanTemperature()) && Double.isFinite(profile.moisture()), facts.toString());
			assertTrue(profile.meanTemperature() >= -15.0 && profile.meanTemperature() <= 40.0, facts + " -> " + profile);
			assertFalse(profile.moisture() < 0, facts.toString());
		}
	}
}
