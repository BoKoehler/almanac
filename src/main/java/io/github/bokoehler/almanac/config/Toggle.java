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
	OFF
}
