package io.github.bokoehler.almanac.config;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Every switchable feature in Almanac. Each new feature adds an entry here with its config key and the
 * presets that turn it on by default, and checks {@link AlmanacConfig#isEnabled(Feature)} before doing
 * any work.
 */
public enum Feature {
	/**
	 * Moves the calendar forward one day per in-game day. When off, the date stays where it is (an
	 * endless season, for builders and screenshots).
	 */
	ADVANCE_SEASONS("calendar.advance_seasons", EnumSet.allOf(Preset.class)),

	/** Logs average and worst server tick times at a fixed interval. A debugging aid, off in every preset. */
	TICK_LOGGER("debug.tick_logger", EnumSet.noneOf(Preset.class));

	private final String key;
	private final Set<Preset> enabledByDefault;

	Feature(String key, Set<Preset> enabledByDefault) {
		this.key = key;
		this.enabledByDefault = enabledByDefault;
	}

	/** The key used for this feature in the config file. */
	public String key() {
		return key;
	}

	public boolean enabledByDefaultIn(Preset preset) {
		return enabledByDefault.contains(preset);
	}

	public static Optional<Feature> byKey(String key) {
		for (Feature feature : values()) {
			if (feature.key.equals(key)) {
				return Optional.of(feature);
			}
		}
		return Optional.empty();
	}
}
