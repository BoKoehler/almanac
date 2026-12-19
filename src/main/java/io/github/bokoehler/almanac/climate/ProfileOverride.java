package io.github.bokoehler.almanac.climate;

import java.util.Optional;

/**
 * A biome profile from JSON. Every field is optional: whatever is left out comes from the classifier.
 * Changing the zone also resets the swings, lag and latitude to the new zone's defaults, unless the
 * JSON sets them too.
 */
public record ProfileOverride(
		Optional<ClimateZone> zone,
		Optional<Double> meanTemperature,
		Optional<Double> seasonalAmplitude,
		Optional<Double> diurnalRange,
		Optional<Double> seasonalLag,
		Optional<Double> latitude,
		Optional<Double> moisture) {

	public static final ProfileOverride EMPTY = new ProfileOverride(Optional.empty(), Optional.empty(), Optional.empty(),
			Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

	/**
	 * This override laid on top of a lower one: every field this one sets wins, the rest come from
	 * {@code lower}. Used when several datapacks have a profile for the same biome.
	 */
	public ProfileOverride over(ProfileOverride lower) {
		return new ProfileOverride(
				zone.or(lower::zone),
				meanTemperature.or(lower::meanTemperature),
				seasonalAmplitude.or(lower::seasonalAmplitude),
				diurnalRange.or(lower::diurnalRange),
				seasonalLag.or(lower::seasonalLag),
				latitude.or(lower::latitude),
				moisture.or(lower::moisture));
	}

	/** The profile this override gives, starting from what the classifier worked out. */
	public ClimateProfile applyTo(ClimateProfile classified) {
		ClimateProfile base = zone.filter(z -> z != classified.zone())
				.map(z -> ClimateProfile.of(z, classified.meanTemperature(), classified.moisture()))
				.orElse(classified);
		return new ClimateProfile(
				base.zone(),
				meanTemperature.orElse(base.meanTemperature()),
				seasonalAmplitude.orElse(base.seasonalAmplitude()),
				diurnalRange.orElse(base.diurnalRange()),
				seasonalLag.orElse(base.seasonalLag()),
				latitude.orElse(base.latitude()),
				moisture.orElse(base.moisture()));
	}
}
