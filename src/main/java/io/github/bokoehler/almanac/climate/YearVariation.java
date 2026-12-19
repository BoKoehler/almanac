package io.github.bokoehler.almanac.climate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What makes each year different: the year's personality traits plus a gentle, smooth wobble that gives
 * every season of every year its own slightly warmer or cooler, wetter or drier character.
 *
 * <p>The wobble picks a random value at the middle of each season and blends smoothly between them, so
 * it never jumps, not even between years. Traits of the previous year can reach into early spring.
 *
 * @param climateSeed derived from the world seed (never the world seed itself, which must not reach clients)
 * @param strength    0 makes every year identical, 1 is normal, 2 doubles every trait and wobble
 */
public record YearVariation(long climateSeed, double strength) {
	/** Size of the seasonal wobble in a temperate place, in °C. */
	public static final double WOBBLE_TEMPERATURE = 1.5;
	/** Size of the seasonal wobble in wetness, as a fraction. */
	public static final double WOBBLE_MOISTURE = 0.15;

	private static final long SALT_TEMPERATURE = 0x574F4242_4C455445L; // "WOBBLETE"
	private static final long SALT_MOISTURE = 0x574F4242_4C454D4FL; // "WOBBLEMO"

	public YearVariation {
		strength = Double.isNaN(strength) ? 0.0 : Math.clamp(strength, 0.0, 2.0);
	}

	/** Every year the same: no traits, no wobble. */
	public static YearVariation none() {
		return new YearVariation(0L, 0.0);
	}

	public YearPersonality personality(long year) {
		return YearPersonality.roll(climateSeed, year);
	}

	/**
	 * The traits affecting this moment, strongest first, with how strongly (0 to 1) each applies now. A
	 * winter trait from last year still shows in early spring.
	 */
	public List<ActiveTrait> activeTraits(long year, double yearFraction) {
		List<ActiveTrait> active = new ArrayList<>();
		if (strength == 0.0) {
			return active;
		}
		for (YearTrait trait : personality(year).traits()) {
			double now = trait.strength(yearFraction);
			if (now > 0.0) {
				active.add(new ActiveTrait(trait, now));
			}
		}
		for (YearTrait trait : personality(year - 1).traits()) {
			double now = trait.strength(yearFraction + 1.0);
			if (now > 0.0) {
				active.add(new ActiveTrait(trait, now));
			}
		}
		active.sort(Comparator.comparingDouble(ActiveTrait::strength).reversed());
		return active;
	}

	/** A year trait and how strongly it applies at one moment. */
	public record ActiveTrait(YearTrait trait, double strength) {
	}

	/**
	 * Temperature change from this year's character, in °C.
	 *
	 * @param sensitivity from {@link ClimateProfile#personalitySensitivity()}
	 */
	public double temperatureDelta(long year, double yearFraction, double sensitivity) {
		if (strength == 0.0) {
			return 0.0;
		}
		double traits = 0.0;
		for (YearTrait trait : personality(year).traits()) {
			traits += trait.temperatureDelta() * trait.strength(yearFraction);
		}
		for (YearTrait trait : personality(year - 1).traits()) {
			traits += trait.temperatureDelta() * trait.strength(yearFraction + 1.0);
		}
		double wobble = WOBBLE_TEMPERATURE * wobble(SALT_TEMPERATURE, year, yearFraction);
		return (traits + wobble) * sensitivity * strength;
	}

	/** Wetness multiplier from this year's character (1 means an ordinary year). Never negative. */
	public double moistureFactor(long year, double yearFraction) {
		if (strength == 0.0) {
			return 1.0;
		}
		double factor = 1.0;
		for (YearTrait trait : personality(year).traits()) {
			factor *= 1.0 + (trait.moistureFactor() - 1.0) * trait.strength(yearFraction) * strength;
		}
		for (YearTrait trait : personality(year - 1).traits()) {
			factor *= 1.0 + (trait.moistureFactor() - 1.0) * trait.strength(yearFraction + 1.0) * strength;
		}
		factor *= 1.0 + WOBBLE_MOISTURE * wobble(SALT_MOISTURE, year, yearFraction) * strength;
		return Math.max(0.0, factor);
	}

	/** A smooth value from -1 to 1 with one random point at the middle of every season. */
	private double wobble(long salt, long year, double yearFraction) {
		double seasons = (YearCycle.wrap(yearFraction) - 0.125) * 4.0; // -0.5 to 3.5
		long first = (long) StrictMath.floor(seasons); // -1 (winter of last year) to 3
		double blend = seasons - first;
		long seasonIndex = year * 4 + first;
		double a = knot(salt, seasonIndex);
		double b = knot(salt, seasonIndex + 1);
		double smooth = 0.5 - 0.5 * StrictMath.cos(StrictMath.PI * blend);
		return a + (b - a) * smooth;
	}

	private double knot(long salt, long seasonIndex) {
		return ClimateHash.signed(ClimateHash.hash(climateSeed, salt, seasonIndex));
	}
}
