package io.github.bokoehler.almanac.climate;

/**
 * What a place's seasonal colours depend on, for one day. Worked out once per biome per day by
 * {@link SeasonalTints#season}; every tint of that biome is derived from it.
 *
 * @param temperature the day's mean temperature, in °C
 * @param warmth      where today's temperature sits in the place's own yearly range: 0 at the coldest
 *                    point of an average year, 1 at the warmest. Leaves follow this, so each climate
 *                    colours at its own time: taiga in early autumn, plains and forests later.
 * @param cooling     1 in the half of the year when the place is cooling (summer to winter), 0 while it
 *                    warms; blends smoothly between the two at the warmest and coldest points
 * @param deciduous   how much the place's plants go dormant in winter: 1 where the coldest weeks average
 *                    4 °C or less, 0 where they stay above 14 °C (jungles, deserts)
 * @param wetness     how much wetter (up to 1) or drier (down to -1) the last few days were than a typical
 *                    day there
 * @param frost       how frosty the nights are: 0 above freezing, 1 at -10 °C or colder
 */
public record TintSeason(double temperature, double warmth, double cooling, double deciduous, double wetness, double frost) {
	/** A day that leaves every colour as vanilla has it. */
	public static final TintSeason NEUTRAL = new TintSeason(15.0, 1.0, 0.0, 0.0, 0.0, 0.0);
}
