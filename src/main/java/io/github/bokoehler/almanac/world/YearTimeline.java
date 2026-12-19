package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.calendar.YearClock;
import net.minecraft.core.Holder;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.Level;
import net.minecraft.world.timeline.AttributeTrackSampler;
import net.minecraft.world.timeline.Timeline;

/**
 * Applies timelines on the {@code almanac:year} clock (Almanac's year timeline, and any a datapack adds)
 * only while the server keeps that clock in step with the calendar
 * ({@link io.github.bokoehler.almanac.config.Feature#YEAR_TIMELINE}). Turning the feature off restores
 * vanilla's sky at once, on the server and on every client, without a restart.
 *
 * <p>Called from {@code EnvironmentAttributeSystemMixin} while a level builds its environment-attribute
 * layers, in the place the timeline would have gone, so the layer order (dimension, biomes, timelines in
 * tag order, weather) stays vanilla's. Other timelines are left to vanilla.
 */
public final class YearTimeline {
	private YearTimeline() {
	}

	/** True if {@code timeline} runs on the year clock. */
	public static boolean isOnYearClock(Holder<Timeline> timeline) {
		return timeline.value().clock().is(YearClock.KEY);
	}

	/** Adds one layer per track of {@code timeline}, each of which passes values through while the year clock is not kept. */
	public static void addSwitchableLayers(EnvironmentAttributeSystem.Builder builder, Holder<Timeline> timeline, Level level) {
		for (EnvironmentAttribute<?> attribute : timeline.value().attributes()) {
			addSwitchableLayer(builder, timeline.value(), attribute, level);
		}
	}

	private static <V> void addSwitchableLayer(EnvironmentAttributeSystem.Builder builder, Timeline timeline, EnvironmentAttribute<V> attribute, Level level) {
		AttributeTrackSampler<V, ?> track = timeline.createTrackSampler(attribute, level.clockManager());
		builder.addTimeBasedLayer(attribute, (value, cacheTickId) ->
				WorldClimate.yearTimelineActive(level) ? track.applyTimeBased(value, cacheTickId) : value);
	}
}
