package io.github.bokoehler.almanac.climate;

/**
 * One day of the weather log, packed into an int so a year costs a few hundred bytes.
 *
 * <pre>
 * bits 0-7   the weather of each slot, 2 bits each: 0 unknown, 1 clear, 2 rain, 3 thunder
 * bits 8-15  flags: {@link #OVERRIDDEN}, {@link #NOT_DRIVEN}
 * bits 16-31 reserved (0)
 * </pre>
 *
 * A slot is unknown when no tick of it ran, for example the night skipped by sleeping. Catch-up uses
 * the schedule for those.
 */
public final class WeatherRecord {
	public static final int EMPTY = 0;
	/** Something other than Almanac changed the weather that day: {@code /weather}, sleeping or another mod. */
	public static final int OVERRIDDEN = 1 << 8;
	/** Almanac didn't drive the weather for part of the day: the feature or the {@code advance_weather} game rule was off. */
	public static final int NOT_DRIVEN = 1 << 9;
	private static final int FLAG_MASK = 0xFF00;

	private WeatherRecord() {
	}

	/** The weather of a slot, or {@code null} if it is unknown. */
	public static WeatherState slot(int record, int slot) {
		return WeatherState.byCode((record >>> (checkSlot(slot) * 2)) & 0b11);
	}

	public static int withSlot(int record, int slot, WeatherState state) {
		int shift = checkSlot(slot) * 2;
		int code = state == null ? 0 : state.code();
		return (record & ~(0b11 << shift)) | (code << shift);
	}

	public static int withFlags(int record, int flags) {
		return record | (flags & FLAG_MASK);
	}

	public static boolean has(int record, int flag) {
		return (record & flag & FLAG_MASK) != 0;
	}

	/** How many slots of the day are known to have had rain, snow or thunder. */
	public static int precipitatingSlots(int record) {
		int count = 0;
		for (int slot = 0; slot < WeatherSchedule.SLOTS_PER_DAY; slot++) {
			WeatherState state = slot(record, slot);
			if (state != null && state.precipitating()) {
				count++;
			}
		}
		return count;
	}

	private static int checkSlot(int slot) {
		if (slot < 0 || slot >= WeatherSchedule.SLOTS_PER_DAY) {
			throw new IllegalArgumentException("slot must be 0-" + (WeatherSchedule.SLOTS_PER_DAY - 1) + ": " + slot);
		}
		return slot;
	}

	/**
	 * Counts which weather held during each slot of one day, tick by tick. A slot is logged as the
	 * weather that held longest in it (ties go to the wetter one), so a stray tick doesn't count.
	 */
	public static final class Tally {
		private final int[][] ticks = new int[WeatherSchedule.SLOTS_PER_DAY][WeatherState.values().length];
		private int flags;

		public void add(int slot, WeatherState state) {
			ticks[checkSlot(slot)][state.ordinal()]++;
		}

		public void flag(int flag) {
			flags |= flag & FLAG_MASK;
		}

		/** Writes what was counted over {@code previous}: slots with no ticks keep what {@code previous} says. */
		public int writeOver(int previous) {
			int record = withFlags(previous, flags);
			for (int slot = 0; slot < WeatherSchedule.SLOTS_PER_DAY; slot++) {
				WeatherState longest = null;
				int most = 0;
				for (WeatherState state : WeatherState.values()) {
					int count = ticks[slot][state.ordinal()];
					if (count > 0 && count >= most) {
						longest = state;
						most = count;
					}
				}
				if (longest != null) {
					record = withSlot(record, slot, longest);
				}
			}
			return record;
		}

		public boolean isEmpty() {
			if (flags != 0) {
				return false;
			}
			for (int[] slot : ticks) {
				for (int count : slot) {
					if (count > 0) {
						return false;
					}
				}
			}
			return true;
		}

		public void clear() {
			for (int[] slot : ticks) {
				java.util.Arrays.fill(slot, 0);
			}
			flags = 0;
		}
	}
}
