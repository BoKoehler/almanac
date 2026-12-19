package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.climate.ClimateBreakdown;
import io.github.bokoehler.almanac.climate.ClimateModel;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ClimateSeed;
import io.github.bokoehler.almanac.climate.YearVariation;
import io.github.bokoehler.almanac.config.Feature;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * The live climate at a place, on either side. Server and client read the same synced inputs (date,
 * overworld clock, biome table, climate settings, rain level), so they get the same answer.
 */
public final class WorldClimate {
	/** How strongly years differ until presets set it (Phase 1, task 9). 0 = every year identical, 2 = wild. */
	public static final double DEFAULT_VARIATION_STRENGTH = 1.0;

	public static final AttachmentType<ClimateSettings> SETTINGS = AttachmentRegistry.create(
			Almanac.id("climate_settings"),
			builder -> builder.syncWith(ClimateSettings.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private WorldClimate() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(WorldClimate::refreshSettings);
	}

	/** Works the settings out again from the world seed and the config, and syncs them if they changed. */
	public static ClimateSettings refreshSettings(MinecraftServer server) {
		ClimateSettings settings = new ClimateSettings(
				ClimateSeed.fromWorldSeed(server.overworld().getSeed()),
				DEFAULT_VARIATION_STRENGTH,
				Almanac.config().isEnabled(Feature.SEASONAL_PRECIPITATION),
				Almanac.config().isEnabled(Feature.YEAR_TIMELINE));
		if (!settings.equals(server.globalAttachments().getAttached(SETTINGS))) {
			server.globalAttachments().setAttached(SETTINGS, settings);
		}
		return settings;
	}

	/** The climate settings: on the server worked out from the world seed, on a client as last synced. */
	public static ClimateSettings settings(Level level) {
		if (level.getServer() != null && !level.isClientSide()) {
			return settings(level.getServer());
		}
		ClimateSettings settings = level.globalAttachments().getAttached(SETTINGS);
		return settings == null ? ClimateSettings.NONE : settings;
	}

	/**
	 * Whether timelines on the year clock apply in {@code level}: the server keeps that clock in step
	 * with the calendar. A cheap read with no side effects, safe while the server is still starting
	 * (false until the settings exist), because environment attributes ask it many times a tick.
	 */
	public static boolean yearTimelineActive(Level level) {
		ClimateSettings settings = level.globalAttachments().getAttached(SETTINGS);
		return settings != null && settings.yearTimeline();
	}

	public static ClimateSettings settings(MinecraftServer server) {
		ClimateSettings settings = server.globalAttachments().getAttached(SETTINGS);
		return settings == null ? refreshSettings(server) : settings;
	}

	public static YearVariation variation(Level level) {
		return settings(level).variation();
	}

	/**
	 * Every part of the climate at {@code pos} right now. Reads the biome at {@code pos}, so only call it
	 * for loaded positions (a player's, a ticking block's): it must never load a chunk.
	 */
	public static ClimateBreakdown breakdown(Level level, BlockPos pos) {
		return breakdown(level, level.getBiome(pos), pos.getY());
	}

	public static ClimateBreakdown breakdown(Level level, Holder<Biome> biome, double y) {
		return breakdown(level, biome, y, DayCounter.fractionOfDay(level.getOverworldClockTime()));
	}

	/** The climate at another hour of today, for example {@link io.github.bokoehler.almanac.climate.DiurnalCycle#COLDEST}. */
	public static ClimateBreakdown breakdown(Level level, Holder<Biome> biome, double y, double dayFraction) {
		CalendarDate date = AlmanacCalendar.today(level);
		ClimateProfile profile = BiomeClimates.profile(level, biome);
		return ClimateModel.breakdown(profile, variation(level), date.year(), date.yearProgress(dayFraction),
				dayFraction, y, level.getRainLevel(1.0F));
	}
}
