package io.github.bokoehler.almanac.config;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Every switchable feature in Almanac. Each new feature adds an entry here with its config key, the
 * presets that turn it on by default and who decides it, and checks {@link AlmanacConfig#isEnabled(Feature)}
 * before doing any work. The config screen lists every entry, so each one also needs a name and a
 * tooltip in the language file ({@code almanac.config.feature.<key>} and {@code ....tooltip}).
 *
 * <p>Presets, as in {@code docs/DESIGN.md}: Scenery is visuals only, Cozy adds weather and crops,
 * Survival adds body temperature, spoilage and ecology, Hardcore turns everything on with harsh tuning.
 */
public enum Feature {
	/**
	 * Moves the calendar forward one day per in-game day. When off, the date stays where it is (an
	 * endless season, for builders and screenshots).
	 */
	ADVANCE_SEASONS("calendar.advance_seasons", EnumSet.allOf(Preset.class), Scope.WORLD),

	/**
	 * Almanac plans the weather from the climate and the year's personality and applies the plan to
	 * vanilla's weather, which also makes forecasts possible. {@code /weather}, sleeping and the
	 * {@code advance_weather} game rule still work. When off, vanilla's random weather runs; the weather
	 * log keeps recording either way. Off in Scenery, which leaves gameplay alone.
	 */
	WEATHER_SCHEDULE("weather.schedule", EnumSet.of(Preset.COZY, Preset.SURVIVAL, Preset.HARDCORE), Scope.WORLD),

	/**
	 * Rain or snow by Almanac's temperature instead of the biome's fixed one: snow in a plains winter,
	 * rain in a snowy taiga summer, no rain in a jungle's dry season. Vanilla's own snow and ice only form
	 * where both agree it is cold. On in Scenery too: it changes what falls, not how often.
	 */
	SEASONAL_PRECIPITATION("weather.seasonal_precipitation", EnumSet.allOf(Preset.class), Scope.WORLD),

	/**
	 * Seasonal day length: the overworld clock runs slower through summer days and faster through summer
	 * nights (the other way round in winter), so days are long in summer and short in winter while every
	 * day keeps its 24,000 clock ticks and 24,000 game ticks. How strong is {@code calendar.dayLengthStrength}.
	 * When off, days and nights are vanilla's.
	 */
	DAY_LENGTH("calendar.day_length", EnumSet.allOf(Preset.class), Scope.WORLD),

	/**
	 * The year timeline: Almanac keeps its {@code almanac:year} world clock in step with the calendar, and
	 * timelines on that clock change the overworld's sky, light, stars, sunrises and summer-night sounds
	 * through the year. When off, the sky stays vanilla's all year.
	 */
	YEAR_TIMELINE("visuals.year_timeline", EnumSet.allOf(Preset.class), Scope.WORLD),

	/**
	 * Seasonal grass, leaf and water colours, worked out on each client from the synced climate. How
	 * strong is {@code visuals.colorStrength}. Each player's own config decides, on any server.
	 */
	SEASONAL_COLORS("visuals.seasonal_colors", EnumSet.allOf(Preset.class), Scope.PLAYER),

	/** Logs average and worst server tick times at a fixed interval. A debugging aid, off in every preset. */
	TICK_LOGGER("debug.tick_logger", EnumSet.noneOf(Preset.class), Scope.WORLD);

	/** Whose config file decides a feature. */
	public enum Scope {
		/** The server's (or, in single player, the player's own) file: the same for everyone in a world. */
		WORLD,
		/** Each player's own file, on any server: things only that player sees. */
		PLAYER
	}

	private final String key;
	private final Set<Preset> enabledByDefault;
	private final Scope scope;

	Feature(String key, Set<Preset> enabledByDefault, Scope scope) {
		this.key = key;
		this.enabledByDefault = enabledByDefault;
		this.scope = scope;
	}

	/** The key used for this feature in the config file. */
	public String key() {
		return key;
	}

	public Scope scope() {
		return scope;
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
