package io.github.bokoehler.almanac.config;

/**
 * Difficulty presets, from visuals only to full survival. A preset decides which features are on by
 * default; each feature can still be switched on or off individually in the config file.
 */
public enum Preset {
	/** Visuals only. */
	SCENERY,
	/** Visuals plus crops and weather. */
	COZY,
	/** Adds body temperature, spoilage and ecology. */
	SURVIVAL,
	/** Everything, with harsh tuning. */
	HARDCORE
}
