package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VanillaScaleTest {
	@Test
	void freezingPointIsVanillasSnowThreshold() {
		assertEquals(0.15, VanillaTemperature.toVanilla(0.0), 1e-12);
		assertEquals(0.0, VanillaTemperature.toCelsius(0.15), 1e-12);
		assertEquals(13.0, VanillaTemperature.toCelsius(0.8), 1e-9); // plains
		assertEquals(-7.5, VanillaTemperature.toCelsius(VanillaTemperature.toVanilla(-7.5)), 1e-12);
	}

	@Test
	void altitudeCoolsLikeVanilla() {
		assertEquals(0.0, Altitude.offset(-30));
		assertEquals(0.0, Altitude.offset(80));
		// Vanilla: 0.05 biome temperature per 40 blocks above y=80.
		double vanillaDrop = 0.05 / 40.0 * (200 - 80);
		assertEquals(-vanillaDrop * VanillaTemperature.CELSIUS_PER_UNIT, Altitude.offset(200), 1e-9);
		assertEquals(-3.0, Altitude.offset(200), 1e-9);
	}
}
