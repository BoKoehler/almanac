package io.github.bokoehler.almanac.gametest;

import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.CalendarState;
import io.github.bokoehler.almanac.calendar.DayCounter;
import io.github.bokoehler.almanac.calendar.Season;
import io.github.bokoehler.almanac.debug.FastForward;
import io.github.bokoehler.almanac.debug.FastForwardSpeed;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;

/**
 * Server-side tests for the calendar. Run with {@code ./gradlew runGameTest} (also part of
 * {@code ./gradlew build}).
 *
 * <p>Tests in one batch run at the same time and share one server, so every step that changes the
 * clock or the date (including {@code /almanac fastforward}) lives in the single ordered sequence of
 * {@link #calendarFollowsTheClockAndCommands}.
 */
public class CalendarGameTests {
	private static final long DAY = DayCounter.TICKS_PER_DAY;

	@GameTest(maxTicks = 300)
	public void calendarFollowsTheClockAndCommands(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerClockManager clocks = server.clockManager();
		Holder<WorldClock> overworld = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		CommandSourceStack console = server.createCommandSourceStack().withSuppressedOutput();
		long[] day = new long[1];
		long[] start = new long[1];

		helper.startSequence()
				// The day counter: one day per forward rollover, however far the clock jumps.
				.thenExecute(() -> {
					day[0] = AlmanacCalendar.today(server).day();
					clocks.setTotalTicks(overworld, nextDayStart(helper) + 100);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 1, "after one day rollover");
					clocks.setTotalTicks(overworld, nextDayStart(helper) + 5 * DAY + 100);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 2, "after skipping six days at once (counts as one)");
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
				// /almanac fastforward: three days at top speed, ending at the same time of day at the old rate.
				.thenExecute(() -> {
					day[0] = AlmanacCalendar.today(server).day();
					start[0] = clocks.getInstance(overworld).totalTicks();
					server.getCommands().performPrefixedCommand(console, "almanac fastforward 3 1.2");
					helper.assertTrue(FastForward.isRunning(), "a fast-forward should be running");
					helper.assertValueEqual(clocks.getInstance(overworld).rate(), FastForwardSpeed.MAX_RATE, "clock rate while fast-forwarding");
				})
				.thenWaitUntil(() -> helper.assertFalse(FastForward.isRunning(), "the fast-forward should have finished"))
				.thenExecute(() -> {
					expectDay(helper, server, day[0] + 3, "after fast-forwarding three days");
					long end = clocks.getInstance(overworld).totalTicks();
					long target = start[0] + 3 * DAY;
					helper.assertTrue(end >= target && end <= target + 5, "the clock should stop on " + target + " (same time of day), was " + end);
					helper.assertValueEqual(clocks.getInstance(overworld).rate(), 1.0F, "clock rate after fast-forwarding");
				})
				.thenSucceed();
	}

	@GameTest
	public void calendarStateSurvivesSavingAndSyncing(GameTestHelper helper) {
		CalendarState state = new CalendarState(1234, 31, 98765);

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
