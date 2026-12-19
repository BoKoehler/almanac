package io.github.bokoehler.almanac.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bokoehler.almanac.climate.WeatherRecord;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * What the weather actually did, one packed {@link WeatherRecord} per day, for the last
 * {@value #MAX_DAYS} days (about nine years of 28-day seasons, 4 KB). Days are counted with the
 * calendar's elapsed-day counter, which only ever moves forward one day at a time. Immutable.
 *
 * @param firstDay the elapsed day of {@code records[0]}
 * @param records  one record per day from {@code firstDay} on
 */
public record WeatherLog(long firstDay, int[] records) {
	public static final int MAX_DAYS = 1024;
	public static final WeatherLog EMPTY = new WeatherLog(0, new int[0]);

	public static final Codec<WeatherLog> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("first_day").forGetter(WeatherLog::firstDay),
			Codec.INT_STREAM.fieldOf("days").forGetter(log -> IntStream.of(log.records))
	).apply(instance, (first, days) -> new WeatherLog(first, days.toArray())));

	public WeatherLog {
		records = records.length > MAX_DAYS
				? Arrays.copyOfRange(records, records.length - MAX_DAYS, records.length)
				: records.clone();
		if (records.length == 0) {
			firstDay = 0;
		}
	}

	public boolean isEmpty() {
		return records.length == 0;
	}

	public int size() {
		return records.length;
	}

	/** The last day in the log. Only meaningful when not empty. */
	public long lastDay() {
		return firstDay + records.length - 1;
	}

	/** The record for a day, or {@link WeatherRecord#EMPTY} if the log doesn't reach it. */
	public int get(long day) {
		long index = day - firstDay;
		return index >= 0 && index < records.length ? records[(int) index] : WeatherRecord.EMPTY;
	}

	public boolean contains(long day) {
		long index = day - firstDay;
		return index >= 0 && index < records.length;
	}

	/**
	 * A copy with the record for {@code day} set. Days between the end of the log and {@code day} are
	 * filled with empty records, and the oldest days are dropped beyond {@value #MAX_DAYS}. A day before
	 * the start of the log can't be added (the counter never goes back), so it starts a new log.
	 */
	public WeatherLog with(long day, int record) {
		if (records.length == 0 || day < firstDay) {
			return new WeatherLog(day, new int[] {record});
		}
		long index = day - firstDay;
		if (index < records.length) {
			int[] copy = records.clone();
			copy[(int) index] = record;
			return new WeatherLog(firstDay, copy);
		}
		long newFirst = Math.max(firstDay, day - MAX_DAYS + 1);
		int[] copy = new int[(int) (day - newFirst + 1)];
		for (long d = newFirst; d < firstDay + records.length; d++) {
			copy[(int) (d - newFirst)] = records[(int) (d - firstDay)];
		}
		copy[copy.length - 1] = record;
		return new WeatherLog(newFirst, copy);
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof WeatherLog log && log.firstDay == firstDay && Arrays.equals(log.records, records);
	}

	@Override
	public int hashCode() {
		return Long.hashCode(firstDay) * 31 + Arrays.hashCode(records);
	}

	@Override
	public String toString() {
		return "WeatherLog[firstDay=" + firstDay + ", days=" + records.length + "]";
	}
}
