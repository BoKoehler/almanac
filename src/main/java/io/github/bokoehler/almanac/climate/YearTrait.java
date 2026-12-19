package io.github.bokoehler.almanac.climate;

import java.util.Locale;

/**
 * One trait of a year's personality, such as a mild winter or a drought summer. Each trait changes
 * temperature and wetness over a window of the year. Windows fade in and out over their first and last
 * quarter, so nothing jumps from one day to the next. A window may run past the end of winter into the
 * next year's early spring.
 */
public enum YearTrait {
	//              window start, end   °C     wetness  name
	MILD_WINTER(    0.68,  1.06,        +4.5,  1.0,     "Mild winter"),
	BRUTAL_WINTER(  0.68,  1.08,        -5.5,  1.1,     "Brutal winter"),
	WET_SPRING(     0.00,  0.27,        0.0,   1.6,     "Wet spring"),
	LATE_FROST(     0.12,  0.20,        -9.0,  1.0,     "Late frost"),
	DROUGHT_SUMMER( 0.25,  0.52,        +2.0,  0.35,    "Drought summer"),
	HOT_SUMMER(     0.27,  0.50,        +3.5,  0.85,    "Hot summer"),
	COOL_SUMMER(    0.25,  0.50,        -3.0,  1.2,     "Cool summer"),
	WARM_AUTUMN(    0.50,  0.66,        +3.5,  0.8,     "Warm autumn"),
	EARLY_SNOW(     0.66,  0.74,        -9.0,  1.2,     "Early snow");

	/** Share of the window at each end spent fading in or out. */
	private static final double FADE = 0.25;

	private final double start;
	private final double end;
	private final double temperatureDelta;
	private final double moistureFactor;
	private final String englishName;

	YearTrait(double start, double end, double temperatureDelta, double moistureFactor, String englishName) {
		this.start = start;
		this.end = end;
		this.temperatureDelta = temperatureDelta;
		this.moistureFactor = moistureFactor;
		this.englishName = englishName;
	}

	/** Temperature change at the height of the trait, in °C, for a temperate place. */
	public double temperatureDelta() {
		return temperatureDelta;
	}

	/** Wetness multiplier at the height of the trait. */
	public double moistureFactor() {
		return moistureFactor;
	}

	public double windowStart() {
		return start;
	}

	public double windowEnd() {
		return end;
	}

	/**
	 * How strongly the trait applies, from 0 to 1. {@code yearFraction} counts from the start of the
	 * trait's own year, so values past 1 reach into the following year.
	 */
	public double strength(double yearFraction) {
		if (yearFraction <= start || yearFraction >= end) {
			return 0.0;
		}
		double u = (yearFraction - start) / (end - start);
		double edge = Math.min(u, 1.0 - u);
		if (edge >= FADE) {
			return 1.0;
		}
		return 0.5 - 0.5 * StrictMath.cos(StrictMath.PI * edge / FADE);
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String englishName() {
		return englishName;
	}
}
