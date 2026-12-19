package io.github.bokoehler.almanac.climate;

/** The weather of one slot of the day, as vanilla can show it: one state for the whole dimension. */
public enum WeatherState {
	CLEAR(1),
	RAIN(2),
	THUNDER(3);

	private final int code;

	WeatherState(int code) {
		this.code = code;
	}

	/** The 2-bit code used in the weather log; 0 means unknown. */
	public int code() {
		return code;
	}

	/** Whether rain or snow falls (where the biome allows it). */
	public boolean precipitating() {
		return this != CLEAR;
	}

	/** The state for a weather-log code, or {@code null} for 0 (unknown). */
	public static WeatherState byCode(int code) {
		return switch (code) {
			case 1 -> CLEAR;
			case 2 -> RAIN;
			case 3 -> THUNDER;
			default -> null;
		};
	}

	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
