package io.github.bokoehler.almanac.config;

import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.DayLength;
import io.github.bokoehler.almanac.climate.SeasonalTints;
import io.github.bokoehler.almanac.climate.WeatherSchedule;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The contents of {@code config/almanac.json}. Plain Java plus Gson annotations, so it can be unit
 * tested without starting the game.
 *
 * <p>Instances are created by Gson (through the no-argument constructor, so missing fields keep the
 * defaults below) and must be passed through {@link #validate()} before use.
 */
public final class AlmanacConfig {
	public static final int CURRENT_VERSION = 1;

	private int configVersion = CURRENT_VERSION;
	private Preset preset = Preset.COZY;
	// Starts empty so validate() can tell when a file is missing features and needs rewriting.
	private Map<String, Toggle> features = new LinkedHashMap<>();
	private Calendar calendar = new Calendar();
	private Weather weather = new Weather();
	private Visuals visuals = new Visuals();
	private Debug debug = new Debug();

	/** Resolved on/off state per feature, indexed by ordinal. Not saved. */
	private transient boolean[] resolved = new boolean[Feature.values().length];

	/** Used by Gson. Call {@link #validate()} before use, or use {@link #defaults()}. */
	public AlmanacConfig() {
		resolve();
	}

	/** A ready-to-use config with every feature listed and following the default preset. */
	public static AlmanacConfig defaults() {
		AlmanacConfig config = new AlmanacConfig();
		config.validate();
		return config;
	}

	public Preset preset() {
		return preset;
	}

	public Calendar calendar() {
		return calendar;
	}

	public Weather weather() {
		return weather;
	}

	public Visuals visuals() {
		return visuals;
	}

	public Debug debug() {
		return debug;
	}

	/** Whether a feature is on, taking the preset and any per-feature switch into account. Cheap to call. */
	public boolean isEnabled(Feature feature) {
		return resolved[feature.ordinal()];
	}

	/** The raw switch for a feature, as written in the file. */
	public Toggle toggle(Feature feature) {
		return features.getOrDefault(feature.key(), Toggle.PRESET);
	}

	public void setPreset(Preset preset) {
		this.preset = preset;
		resolve();
	}

	public void setToggle(Feature feature, Toggle toggle) {
		features.put(feature.key(), toggle);
		resolve();
	}

	/**
	 * Puts every feature back to following the preset and every setting back to its default, keeping the
	 * preset itself (and any unknown entries, which may belong to a newer version).
	 */
	public void resetKeepingPreset() {
		for (Feature feature : Feature.values()) {
			features.put(feature.key(), Toggle.PRESET);
		}
		calendar = new Calendar();
		weather = new Weather();
		visuals = new Visuals();
		debug = new Debug();
		resolve();
	}

	/**
	 * Repairs anything missing or invalid, after Gson has filled in the fields.
	 *
	 * @return what was repaired, and whether the file should be rewritten (for example to list features
	 *     added in a newer version)
	 */
	public Validation validate() {
		List<String> messages = new ArrayList<>();
		boolean changed = false;

		if (preset == null) {
			messages.add("Unknown or missing \"preset\"; using " + Preset.COZY + ". Valid presets: SCENERY, COZY, SURVIVAL, HARDCORE.");
			preset = Preset.COZY;
			changed = true;
		}

		if (features == null) {
			features = new LinkedHashMap<>();
			changed = true;
		}
		// Gson may have produced a map we can't add to, and an ordered map keeps the file readable.
		Map<String, Toggle> ordered = new LinkedHashMap<>();
		for (Feature feature : Feature.values()) {
			Toggle toggle = features.get(feature.key());
			if (toggle == null) {
				if (features.containsKey(feature.key())) {
					messages.add("Feature \"" + feature.key() + "\" has an invalid value; use \"preset\", \"on\" or \"off\". Following the preset.");
				}
				toggle = Toggle.PRESET;
				changed = true;
			}
			ordered.put(feature.key(), toggle);
		}
		for (Map.Entry<String, Toggle> entry : features.entrySet()) {
			if (Feature.byKey(entry.getKey()).isEmpty()) {
				messages.add("Unknown feature \"" + entry.getKey() + "\" in config; ignoring it.");
				ordered.put(entry.getKey(), entry.getValue());
			}
		}
		features = ordered;

		if (calendar == null) {
			calendar = new Calendar();
			changed = true;
		}
		changed |= calendar.clamp(messages);

		if (weather == null) {
			weather = new Weather();
			changed = true;
		}
		changed |= weather.clamp(messages);

		if (visuals == null) {
			visuals = new Visuals();
			changed = true;
		}
		changed |= visuals.clamp(messages);

		if (debug == null) {
			debug = new Debug();
			changed = true;
		}
		changed |= debug.clamp(messages);

		if (configVersion != CURRENT_VERSION) {
			configVersion = CURRENT_VERSION;
			changed = true;
		}

		if (resolved == null) {
			resolved = new boolean[Feature.values().length];
		}
		resolve();
		return new Validation(List.copyOf(messages), changed);
	}

	private void resolve() {
		for (Feature feature : Feature.values()) {
			Toggle toggle = toggle(feature);
			resolved[feature.ordinal()] = switch (toggle == null ? Toggle.PRESET : toggle) {
				case ON -> true;
				case OFF -> false;
				case PRESET -> feature.enabledByDefaultIn(preset == null ? Preset.COZY : preset);
			};
		}
	}

	/** Result of {@link #validate()}. */
	public record Validation(List<String> messages, boolean changed) {
	}

	/** Calendar settings. */
	public static final class Calendar {
		/** Days in each season; a year is four seasons. Changing it in an existing world keeps the season. */
		private int daysPerSeason = CalendarDate.DEFAULT_DAYS_PER_SEASON;
		/**
		 * How strongly day length changes with the seasons: 0 vanilla (12 hours of daylight all year), 1 like
		 * 45° latitude (8.6 hours at midwinter, 15.4 at midsummer), up to 1.5.
		 */
		private double dayLengthStrength = DayLength.DEFAULT_STRENGTH;

		public int daysPerSeason() {
			return daysPerSeason;
		}

		public double dayLengthStrength() {
			return dayLengthStrength;
		}

		public void setDaysPerSeason(int days) {
			daysPerSeason = Math.clamp(days, CalendarDate.MIN_DAYS_PER_SEASON, CalendarDate.MAX_DAYS_PER_SEASON);
		}

		public void setDayLengthStrength(double strength) {
			dayLengthStrength = Double.isNaN(strength) ? DayLength.DEFAULT_STRENGTH : Math.clamp(strength, 0.0, DayLength.MAX_STRENGTH);
		}

		private boolean clamp(List<String> messages) {
			boolean changed = false;
			int days = Math.clamp(daysPerSeason, CalendarDate.MIN_DAYS_PER_SEASON, CalendarDate.MAX_DAYS_PER_SEASON);
			if (days != daysPerSeason) {
				messages.add("calendar.daysPerSeason must be " + CalendarDate.MIN_DAYS_PER_SEASON + "–" + CalendarDate.MAX_DAYS_PER_SEASON + "; using " + days + ".");
				daysPerSeason = days;
				changed = true;
			}
			double strength = Double.isNaN(dayLengthStrength) ? DayLength.DEFAULT_STRENGTH : Math.clamp(dayLengthStrength, 0.0, DayLength.MAX_STRENGTH);
			if (strength != dayLengthStrength) {
				messages.add("calendar.dayLengthStrength must be 0–" + DayLength.MAX_STRENGTH + "; using " + strength + ".");
				dayLengthStrength = strength;
				changed = true;
			}
			return changed;
		}
	}

	/** Weather settings. */
	public static final class Weather {
		/**
		 * How often it rains compared with Almanac's normal schedule (which rains about as often as
		 * vanilla): 0 never, 1 normal, 3 three times as often (it never rains more than 85% of the time).
		 */
		private double rainFrequency = 1.0;

		public double rainFrequency() {
			return rainFrequency;
		}

		public void setRainFrequency(double frequency) {
			rainFrequency = Double.isNaN(frequency) ? 1.0 : Math.clamp(frequency, WeatherSchedule.MIN_RAIN_FREQUENCY, WeatherSchedule.MAX_RAIN_FREQUENCY);
		}

		private boolean clamp(List<String> messages) {
			double min = WeatherSchedule.MIN_RAIN_FREQUENCY;
			double max = WeatherSchedule.MAX_RAIN_FREQUENCY;
			double frequency = Double.isNaN(rainFrequency) ? 1.0 : Math.clamp(rainFrequency, min, max);
			if (frequency == rainFrequency) {
				return false;
			}
			messages.add("weather.rainFrequency must be " + min + "–" + max + "; using " + frequency + ".");
			rainFrequency = frequency;
			return true;
		}
	}

	/** Settings for what players see. Each player's own file decides, also on a server. */
	public static final class Visuals {
		/**
		 * How strong seasonal grass, leaf and water colours are: 0 vanilla colours, 1 as designed, up to
		 * 1.5 for more vivid autumns.
		 */
		private double colorStrength = SeasonalTints.DEFAULT_STRENGTH;

		public double colorStrength() {
			return colorStrength;
		}

		public void setColorStrength(double strength) {
			colorStrength = Double.isNaN(strength) ? SeasonalTints.DEFAULT_STRENGTH : Math.clamp(strength, 0.0, SeasonalTints.MAX_STRENGTH);
		}

		private boolean clamp(List<String> messages) {
			double strength = Double.isNaN(colorStrength) ? SeasonalTints.DEFAULT_STRENGTH : Math.clamp(colorStrength, 0.0, SeasonalTints.MAX_STRENGTH);
			if (strength == colorStrength) {
				return false;
			}
			messages.add("visuals.colorStrength must be 0–" + SeasonalTints.MAX_STRENGTH + "; using " + strength + ".");
			colorStrength = strength;
			return true;
		}
	}

	/** Settings for debugging tools. */
	public static final class Debug {
		public static final int MIN_INTERVAL_SECONDS = 5;
		public static final int MAX_INTERVAL_SECONDS = 3600;
		public static final int MIN_SPIKE_MILLIS = 1;
		public static final int MAX_SPIKE_MILLIS = 10_000;

		/** How often the tick logger writes a summary. */
		private int tickLogIntervalSeconds = 30;
		/** Ticks slower than this count as spikes in the summary. */
		private int tickSpikeMillis = 50;

		public int tickLogIntervalSeconds() {
			return tickLogIntervalSeconds;
		}

		public int tickSpikeMillis() {
			return tickSpikeMillis;
		}

		public void setTickLogIntervalSeconds(int seconds) {
			tickLogIntervalSeconds = Math.clamp(seconds, MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS);
		}

		public void setTickSpikeMillis(int millis) {
			tickSpikeMillis = Math.clamp(millis, MIN_SPIKE_MILLIS, MAX_SPIKE_MILLIS);
		}

		private boolean clamp(List<String> messages) {
			boolean changed = false;
			int interval = Math.clamp(tickLogIntervalSeconds, MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS);
			if (interval != tickLogIntervalSeconds) {
				messages.add("debug.tickLogIntervalSeconds must be " + MIN_INTERVAL_SECONDS + "–" + MAX_INTERVAL_SECONDS + "; using " + interval + ".");
				tickLogIntervalSeconds = interval;
				changed = true;
			}
			int spike = Math.clamp(tickSpikeMillis, MIN_SPIKE_MILLIS, MAX_SPIKE_MILLIS);
			if (spike != tickSpikeMillis) {
				messages.add("debug.tickSpikeMillis must be " + MIN_SPIKE_MILLIS + "–" + MAX_SPIKE_MILLIS + "; using " + spike + ".");
				tickSpikeMillis = spike;
				changed = true;
			}
			return changed;
		}
	}
}
