package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProfileOverrideTest {
	private static final ClimateProfile BEACH = new ClimateProfile(ClimateZone.OCEANIC, 14.0, 6.0, 4.0, 0.12, 45.0, 0.4);

	private static ProfileOverride override(ClimateZone zone, Double mean, Double amplitude) {
		return new ProfileOverride(Optional.ofNullable(zone), Optional.ofNullable(mean), Optional.ofNullable(amplitude),
				Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
	}

	@Test
	void anEmptyOverrideKeepsTheClassifiedProfile() {
		assertEquals(BEACH, ProfileOverride.EMPTY.applyTo(BEACH));
	}

	@Test
	void onlyTheGivenFieldsChange() {
		ClimateProfile warmer = override(null, 18.0, null).applyTo(BEACH);
		assertEquals(18.0, warmer.meanTemperature());
		assertEquals(6.0, warmer.seasonalAmplitude());
		assertEquals(ClimateZone.OCEANIC, warmer.zone());
	}

	@Test
	void namingTheSameZoneKeepsTheClassifiersFineTuning() {
		assertEquals(BEACH, override(ClimateZone.OCEANIC, null, null).applyTo(BEACH));
	}

	@Test
	void aNewZoneBringsItsOwnSwingsButKeepsTheMeanAndMoisture() {
		ClimateProfile boreal = override(ClimateZone.BOREAL, null, null).applyTo(BEACH);
		assertEquals(ClimateZone.BOREAL, boreal.zone());
		assertEquals(ClimateZone.BOREAL.seasonalAmplitude(), boreal.seasonalAmplitude());
		assertEquals(ClimateZone.BOREAL.diurnalRange(), boreal.diurnalRange());
		assertEquals(ClimateZone.BOREAL.latitude(), boreal.latitude());
		assertEquals(14.0, boreal.meanTemperature());
		assertEquals(0.4, boreal.moisture());

		assertEquals(3.0, override(ClimateZone.BOREAL, null, 3.0).applyTo(BEACH).seasonalAmplitude(), "an explicit value still wins");
	}

	@Test
	void aHigherPackOverridesOnlyTheFieldsItSets() {
		ProfileOverride bundled = new ProfileOverride(Optional.of(ClimateZone.TEMPERATE), Optional.of(13.0), Optional.empty(),
				Optional.of(6.0), Optional.of(0.09), Optional.empty(), Optional.of(0.9));
		ProfileOverride datapack = override(null, 16.0, 10.0);
		ProfileOverride merged = datapack.over(bundled);
		assertEquals(Optional.of(ClimateZone.TEMPERATE), merged.zone());
		assertEquals(Optional.of(16.0), merged.meanTemperature());
		assertEquals(Optional.of(10.0), merged.seasonalAmplitude());
		assertEquals(Optional.of(6.0), merged.diurnalRange());
		assertEquals(Optional.of(0.09), merged.seasonalLag());
		assertEquals(Optional.empty(), merged.latitude());
		assertEquals(Optional.of(0.9), merged.moisture());
		assertEquals(bundled, ProfileOverride.EMPTY.over(bundled));
	}
}
