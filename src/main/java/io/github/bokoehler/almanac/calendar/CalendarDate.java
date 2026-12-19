package io.github.bokoehler.almanac.calendar;

/**
 * A date in Almanac's calendar. Pure Java: no Minecraft classes, safe on any thread.
 *
 * <p>{@code day} counts whole days since the world's calendar started (day 0 is the first day of spring
 * in year 1). Years have four seasons of {@code daysPerSeason} days each. Every value shown to players
 * (year, day of year, day of season) is 1-based.
 */
public record CalendarDate(long day, int daysPerSeason) {
	public static final int SEASONS_PER_YEAR = 4;
	public static final int MIN_DAYS_PER_SEASON = 3;
	public static final int MAX_DAYS_PER_SEASON = 120;
	public static final int DEFAULT_DAYS_PER_SEASON = 28;

	public CalendarDate {
		if (day < 0) {
			throw new IllegalArgumentException("day must not be negative: " + day);
		}
		if (daysPerSeason < MIN_DAYS_PER_SEASON || daysPerSeason > MAX_DAYS_PER_SEASON) {
			throw new IllegalArgumentException("daysPerSeason must be " + MIN_DAYS_PER_SEASON + "–" + MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
		}
	}

	public int daysPerYear() {
		return daysPerSeason * SEASONS_PER_YEAR;
	}

	/** 1-based year. */
	public long year() {
		return day / daysPerYear() + 1;
	}

	/** 1-based day within the year. */
	public int dayOfYear() {
		return (int) (day % daysPerYear()) + 1;
	}

	public Season season() {
		return Season.values()[(dayOfYear() - 1) / daysPerSeason];
	}

	/** 1-based day within the season. */
	public int dayOfSeason() {
		return (dayOfYear() - 1) % daysPerSeason + 1;
	}

	public SubSeason subSeason() {
		return SubSeason.values()[(dayOfSeason() - 1) * 3 / daysPerSeason];
	}

	/**
	 * How far through the year this moment is, from 0 (start of spring) up to but not including 1.
	 *
	 * @param fractionOfDay how far through the current day, 0 to 1
	 */
	public double yearProgress(double fractionOfDay) {
		double f = Math.clamp(fractionOfDay, 0.0, 1.0);
		return Math.min(((dayOfYear() - 1) + f) / daysPerYear(), Math.nextDown(1.0));
	}

	/** True if this date is the first day of its season. */
	public boolean isFirstDayOfSeason() {
		return dayOfSeason() == 1;
	}

	/** The date {@code days} later. */
	public CalendarDate plusDays(long days) {
		return new CalendarDate(Math.max(0, day + days), daysPerSeason);
	}

	/** Builds a date from its parts. {@code year} and {@code dayOfSeason} are 1-based. */
	public static CalendarDate of(long year, Season season, int dayOfSeason, int daysPerSeason) {
		if (year < 1) {
			throw new IllegalArgumentException("year must be at least 1: " + year);
		}
		if (dayOfSeason < 1 || dayOfSeason > daysPerSeason) {
			throw new IllegalArgumentException("dayOfSeason must be 1–" + daysPerSeason + ": " + dayOfSeason);
		}
		long day = (year - 1) * (long) daysPerSeason * SEASONS_PER_YEAR
				+ (long) season.ordinal() * daysPerSeason
				+ (dayOfSeason - 1);
		return new CalendarDate(day, daysPerSeason);
	}

	/**
	 * The same moment of the year under a different season length: same year and season, and the same
	 * fraction of the way through the season. Used when the config's season length changes in an
	 * existing world, so the date doesn't jump to another season.
	 */
	public CalendarDate withDaysPerSeason(int newDaysPerSeason) {
		if (newDaysPerSeason == daysPerSeason) {
			return this;
		}
		int newDayOfSeason = (int) ((long) (dayOfSeason() - 1) * newDaysPerSeason / daysPerSeason) + 1;
		return of(year(), season(), newDayOfSeason, newDaysPerSeason);
	}
}
