package io.github.bokoehler.almanac.climate;

/**
 * Cooling with height. Matches vanilla's own height adjustment ({@code Biome#getHeightAdjustedTemperature}
 * lowers temperature by 0.05 per 40 blocks above y=80), so Almanac's snow line agrees with vanilla's.
 */
public final class Altitude {
	public static final int REFERENCE_Y = 80;
	/** 0.025 °C per block: 2.5 °C colder 100 blocks above y=80. */
	public static final double COOLING_PER_BLOCK = 0.05 / 40.0 * VanillaTemperature.CELSIUS_PER_UNIT;

	private Altitude() {
	}

	/** Temperature change at height {@code y}, in °C (zero at or below y=80, negative above). */
	public static double offset(double y) {
		return y <= REFERENCE_Y ? 0.0 : -(y - REFERENCE_Y) * COOLING_PER_BLOCK;
	}
}
