package io.github.bokoehler.almanac.climate;

import java.util.function.DoubleUnaryOperator;

/**
 * How rain and snow are spread over the year in each climate zone. Each regime gives a factor whose
 * average over the year is exactly 1, so a biome's yearly wetness stays what its profile says and the
 * regime only moves it between seasons.
 */
public enum PrecipitationRegime {
	/** Rain all year, a little wetter in autumn. */
	TEMPERATE(t -> 1.0 + 0.15 * cos(t - 0.62)),
	/** Summer rain, dry snowy winters. */
	BOREAL(t -> 1.0 + 0.35 * cos(t - 0.40)),
	/** Little precipitation, most of it in late summer and autumn. */
	POLAR(t -> 1.0 + 0.25 * cos(t - 0.55)),
	/**
	 * Dry almost all year, with a short rainy season at the end of winter and start of spring: about
	 * two-thirds of the year's rain falls in one sixth of the year.
	 */
	ARID(t -> 0.05 + pulse(t, 0.04, 12.0)),
	/** A wet season when the sun is high and a dry season when it is low. */
	TROPICAL(t -> 0.15 + pulse(t, 0.42, 1.5)),
	/** A long dry season, then a sudden, very wet summer burst. */
	MONSOON(t -> 0.2 + 3.0 * pulse(t, 0.42, 6.0)),
	/** Mountain rain and snow, heaviest in late spring and early summer. */
	HIGHLAND(t -> 1.0 + 0.3 * cos(t - 0.28)),
	/** Even rain, wetter in autumn and winter storms. */
	OCEANIC(t -> 1.0 + 0.25 * cos(t - 0.80));

	private static final int SAMPLES = 1024;

	private final DoubleUnaryOperator shape;
	private final double mean;
	private final double typical;

	PrecipitationRegime(DoubleUnaryOperator shape) {
		this.shape = shape;
		double sum = 0.0;
		double logSum = 0.0;
		for (int i = 0; i < SAMPLES; i++) {
			double value = shape.applyAsDouble((i + 0.5) / SAMPLES);
			sum += value;
			logSum += StrictMath.log(Math.max(value, 1.0e-4));
		}
		this.mean = sum / SAMPLES;
		this.typical = StrictMath.exp(logSum / SAMPLES) / mean;
	}

	/** How wet this moment of the year is compared with the yearly average (1). Never negative. */
	public double factor(double yearFraction) {
		return shape.applyAsDouble(YearCycle.wrap(yearFraction)) / mean;
	}

	/**
	 * The {@link #factor} of a typical day: the geometric mean over the year, which is below 1 when most
	 * of the rain falls in a short wet season. Vanilla's colours show a place as it usually looks, so
	 * seasonal colours treat this as normal, not the yearly average.
	 */
	public double typicalFactor() {
		return typical;
	}

	private static double cos(double fraction) {
		return StrictMath.cos(YearCycle.TAU * fraction);
	}

	/** A smooth bump centred on {@code center}, from 0 to 1. Higher {@code sharpness} makes it narrower. */
	private static double pulse(double t, double center, double sharpness) {
		return StrictMath.pow(0.5 + 0.5 * cos(t - center), sharpness);
	}
}
