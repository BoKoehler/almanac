package io.github.bokoehler.almanac.climate;

/**
 * Puts the pieces together:
 *
 * <pre>
 * temperature = yearly mean + seasonal curve (with lag) + this year's character
 *             + time of day + altitude
 * moisture    = yearly wetness x the zone's rainy-season pattern x this year's character
 * daylight    = day length for the zone's latitude
 * </pre>
 *
 * <p>The parts that change only once a day ({@link #dailyMean}) are kept separate from the parts that
 * change within the day, so callers on hot paths can work out the daily part once and cache it.
 * Microclimate (shelter, caves, heat sources) and weather other than cloud cover come later and add on top.
 */
public final class ClimateModel {
	private ClimateModel() {
	}

	/**
	 * The climate at one place and moment.
	 *
	 * @param year         1-based calendar year
	 * @param yearFraction how far through the year, 0 (first day of spring) to 1
	 * @param dayFraction  how far through the day from sunrise (clock tick 0), 0 to 1
	 * @param y            block height
	 * @param cloudiness   0 for clear skies to 1 for full overcast or rain
	 */
	public static ClimateSample sample(ClimateProfile profile, YearVariation variation, long year, double yearFraction,
			double dayFraction, double y, double cloudiness) {
		double daylight = Daylight.dayLength(profile.latitude(), yearFraction);
		double temperature = dailyMean(profile, variation, year, yearFraction)
				+ DiurnalCycle.offset(dayFraction, profile.diurnalRange(), cloudiness, daylight)
				+ Altitude.offset(y);
		return new ClimateSample(temperature, moisture(profile, variation, year, yearFraction), daylight);
	}

	/** The day's mean temperature at or below y=80, in °C, before time of day and altitude. */
	public static double dailyMean(ClimateProfile profile, YearVariation variation, long year, double yearFraction) {
		double local = localYearFraction(profile, yearFraction);
		return profile.meanTemperature()
				+ SeasonalCurve.anomaly(local, profile.seasonalAmplitude(), profile.seasonalLag())
				+ variation.temperatureDelta(year, local, profile.personalitySensitivity());
	}

	/** Wetness at this moment of the year, on vanilla's downfall scale. */
	public static double moisture(ClimateProfile profile, YearVariation variation, long year, double yearFraction) {
		double local = localYearFraction(profile, yearFraction);
		return profile.moisture()
				* profile.zone().precipitation().factor(local)
				* variation.moistureFactor(year, local);
	}

	/**
	 * The moment of the year as the place itself experiences it: in the southern hemisphere, summer
	 * comes in the calendar's winter. (Only planet mode, a later feature, uses southern latitudes. Year
	 * traits there follow the local seasons but keep the calendar's year number.)
	 */
	private static double localYearFraction(ClimateProfile profile, double yearFraction) {
		return profile.southern() ? YearCycle.otherHemisphere(yearFraction) : YearCycle.wrap(yearFraction);
	}
}
