package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.climate.WeatherState;
import io.github.bokoehler.almanac.world.WeatherTakeover.Observed;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays through vanilla's weather countdown the way {@code ServerLevel.advanceWeatherCycle} does. */
class WeatherTakeoverTest {
	/** What Almanac sets for clear weather, then one tick of vanilla's countdown. */
	private static final Observed CLEAR_SET = new Observed(5000, 0, 0, false, false);
	private static final Observed CLEAR_TICKED = new Observed(4999, 1, 1, false, false);
	private static final Observed RAIN_SET = new Observed(0, 5000, 5000, true, false);

	@Test
	void vanillasOwnCountdownIsNotAChange() {
		assertFalse(WeatherTakeover.changedByOthers(null, CLEAR_SET));
		assertFalse(WeatherTakeover.changedByOthers(CLEAR_SET, CLEAR_TICKED));
		assertFalse(WeatherTakeover.changedByOthers(CLEAR_TICKED, new Observed(4998, 1, 1, false, false)));
		assertFalse(WeatherTakeover.changedByOthers(RAIN_SET, new Observed(0, 4999, 4999, true, false)));
		assertFalse(WeatherTakeover.changedByOthers(RAIN_SET, RAIN_SET), "paused by /tick freeze");
		assertFalse(WeatherTakeover.changedByOthers(RAIN_SET, new Observed(0, 4998, 4998, true, false)), "two levels with weather");
	}

	@Test
	void weatherCommandsAndSleepAreChanges() {
		// /weather rain while clear
		assertTrue(WeatherTakeover.changedByOthers(CLEAR_TICKED, new Observed(0, 18000, 18000, true, false)));
		// /weather clear while already clear: the timer jumps up
		assertTrue(WeatherTakeover.changedByOthers(CLEAR_TICKED, new Observed(90000, 0, 0, false, false)));
		// /weather thunder while raining
		assertTrue(WeatherTakeover.changedByOthers(RAIN_SET, new Observed(0, 12000, 12000, true, true)));
		// /weather rain while raining: the timer jumps up
		assertTrue(WeatherTakeover.changedByOthers(RAIN_SET, new Observed(0, 20000, 20000, true, false)));
		// sleeping through rain
		assertTrue(WeatherTakeover.changedByOthers(RAIN_SET, new Observed(0, 0, 0, false, false)));
	}

	@Test
	void holdsLastAsLongAsTheChange() {
		WeatherHold clear = WeatherTakeover.holdFor(new Observed(90000, 0, 0, false, false), 3, 1);
		assertEquals(WeatherHold.Until.CLEAR_TIMER_ENDS, clear.until());
		assertFalse(WeatherTakeover.ended(clear, new Observed(1000, 1, 1, false, false), 3, 2));
		assertTrue(WeatherTakeover.ended(clear, new Observed(WeatherTakeover.NATURAL_STEP, 1, 1, false, false), 3, 2));

		WeatherHold rain = WeatherTakeover.holdFor(new Observed(0, 18000, 18000, true, true), 3, 1);
		assertEquals(WeatherHold.Until.RAIN_TIMER_ENDS, rain.until());
		assertFalse(WeatherTakeover.ended(rain, new Observed(0, 9000, 9000, true, true), 4, 0));
		assertTrue(WeatherTakeover.ended(rain, new Observed(0, 10, 10, true, true), 4, 0));

		WeatherHold sleep = WeatherTakeover.holdFor(new Observed(0, 0, 0, false, false), 7, 0);
		assertEquals(new WeatherHold(WeatherHold.Until.SLOT_ENDS, 7, 0), sleep);
		assertFalse(WeatherTakeover.ended(sleep, new Observed(0, 50000, 30000, false, false), 7, 0));
		assertTrue(WeatherTakeover.ended(sleep, new Observed(0, 49000, 29000, false, false), 7, 1));
	}

	@Test
	void timersLastUntilThePlanChanges() {
		assertEquals(6000 + WeatherTakeover.MARGIN, WeatherTakeover.duration(6000, 1.0F));
		assertEquals(60 + WeatherTakeover.MARGIN, WeatherTakeover.duration(6000, 100.0F), "fast-forward");
		assertEquals(6000 + WeatherTakeover.MARGIN, WeatherTakeover.duration(6000, 0.0F), "frozen clock: topped up later");
		assertEquals(12000 + WeatherTakeover.MARGIN, WeatherTakeover.duration(6000, 0.5F), "slow summer night");

		assertTrue(WeatherTakeover.timerLow(WeatherState.CLEAR, new Observed(5, 1, 1, false, false)));
		assertFalse(WeatherTakeover.timerLow(WeatherState.CLEAR, new Observed(500, 1, 1, false, false)));
		assertTrue(WeatherTakeover.timerLow(WeatherState.RAIN, new Observed(0, 5, 5, true, false)));
		assertEquals(WeatherState.THUNDER, new Observed(0, 5, 5, true, true).state());
		assertEquals(WeatherState.CLEAR, new Observed(0, 5, 5, false, true).state());
	}
}
