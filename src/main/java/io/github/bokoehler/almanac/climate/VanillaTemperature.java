package io.github.bokoehler.almanac.climate;

/**
 * Converts between degrees Celsius and Minecraft's biome temperature scale.
 *
 * <p>Vanilla snows where the biome temperature is below 0.15, so 0.15 is 0 °C. One unit of vanilla
 * temperature is 20 °C, which puts plains (0.8) at a 13 °C yearly mean and a 1-block climb above y=80
 * at the same cooling vanilla uses (0.05 per 40 blocks).
 */
public final class VanillaTemperature {
	/** Vanilla's rain/snow threshold ({@code Biome#warmEnoughToRain} checks {@code >= 0.15F}). */
	public static final double FREEZING_POINT = 0.15;
	public static final double CELSIUS_PER_UNIT = 20.0;

	private VanillaTemperature() {
	}

	public static double toVanilla(double celsius) {
		return FREEZING_POINT + celsius / CELSIUS_PER_UNIT;
	}

	public static double toCelsius(double vanilla) {
		return (vanilla - FREEZING_POINT) * CELSIUS_PER_UNIT;
	}
}
