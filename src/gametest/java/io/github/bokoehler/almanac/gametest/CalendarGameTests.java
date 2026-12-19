package io.github.bokoehler.almanac.gametest;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.CalendarState;
import io.github.bokoehler.almanac.calendar.ClockRate;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.calendar.DayLength;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.calendar.YearClock;
import io.github.bokoehler.almanac.calendar.YearClockPosition;
import io.github.bokoehler.almanac.climate.WeatherRecord;
import io.github.bokoehler.almanac.climate.WeatherSchedule;
import io.github.bokoehler.almanac.climate.WeatherState;
import io.github.bokoehler.almanac.config.AlmanacConfig;
import io.github.bokoehler.almanac.config.ConfigIO;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.config.Preset;
import io.github.bokoehler.almanac.debug.FastForward;
import io.github.bokoehler.almanac.debug.FastForwardSpeed;
import io.github.bokoehler.almanac.world.ClimateSettings;
import io.github.bokoehler.almanac.world.WeatherAuthority;
import io.github.bokoehler.almanac.world.WeatherForecast;
import io.github.bokoehler.almanac.world.WeatherHold;
import io.github.bokoehler.almanac.world.WorldClimate;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

/**
 * Server-side tests for the calendar. Run with {@code ./gradlew runGameTest} (also part of
 * {@code ./gradlew build}).
 *
 * <p>Tests in one batch run at the same time and share one server, so every step that changes the
 * clock, the date or the weather (including {@code /almanac fastforward} and the weather authority's
 * takeover rules, the year clock and the clock's rate) lives in the single ordered sequence of
 * {@link #calendarFollowsTheClockAndCommands}.
 */
public class CalendarGameTests {
	private static final long DAY = DayCounter.TICKS_PER_DAY;

	@GameTest(maxTicks = 1200)
	public void calendarFollowsTheClockAndCommands(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerClockManager clocks = server.clockManager();
		Holder<WorldClock> overworld = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		CommandSourceStack console = server.createCommandSourceStack().withSuppressedOutput();
		long[] day = new long[1];
		long[] start = new long[1];
		long[] elapsed = new long[1];
		float[] stars = new float[2];
		CalendarDate[] dateBefore = new CalendarDate[1];
		String[] savedConfig = new String[1];
		Preset[] presetBefore = new Preset[1];

		helper.startSequence()
				// The day counter: one day per forward rollover, however far the clock jumps.
				.thenExecute(() -> {
					day[0] = AlmanacCalendar.today(server).day();
					elapsed[0] = AlmanacCalendar.state(server).elapsedDays();
					clocks.setTotalTicks(overworld, nextDayStart(helper) + 100);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 1, "after one day rollover");
					expectYearClockInStep(helper, server, "after one day rollover");
					clocks.setTotalTicks(overworld, nextDayStart(helper) + 5 * DAY + 100);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 2, "after skipping six days at once (counts as one)");
					expectYearClockInStep(helper, server, "after skipping six days at once");
					clocks.setTotalTicks(overworld, 500);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 2, "after setting the time backward");
					clocks.setTotalTicks(overworld, DAY + 500);
				})
				.thenIdle(2)
				.thenExecute(() -> expectDay(helper, server, day[0] + 3, "after the first rollover following a backward jump"))
				// The /almanac date commands.
				.thenExecute(() -> {
					server.getCommands().performPrefixedCommand(console, "almanac date set winter 5");
					CalendarDate date = AlmanacCalendar.today(server);
					helper.assertValueEqual(date.season(), Season.WINTER, "season after /almanac date set winter 5");
					helper.assertValueEqual(date.dayOfSeason(), 5, "day of season after /almanac date set winter 5");

					server.getCommands().performPrefixedCommand(console, "almanac date add " + date.daysPerSeason());
					CalendarDate later = AlmanacCalendar.today(server);
					helper.assertValueEqual(later.season(), Season.SPRING, "season one season after winter");
					helper.assertValueEqual(later.year(), date.year() + 1, "year after passing the end of winter");
					helper.assertValueEqual(later.dayOfSeason(), 5, "day of season after adding a whole season");
				})
				.thenIdle(1)
				.thenExecute(() -> expectYearClockInStep(helper, server, "after /almanac date"))
				// /almanac fastforward: three days at top speed, ending at the same time of day at the old rate.
				.thenExecute(() -> {
					day[0] = AlmanacCalendar.today(server).day();
					start[0] = clocks.getInstance(overworld).totalTicks();
					server.getCommands().performPrefixedCommand(console, "almanac fastforward 3 1.2");
					helper.assertTrue(FastForward.isRunning(), "a fast-forward should be running");
					helper.assertValueEqual(clocks.getInstance(overworld).rate(), FastForwardSpeed.MAX_RATE, "clock rate while fast-forwarding");
				})
				.thenIdle(1)
				.thenExecute(() -> expectYearClockInStep(helper, server, "while fast-forwarding"))
				.thenWaitUntil(() -> helper.assertFalse(FastForward.isRunning(), "the fast-forward should have finished"))
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 3, "after fast-forwarding three days");
					long end = clocks.getInstance(overworld).totalTicks();
					long target = start[0] + 3 * DAY;
					helper.assertTrue(end >= target && end <= target + 5, "the clock should stop on " + target + " (same time of day), was " + end);
					helper.assertFalse(YearClockPosition.rateDiffers(clocks.getInstance(overworld).rate(), ClockRate.seasonalRate(server)),
							"clock rate after fast-forwarding should be the normal seasonal one, " + ClockRate.seasonalRate(server)
									+ ", was " + clocks.getInstance(overworld).rate());
					helper.assertValueEqual(AlmanacCalendar.state(server).elapsedDays(), elapsed[0] + 6,
							"elapsed days after three rollovers and three fast-forwarded days (setting the date doesn't count)");
					expectYearClockInStep(helper, server, "after fast-forwarding");
				})
				// The weather authority applies the plan...
				.thenIdle(2)
				.thenExecute(() -> expectPlannedWeather(helper, server, "after the fast-forward"))
				// ...steps back for /weather until it runs out...
				.thenExecute(() -> server.getCommands().performPrefixedCommand(console, "weather thunder 2000"))
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertTrue(server.getWeatherData().isThundering(), "/weather thunder should stand");
					helper.assertValueEqual(WeatherAuthority.hold(server), new WeatherHold(WeatherHold.Until.RAIN_TIMER_ENDS, 0, 0),
							"hold after /weather thunder");
					int today = WeatherAuthority.log(server).get(AlmanacCalendar.state(server).elapsedDays());
					helper.assertTrue(WeatherRecord.has(today, WeatherRecord.OVERRIDDEN), "today's log should say the weather was overridden");
					server.getCommands().performPrefixedCommand(console, "weather clear 100");
				})
				.thenIdle(2)
				.thenExecute(() -> helper.assertValueEqual(WeatherAuthority.hold(server),
						new WeatherHold(WeatherHold.Until.CLEAR_TIMER_ENDS, 0, 0), "hold after /weather clear 100"))
				.thenWaitUntil(() -> helper.assertTrue(WeatherAuthority.hold(server) == null, "Almanac should take over once /weather clear runs out"))
				.thenExecute(() -> expectPlannedWeather(helper, server, "after /weather clear ran out"))
				// ...and keeps the rest of the slot dry after sleeping through rain.
				.thenExecute(() -> server.setWeatherParameters(0, 5000, true, false))
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertValueEqual(WeatherAuthority.hold(server), new WeatherHold(WeatherHold.Until.RAIN_TIMER_ENDS, 0, 0),
							"hold after another mod started rain");
					helper.getLevel().resetWeatherCycle();
				})
				.thenIdle(2)
				.thenExecute(() -> {
					WeatherHold hold = WeatherAuthority.hold(server);
					helper.assertTrue(hold != null && hold.until() == WeatherHold.Until.SLOT_ENDS, "hold after waking up from rain: " + hold);
					helper.assertFalse(server.getWeatherData().isRaining(), "waking up should leave it dry");
					long now = clocks.getInstance(overworld).totalTicks();
					clocks.setTotalTicks(overworld, (Math.floorDiv(now, WeatherSchedule.TICKS_PER_SLOT) + 1) * WeatherSchedule.TICKS_PER_SLOT + 10);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertTrue(WeatherAuthority.hold(server) == null, "Almanac should take over when the next slot starts");
					expectPlannedWeather(helper, server, "in the slot after waking up");
				})
				// The advance_weather game rule pauses Almanac as it pauses vanilla.
				.thenExecute(() -> {
					server.getCommands().performPrefixedCommand(console, "gamerule advance_weather false");
					server.setWeatherParameters(0, 50_000, true, true);
				})
				.thenIdle(3)
				.thenExecute(() -> {
					helper.assertTrue(server.getWeatherData().isThundering(), "weather set while advance_weather is off should stay");
					helper.assertTrue(WeatherAuthority.hold(server) == null, "no hold while advance_weather is off");
					server.getCommands().performPrefixedCommand(console, "gamerule advance_weather true");
				})
				.thenIdle(2)
				.thenExecute(() -> expectPlannedWeather(helper, server, "after advance_weather was turned back on"))
				// The year timeline: brighter stars and no firefly song on a winter night...
				.thenExecute(() -> {
					server.getCommands().performPrefixedCommand(console, "weather clear");
					server.getCommands().performPrefixedCommand(console, "almanac date set summer 15");
					clocks.setTotalTicks(overworld, todayAt(helper, 18_000));
				})
				// Rain dims the stars, so wait for the sky to clear completely.
				.thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getRainLevel(1.0F) == 0.0F, "the rain should have cleared"))
				.thenExecute(() -> {
					expectYearClockInStep(helper, server, "on a summer night");
					stars[0] = starBrightness(helper);
					helper.assertTrue(fireflySounds(helper), "firefly bushes should sing on a summer night");
					server.getCommands().performPrefixedCommand(console, "almanac date set winter 15");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectYearClockInStep(helper, server, "on a winter night");
					stars[1] = starBrightness(helper);
					helper.assertTrue(stars[1] > stars[0] * 1.5F,
							"winter stars (" + stars[1] + ") should be much brighter than summer stars (" + stars[0] + ")");
					helper.assertFalse(fireflySounds(helper), "firefly bushes should be quiet on a winter night");
					// ...and with the year timeline switched off, vanilla's night sky and sounds come back at once.
					setYearTimeline(server, false);
				})
				.thenIdle(1)
				.thenExecute(() -> {
					float vanillaStars = starBrightness(helper);
					helper.assertTrue(Math.abs(vanillaStars * 1.4F - stars[1]) < 0.01F,
							"with the year timeline off the stars should be vanilla's (" + vanillaStars + "), 1/1.4 of winter's " + stars[1]);
					helper.assertTrue(fireflySounds(helper), "with the year timeline off firefly bushes sing every night, as in vanilla");
					WorldClimate.refreshSettings(server);
					helper.assertTrue(WorldClimate.yearTimelineActive(helper.getLevel()), "the config turns the year timeline back on");
				})
				// A paused overworld clock pauses the year clock too.
				.thenExecute(() -> server.getCommands().performPrefixedCommand(console, "time pause"))
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertTrue(yearClock(server).isPaused(), "the year clock should pause with the overworld clock");
					server.getCommands().performPrefixedCommand(console, "time resume");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertFalse(yearClock(server).isPaused(), "the year clock should run again with the overworld clock");
					expectYearClockInStep(helper, server, "after /time resume");
				})
				// Seasonal day length: near midsummer the day half runs slow and the night half fast...
				.thenExecute(() -> {
					server.getCommands().performPrefixedCommand(console, "almanac date set summer 9");
					clocks.setTotalTicks(overworld, todayAt(helper, 6_000));
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectClockRate(helper, server, 1.0F, "on a midsummer day");
					helper.assertTrue(clocks.getInstance(overworld).rate() < 0.8F, "a midsummer day should run slow, was " + clocks.getInstance(overworld).rate());
					expectYearClockInStep(helper, server, "on a midsummer day");
					clocks.setTotalTicks(overworld, todayAt(helper, 18_000));
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectClockRate(helper, server, 1.0F, "on a midsummer night");
					helper.assertTrue(clocks.getInstance(overworld).rate() > 1.35F, "a midsummer night should run fast, was " + clocks.getInstance(overworld).rate());
					expectYearClockInStep(helper, server, "on a midsummer night");
					// ...a speed chosen with /time rate is kept, with the day length on top...
					server.getCommands().performPrefixedCommand(console, "time rate 2");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertValueEqual(ClockRate.baseRate(server), 2.0F, "base rate after /time rate 2");
					expectClockRate(helper, server, 2.0F, "after /time rate 2");
					server.getCommands().performPrefixedCommand(console, "time rate 1");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertValueEqual(ClockRate.baseRate(server), 1.0F, "base rate after /time rate 1");
					// ...and in midwinter it is the other way round.
					server.getCommands().performPrefixedCommand(console, "almanac date set winter 9");
					clocks.setTotalTicks(overworld, todayAt(helper, 6_000));
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectClockRate(helper, server, 1.0F, "on a midwinter day");
					helper.assertTrue(clocks.getInstance(overworld).rate() > 1.35F, "a midwinter day should run fast, was " + clocks.getInstance(overworld).rate());
					expectYearClockInStep(helper, server, "on a midwinter day");
					// /almanac config reload reads the file again and applies it at once: here the Scenery
					// preset (vanilla's weather) and a shorter season, which rescales today's date.
					dateBefore[0] = AlmanacCalendar.today(server);
					savedConfig[0] = readConfigFile();
					presetBefore[0] = Almanac.config().preset();
					AlmanacConfig scenery = ConfigIO.copy(Almanac.config());
					scenery.setPreset(Preset.SCENERY);
					scenery.calendar().setDaysPerSeason(14);
					writeConfigFile(scenery);
					server.getCommands().performPrefixedCommand(console, "almanac config reload");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertValueEqual(Almanac.config().preset(), Preset.SCENERY, "preset after /almanac config reload");
					helper.assertFalse(Almanac.config().isEnabled(Feature.WEATHER_SCHEDULE), "Scenery should leave the weather to vanilla");
					CalendarDate rescaled = AlmanacCalendar.today(server);
					helper.assertValueEqual(rescaled.daysPerSeason(), 14, "season length after the reload");
					helper.assertValueEqual(rescaled.season(), dateBefore[0].season(), "season after the season length changed");
					helper.assertValueEqual(rescaled.year(), dateBefore[0].year(), "year after the season length changed");
					restoreConfigFile(savedConfig[0]);
					server.getCommands().performPrefixedCommand(console, "almanac config reload");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					helper.assertValueEqual(Almanac.config().preset(), presetBefore[0], "preset after putting the file back");
					helper.assertValueEqual(AlmanacCalendar.today(server).daysPerSeason(), CalendarDate.DEFAULT_DAYS_PER_SEASON, "season length after putting the file back");
					helper.assertValueEqual(AlmanacCalendar.today(server).season(), dateBefore[0].season(), "season after putting the file back");
				})
				.thenSucceed();
	}

	private static @Nullable String readConfigFile() {
		try {
			return Files.exists(Almanac.configPath()) ? Files.readString(Almanac.configPath()) : null;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void writeConfigFile(AlmanacConfig config) {
		try {
			ConfigIO.write(Almanac.configPath(), config);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void restoreConfigFile(@Nullable String saved) {
		try {
			if (saved == null) {
				Files.deleteIfExists(Almanac.configPath());
			} else {
				Files.writeString(Almanac.configPath(), saved);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** The overworld clock runs at {@code base} times the seasonal day-length factor for today and the time of day. */
	private static void expectClockRate(GameTestHelper helper, MinecraftServer server, float base, String when) {
		ClockInstance clock = server.clockManager().getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD));
		float expected = (float) (base * DayLength.rateFactor(ClockRate.daylight(server), clock.totalTicks()));
		helper.assertFalse(YearClockPosition.rateDiffers(clock.rate(), expected),
				"overworld clock rate " + when + " should be " + expected + ", was " + clock.rate());
	}

	private static ClockInstance yearClock(MinecraftServer server) {
		return server.clockManager().getInstance(YearClock.holder(server).orElseThrow());
	}

	/** The year clock reads the calendar's place in the standard year and runs at the matching rate. */
	private static void expectYearClockInStep(GameTestHelper helper, MinecraftServer server, String when) {
		ClockInstance year = yearClock(server);
		CalendarDate date = AlmanacCalendar.today(server);
		long ticksIntoDay = Math.floorMod(server.overworld().getOverworldClockTime(), DAY);
		long target = YearClockPosition.target(date.day(), ticksIntoDay, date.daysPerYear());
		helper.assertTrue(!YearClockPosition.needsReset(year.totalTicks(), target, year.rate()),
				"year clock " + when + " should read about " + target + " for " + AlmanacCalendar.describe(date) + ", was " + year.totalTicks());
		float overworldRate = server.clockManager().getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD)).rate();
		helper.assertFalse(YearClockPosition.rateDiffers(year.rate(), YearClockPosition.rate(overworldRate, date.daysPerYear())),
				"year clock rate " + when + " (" + year.rate() + ") should follow the overworld clock's " + overworldRate);
	}

	/** The overworld clock reading for {@code ticksIntoDay} on the current clock day (never crosses into another day). */
	private static long todayAt(GameTestHelper helper, long ticksIntoDay) {
		return DayCounter.clockDay(helper.getLevel().getOverworldClockTime()) * DAY + ticksIntoDay;
	}

	private static float starBrightness(GameTestHelper helper) {
		return helper.getLevel().environmentAttributes().getValue(EnvironmentAttributes.STAR_BRIGHTNESS, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)));
	}

	private static boolean fireflySounds(GameTestHelper helper) {
		return helper.getLevel().environmentAttributes().getValue(EnvironmentAttributes.FIREFLY_BUSH_SOUNDS, helper.absolutePos(BlockPos.ZERO));
	}

	private static void setYearTimeline(MinecraftServer server, boolean on) {
		ClimateSettings settings = WorldClimate.settings(server);
		server.globalAttachments().setAttached(WorldClimate.SETTINGS, new ClimateSettings(
				settings.climateSeed(), settings.variationStrength(), settings.seasonalPrecipitation(), on));
	}

	/** Vanilla's weather should be what Almanac planned for this slot. */
	private static void expectPlannedWeather(GameTestHelper helper, MinecraftServer server, String when) {
		long elapsed = AlmanacCalendar.state(server).elapsedDays();
		int slot = WeatherSchedule.slot(DayCounter.fractionOfDay(server.overworld().getOverworldClockTime()));
		WeatherState planned = WeatherForecast.planned(server, elapsed, slot);
		WeatherData data = server.getWeatherData();
		WeatherState actual = data.isRaining() ? (data.isThundering() ? WeatherState.THUNDER : WeatherState.RAIN) : WeatherState.CLEAR;
		helper.assertValueEqual(actual, planned, "weather " + when + " (day " + elapsed + ", slot " + slot + ")");
	}

	@GameTest
	public void calendarStateSurvivesSavingAndSyncing(GameTestHelper helper) {
		CalendarState state = new CalendarState(1234, 31, 98765, 2000);

		Tag saved = CalendarState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
		CalendarState loaded = CalendarState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
		helper.assertValueEqual(loaded, state, "calendar state after a save and load");

		ByteBuf buffer = Unpooled.buffer();
		CalendarState.STREAM_CODEC.encode(buffer, state);
		CalendarState synced = CalendarState.STREAM_CODEC.decode(buffer);
		helper.assertValueEqual(synced, state, "calendar state after a network sync");
		helper.succeed();
	}

	private static long nextDayStart(GameTestHelper helper) {
		long now = helper.getLevel().getOverworldClockTime();
		return (DayCounter.clockDay(now) + 1) * DAY;
	}

	private static void expectDay(GameTestHelper helper, MinecraftServer server, long expected, String when) {
		helper.assertValueEqual(AlmanacCalendar.today(server).day(), expected, "calendar day " + when);
	}
}
