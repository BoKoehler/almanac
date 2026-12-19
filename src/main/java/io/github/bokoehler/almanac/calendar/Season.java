package io.github.bokoehler.almanac.calendar;

import java.util.Locale;

/** The four calendar seasons, in order. Climate zones decide what each one means locally. */
public enum Season {
	SPRING,
	SUMMER,
	AUTUMN,
	WINTER;

	private static final Season[] VALUES = values();

	public Season next() {
		return VALUES[(ordinal() + 1) % VALUES.length];
	}

	/** Lower-case name, used in commands, translation keys and data files. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** English name, used as the fallback where no translation is available (dedicated server console). */
	public String englishName() {
		String id = id();
		return Character.toUpperCase(id.charAt(0)) + id.substring(1);
	}
}
