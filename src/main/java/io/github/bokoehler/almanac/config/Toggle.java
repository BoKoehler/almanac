package io.github.bokoehler.almanac.config;

import com.google.gson.annotations.SerializedName;

/** How a single feature is set in the config file. */
public enum Toggle {
	/** Follow the selected preset. */
	@SerializedName("preset")
	PRESET,
	/** Always on, whatever the preset. */
	@SerializedName("on")
	ON,
	/** Always off, whatever the preset. */
	@SerializedName("off")
	OFF;

	/**
	 * The switch after this one when the player clicks it in the config screen: first away from what the
	 * preset gives (so the first click always changes what happens), then the other way, then back to
	 * following the preset.
	 *
	 * @param presetOn whether the selected preset turns the feature on
	 */
	public Toggle next(boolean presetOn) {
		return switch (this) {
			case PRESET -> presetOn ? OFF : ON;
			case ON -> presetOn ? PRESET : OFF;
			case OFF -> presetOn ? ON : PRESET;
		};
	}
}
