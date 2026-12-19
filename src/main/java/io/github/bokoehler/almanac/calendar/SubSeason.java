package io.github.bokoehler.almanac.calendar;

import java.util.Locale;

/** Each season is split into early, mid and late thirds. */
public enum SubSeason {
	EARLY,
	MID,
	LATE;

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String englishName() {
		String id = id();
		return Character.toUpperCase(id.charAt(0)) + id.substring(1);
	}
}
