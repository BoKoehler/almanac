package io.github.bokoehler.almanac.config;

/**
 * Difficulty presets, from visuals only to full survival. A preset decides which features are on by
 * default; each feature can still be switched on or off on its own, in the config screen or the file.
 * Which feature belongs to which preset is set on each {@link Feature}; the plan for features still to
 * come is in {@code docs/DESIGN.md} ("Presets").
 */
public enum Preset {
	/** Visuals only: seasons pass and the world looks seasonal, but nothing changes how the game plays. */
	SCENERY,
	/** Visuals plus Almanac's weather, and later crops, snow and ice. The default. */
	COZY,
	/** Adds body temperature, spoilage and ecology (from Phase 3 and 4). */
	SURVIVAL,
	/** Everything, with harsh tuning. */
	HARDCORE;

	/** The id used in the language file, such as {@code cozy}. */
	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
