package io.github.bokoehler.almanac.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

/**
 * Almanac has stepped back because something else changed the weather, and when it takes over again.
 * Saved with the world, so a {@code /weather clear 3d} survives a restart.
 *
 * @param until what ends the hold
 * @param day   for {@link Until#SLOT_ENDS}: the elapsed day of the slot
 * @param slot  for {@link Until#SLOT_ENDS}: the slot
 */
public record WeatherHold(Until until, long day, int slot) {
	public static final Codec<WeatherHold> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Until.CODEC.fieldOf("until").forGetter(WeatherHold::until),
			Codec.LONG.optionalFieldOf("day", 0L).forGetter(WeatherHold::day),
			Codec.INT.optionalFieldOf("slot", 0).forGetter(WeatherHold::slot)
	).apply(instance, WeatherHold::new));

	public enum Until implements StringRepresentable {
		/** Vanilla's clear-weather timer runs out ({@code /weather clear}). */
		CLEAR_TIMER_ENDS("clear_timer_ends"),
		/** Vanilla's rain timer runs out ({@code /weather rain} or {@code /weather thunder}). */
		RAIN_TIMER_ENDS("rain_timer_ends"),
		/** The slot it happened in ends (sleeping through rain, or a change with no timer). */
		SLOT_ENDS("slot_ends");

		public static final Codec<Until> CODEC = StringRepresentable.fromEnum(Until::values);

		private final String name;

		Until(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}
}
