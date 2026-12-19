package io.github.bokoehler.almanac.climate;

/**
 * The climate at one place and moment.
 *
 * @param temperature air temperature in °C
 * @param moisture    wetness on vanilla's downfall scale (0 dry to about 1 wet; can go higher in a wet season)
 * @param daylight    how much of the day the sun is up, 0 (polar night) to 1 (midnight sun)
 */
public record ClimateSample(double temperature, double moisture, double daylight) {
	public boolean freezing() {
		return temperature < 0.0;
	}
}
