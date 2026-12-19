package io.github.bokoehler.almanac.climate;

import java.util.Locale;

/**
 * The kinds of climate Almanac knows. A zone decides how a place moves through the year: how big the
 * yearly and daily swings are, how late the warmest weeks come, how long days get, and when it rains.
 * Biome profiles (JSON) pick a zone and can override any of these defaults.
 *
 * <p>Day length comes from a typical latitude for the zone, not from the player's position.
 */
public enum ClimateZone {
	//          yearly swing  daily range  lag    latitude  precipitation
	TEMPERATE(  13.0,         9.0,         0.080, 45.0,     PrecipitationRegime.TEMPERATE),
	BOREAL(     16.0,         10.0,        0.065, 58.0,     PrecipitationRegime.BOREAL),
	POLAR(      15.0,         6.0,         0.070, 72.0,     PrecipitationRegime.POLAR),
	ARID(       9.0,          18.0,        0.050, 28.0,     PrecipitationRegime.ARID),
	TROPICAL(   2.0,          9.0,         0.060, 10.0,     PrecipitationRegime.TROPICAL),
	MONSOON(    4.0,          8.0,         0.070, 20.0,     PrecipitationRegime.MONSOON),
	HIGHLAND(   10.0,         13.0,        0.060, 40.0,     PrecipitationRegime.HIGHLAND),
	OCEANIC(    5.0,          4.0,         0.120, 45.0,     PrecipitationRegime.OCEANIC);

	private final double seasonalAmplitude;
	private final double diurnalRange;
	private final double seasonalLag;
	private final double latitude;
	private final PrecipitationRegime precipitation;

	ClimateZone(double seasonalAmplitude, double diurnalRange, double seasonalLag, double latitude,
			PrecipitationRegime precipitation) {
		this.seasonalAmplitude = seasonalAmplitude;
		this.diurnalRange = diurnalRange;
		this.seasonalLag = seasonalLag;
		this.latitude = latitude;
		this.precipitation = precipitation;
	}

	/** Half the difference between the warmest and coldest daily means, in °C. */
	public double seasonalAmplitude() {
		return seasonalAmplitude;
	}

	/** Difference between the warmest and coldest hour of a clear day, in °C. */
	public double diurnalRange() {
		return diurnalRange;
	}

	/** How long after the solstices the warmest and coldest weeks come, as a fraction of the year. */
	public double seasonalLag() {
		return seasonalLag;
	}

	/** Typical latitude in degrees, used for day length. */
	public double latitude() {
		return latitude;
	}

	public PrecipitationRegime precipitation() {
		return precipitation;
	}

	/** The name used in JSON and commands, such as {@code temperate}. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static ClimateZone byId(String id) {
		return valueOf(id.toUpperCase(Locale.ROOT));
	}
}
