package io.github.bokoehler.almanac.content;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.ClockRate;
import io.github.bokoehler.almanac.calendar.DayLength;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.config.AlmanacConfig;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.config.Toggle;
import io.github.bokoehler.almanac.debug.ClimateReport;
import io.github.bokoehler.almanac.debug.FastForward;
import io.github.bokoehler.almanac.debug.FastForwardSpeed;
import io.github.bokoehler.almanac.debug.WeatherReport;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.biome.Biome;
import java.util.List;
import java.util.Locale;

/**
 * The {@code /almanac} command tree.
 *
 * <ul>
 *   <li>{@code /almanac date}: today's date (anyone).</li>
 *   <li>{@code /almanac date set <season> [day]}: jump to a day of a season in the current year (operators).</li>
 *   <li>{@code /almanac date add <days>}: move the calendar forward (operators).</li>
 *   <li>{@code /almanac biome [biome]}: the climate profile of a biome, or of the biome you're in (anyone).</li>
 *   <li>{@code /almanac here}: every part of the climate where you stand (anyone).</li>
 *   <li>{@code /almanac weather}: the weather plan for today and the next three days, what the log
 *       recorded, and whether Almanac is in charge (gamemasters).</li>
 *   <li>{@code /almanac fastforward <days> [seconds_per_day]} and {@code /almanac fastforward stop}: a
 *       time-lapse of the overworld clock (operators).</li>
 *   <li>{@code /almanac config}: the preset and which features are on (operators).</li>
 *   <li>{@code /almanac config reload}: reads {@code config/almanac.json} again and applies it at once,
 *       for servers, whose file can't be edited from the in-game config screen (operators).</li>
 * </ul>
 */
public final class AlmanacCommands {
	private static final int MAX_DAYS_TO_ADD = 100_000;

	private AlmanacCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher, buildContext));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
		LiteralArgumentBuilder<CommandSourceStack> set = Commands.literal("set")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
		for (Season season : Season.values()) {
			set.then(Commands.literal(season.id())
					.executes(context -> setDate(context, season, 1))
					.then(Commands.argument("day", IntegerArgumentType.integer(1, CalendarDate.MAX_DAYS_PER_SEASON))
							.executes(context -> setDate(context, season, IntegerArgumentType.getInteger(context, "day")))));
		}

		dispatcher.register(Commands.literal(Almanac.MOD_ID)
				.then(Commands.literal("date")
						.executes(AlmanacCommands::queryDate)
						.then(set)
						.then(Commands.literal("add")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.argument("days", IntegerArgumentType.integer(1, MAX_DAYS_TO_ADD))
										.executes(context -> addDays(context, IntegerArgumentType.getInteger(context, "days"))))))
				.then(Commands.literal("biome")
						.executes(context -> queryBiome(context,
								context.getSource().getLevel().getBiome(BlockPos.containing(context.getSource().getPosition()))))
						.then(Commands.argument("biome", ResourceArgument.resource(buildContext, Registries.BIOME))
								.executes(context -> queryBiome(context, ResourceArgument.getResource(context, "biome", Registries.BIOME)))))
				.then(Commands.literal("here")
						.executes(AlmanacCommands::here))
				.then(Commands.literal("weather")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(AlmanacCommands::weather))
				.then(Commands.literal("fastforward")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("stop")
								.executes(AlmanacCommands::stopFastForward))
						.then(Commands.argument("days", IntegerArgumentType.integer(1, FastForward.MAX_DAYS))
								.executes(context -> fastForward(context, IntegerArgumentType.getInteger(context, "days"),
										FastForwardSpeed.DEFAULT_SECONDS_PER_DAY))
								.then(Commands.argument("seconds_per_day", DoubleArgumentType.doubleArg(
												FastForwardSpeed.MIN_SECONDS_PER_DAY, FastForwardSpeed.MAX_SECONDS_PER_DAY))
										.executes(context -> fastForward(context, IntegerArgumentType.getInteger(context, "days"),
												DoubleArgumentType.getDouble(context, "seconds_per_day"))))))
				.then(Commands.literal("config")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(AlmanacCommands::showConfig)
						.then(Commands.literal("reload")
								.executes(AlmanacCommands::reloadConfig))));
	}

	private static int showConfig(CommandContext<CommandSourceStack> context) {
		AlmanacConfig config = Almanac.config();
		CommandSourceStack source = context.getSource();
		source.sendSuccess(() -> Component.translatable("commands.almanac.config.preset",
				Component.translatable("almanac.config.preset." + config.preset().id())), false);
		for (Feature feature : Feature.values()) {
			Toggle toggle = config.toggle(feature);
			Component state = Component.translatable(config.isEnabled(feature) ? "almanac.config.on" : "almanac.config.off");
			Component how = toggle == Toggle.PRESET
					? Component.translatable("commands.almanac.config.from_preset")
					: Component.translatable("commands.almanac.config.forced");
			Component who = feature.scope() == Feature.Scope.PLAYER
					? Component.translatable("commands.almanac.config.player")
					: Component.empty();
			source.sendSuccess(() -> Component.translatable("commands.almanac.config.feature", feature.key(), state, how, who), false);
		}
		return 1;
	}

	private static int reloadConfig(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		List<String> problems = Almanac.reloadConfig();
		Almanac.applyConfig(source.getServer());
		for (String problem : problems) {
			source.sendFailure(Component.literal(problem));
		}
		source.sendSuccess(() -> Component.translatable("commands.almanac.config.reloaded",
				Component.translatable("almanac.config.preset." + Almanac.config().preset().id())), true);
		return 1;
	}

	private static int here(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		BlockPos pos = BlockPos.containing(source.getPosition());
		for (Component line : ClimateReport.lines(source.getLevel(), pos)) {
			source.sendSuccess(() -> line, false);
		}
		return 1;
	}

	private static int weather(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		for (Component line : WeatherReport.lines(source.getServer())) {
			source.sendSuccess(() -> line, false);
		}
		return 1;
	}

	private static int fastForward(CommandContext<CommandSourceStack> context, int days, double secondsPerDay) {
		CommandSourceStack source = context.getSource();
		switch (FastForward.start(source, days, secondsPerDay)) {
			case STARTED -> {
				source.sendSuccess(() -> Component.translatableWithFallback("commands.almanac.fastforward.started",
						"Fast-forwarding %s days at %s seconds per day. Stop with /almanac fastforward stop.",
						days, String.format(Locale.ROOT, "%.1f", secondsPerDay)), true);
				return days;
			}
			case ALREADY_RUNNING -> source.sendFailure(Component.translatableWithFallback("commands.almanac.fastforward.running",
					"A fast-forward is already running. Stop it first with /almanac fastforward stop."));
			case TIME_FROZEN -> source.sendFailure(Component.translatableWithFallback("commands.almanac.fastforward.frozen",
					"Time is frozen in this world (the advance_time game rule is off), so there is nothing to speed up."));
		}
		return 0;
	}

	private static int stopFastForward(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!FastForward.stop(source.getServer())) {
			source.sendFailure(Component.translatableWithFallback("commands.almanac.fastforward.not_running",
					"No fast-forward is running."));
			return 0;
		}
		source.sendSuccess(() -> Component.translatableWithFallback("commands.almanac.fastforward.stopped",
				"Fast-forward stopped. The date is now %s", dateLine(AlmanacCalendar.today(source.getServer()))), true);
		return 1;
	}

	private static int queryBiome(CommandContext<CommandSourceStack> context, Holder<Biome> biome) {
		CommandSourceStack source = context.getSource();
		ClimateProfile profile = BiomeClimates.profile(source.getLevel(), biome);
		BiomeClimateTable table = BiomeClimates.serverTable();
		boolean fromData = table != null && biome.unwrapKey().map(table.fromData()::contains).orElse(false);
		int daysPerYear = AlmanacCalendar.today(source.getServer()).daysPerSeason() * Season.values().length;
		String name = biome.unwrapKey().map(key -> key.identifier().toString()).orElse("?");
		Component zone = Component.translatableWithFallback("almanac.zone." + profile.zone().id(), englishName(profile.zone()));
		Component origin = fromData
				? Component.translatableWithFallback("commands.almanac.biome.from_data", "from data files")
				: Component.translatableWithFallback("commands.almanac.biome.automatic", "worked out from the biome's data and tags");
		source.sendSuccess(() -> Component.translatableWithFallback("commands.almanac.biome",
				"%s: %s climate (%s). Yearly mean %s °C, seasons ±%s °C, day/night range %s °C, warmest weeks %s days after midsummer, latitude %s°, moisture %s",
				name, zone, origin, number(profile.meanTemperature()), number(profile.seasonalAmplitude()),
				number(profile.diurnalRange()), Math.round(profile.seasonalLag() * daysPerYear),
				number(profile.latitude()), String.format(Locale.ROOT, "%.2f", profile.moisture())), false);
		return 1;
	}

	private static String number(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static String englishName(ClimateZone zone) {
		String id = zone.id();
		return Character.toUpperCase(id.charAt(0)) + id.substring(1);
	}

	private static int queryDate(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		CalendarDate today = AlmanacCalendar.today(source.getServer());
		source.sendSuccess(() -> dateLine(today), false);
		if (!Almanac.config().isEnabled(Feature.ADVANCE_SEASONS)) {
			source.sendSuccess(() -> Component.translatableWithFallback("commands.almanac.date.paused",
					"Seasons are paused: calendar.advance_seasons is off in config/almanac.json."), false);
		}
		source.sendSuccess(() -> daylightLine(source.getServer()), false);
		return (int) today.day();
	}

	private static int setDate(CommandContext<CommandSourceStack> context, Season season, int dayOfSeason) {
		CommandSourceStack source = context.getSource();
		CalendarDate today = AlmanacCalendar.today(source.getServer());
		if (dayOfSeason > today.daysPerSeason()) {
			source.sendFailure(Component.translatableWithFallback("commands.almanac.date.day_too_large",
					"A season has %s days in this world.", today.daysPerSeason()));
			return 0;
		}
		CalendarDate date = CalendarDate.of(today.year(), season, dayOfSeason, today.daysPerSeason());
		AlmanacCalendar.setDate(source.getServer(), date);
		source.sendSuccess(() -> Component.translatableWithFallback("commands.almanac.date.set",
				"The date is now %s", dateLine(date)), true);
		return 1;
	}

	private static int addDays(CommandContext<CommandSourceStack> context, int days) {
		CommandSourceStack source = context.getSource();
		CalendarDate date = AlmanacCalendar.today(source.getServer()).plusDays(days);
		AlmanacCalendar.setDate(source.getServer(), date);
		source.sendSuccess(() -> Component.translatableWithFallback("commands.almanac.date.add",
				"Moved the calendar forward %s days. The date is now %s", days, dateLine(date)), true);
		return days;
	}

	/** "Early Spring, day 3 of 28, year 1", translated where the client has Almanac's language files. */
	/** Today's hours of daylight and of night (the seasonal day length), as {@code /almanac date} shows them. */
	static Component daylightLine(MinecraftServer server) {
		if (!Almanac.config().isEnabled(Feature.DAY_LENGTH)) {
			return Component.translatableWithFallback("commands.almanac.date.daylight_off",
					"Days and nights are 12 hours each all year: calendar.day_length is off in config/almanac.json.");
		}
		double hours = DayLength.hours(ClockRate.daylight(server));
		float speed = server.clockManager().getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD)).rate();
		return Component.translatableWithFallback("commands.almanac.date.daylight",
				"Daylight today: %s hours, night %s hours (the clock runs at %s× now)",
				oneDecimal(hours), oneDecimal(24.0 - hours), String.format(Locale.ROOT, "%.2f", speed));
	}

	private static String oneDecimal(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	public static Component dateLine(CalendarDate date) {
		Component season = Component.translatableWithFallback("almanac.season." + date.season().id(), date.season().englishName());
		Component part = Component.translatableWithFallback("almanac.subseason." + date.subSeason().id(),
				date.subSeason().englishName() + " %s", season);
		return Component.translatableWithFallback("almanac.date", "%s, day %s of %s, year %s",
				part, date.dayOfSeason(), date.daysPerSeason(), date.year());
	}
}
