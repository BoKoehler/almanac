package io.github.bokoehler.almanac.climate;

/**
 * Every part of the climate at one place and moment, for debug tools and the almanac's explanations.
 * {@link #temperature()} is exactly what {@link ClimateModel#sample} returns.
 *
 * @param profile          the place's climate profile
 * @param yearFraction     the moment of the year as the place experiences it (0 is the first day of spring)
 * @param mean             the profile's yearly mean, °C
 * @param seasonal         the seasonal curve at this moment, °C
 * @param yearCharacter    this year's traits and wobble, °C
 * @param timeOfDay        the day/night swing at this hour, °C
 * @param altitude         cooling above y=80, °C (zero or negative)
 * @param seasonalWetness  the zone's rainy-season factor at this moment (1 is average)
 * @param yearWetness      this year's wetness factor (1 is an ordinary year)
 * @param daylight         fraction of the day the sun is up
 * @param cloudiness       0 for clear skies to 1 for rain
 */
public record ClimateBreakdown(
		ClimateProfile profile,
		double yearFraction,
		double mean,
		double seasonal,
		double yearCharacter,
		double timeOfDay,
		double altitude,
		double seasonalWetness,
		double yearWetness,
		double daylight,
		double cloudiness) {

	/** Temperature now, in °C. */
	public double temperature() {
		return dailyMean() + timeOfDay + altitude;
	}

	/** The day's mean temperature at or below y=80, in °C. */
	public double dailyMean() {
		return mean + seasonal + yearCharacter;
	}

	/** Wetness now, on vanilla's downfall scale. */
	public double moisture() {
		return profile.moisture() * seasonalWetness * yearWetness;
	}

	public ClimateSample sample() {
		return new ClimateSample(temperature(), moisture(), daylight);
	}
}
