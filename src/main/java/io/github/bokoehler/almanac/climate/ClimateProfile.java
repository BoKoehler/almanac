package io.github.bokoehler.almanac.climate;

/**
 * Everything the climate engine needs to know about a place that doesn't change over time. Biome
 * profiles build one of these per biome. Out-of-range values are clamped, so a bad datapack value can
 * never produce nonsense.
 *
 * @param zone              decides the precipitation pattern
 * @param meanTemperature   yearly mean temperature at or below y=80, in °C
 * @param seasonalAmplitude half the difference between the warmest and coldest daily means, in °C
 * @param diurnalRange      difference between the warmest and coldest hour of a clear day, in °C
 * @param seasonalLag       how long after the solstices the warmest and coldest weeks come (fraction of a year)
 * @param latitude          degrees, used for day length; negative means the southern hemisphere
 * @param moisture          yearly average wetness, on vanilla's downfall scale (0 dry to 1 wet)
 */
public record ClimateProfile(
		ClimateZone zone,
		double meanTemperature,
		double seasonalAmplitude,
		double diurnalRange,
		double seasonalLag,
		double latitude,
		double moisture) {
	/** A temperate zone's yearly swing; year personalities hit other zones in proportion to their swing. */
	private static final double REFERENCE_AMPLITUDE = 13.0;

	public ClimateProfile {
		if (zone == null) {
			throw new IllegalArgumentException("zone must not be null");
		}
		meanTemperature = clampFinite(meanTemperature, -60.0, 60.0);
		seasonalAmplitude = clampFinite(seasonalAmplitude, 0.0, 40.0);
		diurnalRange = clampFinite(diurnalRange, 0.0, 40.0);
		seasonalLag = clampFinite(seasonalLag, 0.0, 0.25);
		latitude = clampFinite(latitude, -90.0, 90.0);
		moisture = clampFinite(moisture, 0.0, 2.0);
	}

	/** A profile that uses the zone's defaults for everything but the mean temperature and moisture. */
	public static ClimateProfile of(ClimateZone zone, double meanTemperature, double moisture) {
		return new ClimateProfile(zone, meanTemperature, zone.seasonalAmplitude(), zone.diurnalRange(),
				zone.seasonalLag(), zone.latitude(), moisture);
	}

	public boolean southern() {
		return latitude < 0.0;
	}

	/**
	 * How strongly year personalities (mild winters, heat waves) move this place: 1 for a temperate
	 * swing, less for oceans and the tropics, a little more for continental interiors.
	 */
	public double personalitySensitivity() {
		return Math.clamp(seasonalAmplitude / REFERENCE_AMPLITUDE, 0.15, 1.3);
	}

	private static double clampFinite(double value, double min, double max) {
		if (Double.isNaN(value)) {
			return Math.clamp(0.0, min, max);
		}
		return Math.clamp(value, min, max);
	}
}
