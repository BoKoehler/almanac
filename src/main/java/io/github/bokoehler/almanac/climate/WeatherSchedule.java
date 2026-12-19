package io.github.bokoehler.almanac.climate;

/**
 * Almanac's weather plan: whether it is clear, raining or thundering in each quarter of every day, and
 * the wind. A pure function of the climate seed, the day and the time of year, so the server, a client
 * and a chunk catching up all get the same answer, and forecasts are simply the plan for later days.
 *
 * <p>Vanilla has one weather state per dimension (see the design's review decision #2), so the plan
 * follows one temperate reference climate: rain a little more often in autumn, thunderstorms mostly on
 * summer afternoons, and the year's personality (a wet spring, a drought) on top. Each biome then
 * decides for itself whether that rain falls as rain, snow or not at all.
 *
 * <h2>How rain spells are made</h2>
 * Like classic weather generators (Richardson's WGEN), wet and dry spells come from a two-state Markov
 * chain: once it rains, it keeps raining for {@value #MEAN_RAIN_SPELL} slots (15 hours) on average, and
 * the chance of rain starting is set so the long-run share of rainy slots equals the rain chance.
 * The chain's random numbers come from hashing the slot number, and each lookup replays the 24 slots
 * before it, which forgets the starting state almost surely, so any slot can be worked out on its own
 * in under a microsecond.
 */
public record WeatherSchedule(YearVariation variation, double rainFrequency) {
	/** Morning (06:00-12:00), afternoon, evening and night: each 6,000 clock ticks. */
	public static final int SLOTS_PER_DAY = 4;
	public static final long TICKS_PER_SLOT = 24_000L / SLOTS_PER_DAY;

	/**
	 * Share of rainy slots in an ordinary year, before the season. Vanilla rains about 16% of the time
	 * (an average of 18,000 ticks of rain after 96,000 clear).
	 */
	public static final double BASE_RAIN_CHANCE = 0.18;
	public static final double MAX_RAIN_CHANCE = 0.85;
	public static final double MIN_RAIN_FREQUENCY = 0.0;
	public static final double MAX_RAIN_FREQUENCY = 3.0;

	/** Average length of a rain spell, in slots. Vanilla's rain lasts 12,000 to 24,000 ticks (2 to 4 slots). */
	public static final double MEAN_RAIN_SPELL = 2.5;
	static final int LOOKBACK = 24;

	/** Share of rainy slots that thunder in mid summer and mid winter, before the time of day. */
	private static final double THUNDER_SUMMER = 0.30;
	private static final double THUNDER_WINTER = 0.02;
	/** Thunderstorms build up in the afternoon heat and fade at night. Averages 1. */
	private static final double[] THUNDER_BY_SLOT = {0.8, 1.6, 1.0, 0.6};

	/** Most air in the temperate reference climate comes from the west. */
	private static final double WESTERLY_BIAS = 0.35;

	private static final long SALT_START = 0x5241494E_53544152L; // "RAINSTAR"
	private static final long SALT_RAIN = 0x5241494E_4348414EL; // "RAINCHAN"
	private static final long SALT_THUNDER = 0x5448554E_44455221L; // "THUNDER!"
	private static final long SALT_WIND_X = 0x57494E44_5F5F5F58L; // "WIND___X"
	private static final long SALT_WIND_Z = 0x57494E44_5F5F5F5AL; // "WIND___Z"
	private static final long SALT_WIND_FORCE = 0x57494E44_464F5243L; // "WINDFORC"

	public WeatherSchedule {
		if (variation == null) {
			throw new IllegalArgumentException("variation must not be null");
		}
		rainFrequency = Double.isNaN(rainFrequency) ? 1.0 : Math.clamp(rainFrequency, MIN_RAIN_FREQUENCY, MAX_RAIN_FREQUENCY);
	}

	public long climateSeed() {
		return variation.climateSeed();
	}

	/** The slot (0 morning to 3 night) at a moment of the day, counted from sunrise. */
	public static int slot(double dayFraction) {
		return Math.clamp((int) Math.floor(YearCycle.wrap(dayFraction) * SLOTS_PER_DAY), 0, SLOTS_PER_DAY - 1);
	}

	/** The middle of a slot, as a fraction of the day from sunrise. */
	public static double slotMiddle(int slot) {
		return (slot + 0.5) / SLOTS_PER_DAY;
	}

	/**
	 * The planned weather of one slot.
	 *
	 * @param weatherDay   Almanac's count of days that have passed (it never jumps when the date is set)
	 * @param slot         0 morning, 1 afternoon, 2 evening, 3 night
	 * @param year         1-based calendar year of that slot
	 * @param yearFraction how far through the year that slot is
	 */
	public WeatherState state(long weatherDay, int slot, long year, double yearFraction) {
		return state(weatherDay, slot, rainChance(year, yearFraction), thunderShare(yearFraction, slot));
	}

	/** The same as {@link #state(long, int, long, double)} with the chances already worked out. */
	public WeatherState state(long weatherDay, int slot, double rainChance, double thunderShare) {
		long target = weatherDay * SLOTS_PER_DAY + Math.clamp(slot, 0, SLOTS_PER_DAY - 1);
		double p = Double.isNaN(rainChance) ? 0.0 : Math.clamp(rainChance, 0.0, MAX_RAIN_CHANCE);
		if (p <= 0.0) {
			return WeatherState.CLEAR;
		}

		// A spell must be long enough that the dry spells between them last at least one slot.
		double spell = Math.max(MEAN_RAIN_SPELL, p / (1.0 - p));
		double stayWet = 1.0 - 1.0 / spell;
		double turnWet = p / (spell * (1.0 - p));
		long seed = climateSeed();

		long start = target - LOOKBACK;
		boolean wet = unit(seed, SALT_START, start) < p;
		for (long s = start + 1; s <= target; s++) {
			wet = unit(seed, SALT_RAIN, s) < (wet ? stayWet : turnWet);
		}
		if (!wet) {
			return WeatherState.CLEAR;
		}
		return unit(seed, SALT_THUNDER, target) < thunderShare ? WeatherState.THUNDER : WeatherState.RAIN;
	}

	/**
	 * The long-run share of rainy slots at this time of year: the base chance, the reference climate's
	 * rainy season, the year's personality and the configured rain frequency.
	 */
	public double rainChance(long year, double yearFraction) {
		double chance = BASE_RAIN_CHANCE * rainFrequency
				* PrecipitationRegime.TEMPERATE.factor(yearFraction)
				* variation.moistureFactor(year, yearFraction);
		return Math.clamp(chance, 0.0, MAX_RAIN_CHANCE);
	}

	/** The share of rainy slots that are thunderstorms at this time of year and of day. */
	public static double thunderShare(double yearFraction, int slot) {
		double summer = summerness(yearFraction);
		double share = THUNDER_WINTER + (THUNDER_SUMMER - THUNDER_WINTER) * (summer + 1.0) / 2.0;
		return share * THUNDER_BY_SLOT[Math.clamp(slot, 0, SLOTS_PER_DAY - 1)];
	}

	/**
	 * The wind at a moment: a direction that wanders over a couple of days around a westerly, and a
	 * strength that changes over hours, stronger in winter and in storms.
	 *
	 * @param dayFraction how far through the day from sunrise
	 * @param state       the weather at that moment, which adds storm winds
	 */
	public Wind wind(long weatherDay, double dayFraction, double yearFraction, WeatherState state) {
		long seed = climateSeed();
		double slots = (weatherDay + YearCycle.wrap(dayFraction)) * SLOTS_PER_DAY;
		double towardsEast = 2.0 * valueNoise(seed, SALT_WIND_X, slots / 8.0) - 1.0 + WESTERLY_BIAS;
		double towardsSouth = 2.0 * valueNoise(seed, SALT_WIND_Z, slots / 8.0) - 1.0;
		// Compass bearing of where the air goes (north is -Z), then turned round to where it comes from.
		double towards = Math.toDegrees(StrictMath.atan2(towardsEast, -towardsSouth));
		double from = towards + 180.0;

		double strength = 0.12 + 0.43 * valueNoise(seed, SALT_WIND_FORCE, slots / 3.0)
				+ 0.12 * Math.max(0.0, -summerness(yearFraction))
				+ switch (state) {
					case CLEAR -> 0.0;
					case RAIN -> 0.15;
					case THUNDER -> 0.35;
				};
		return new Wind(from, strength);
	}

	/** +1 in the warmest week of the reference climate, -1 in the coldest. */
	private static double summerness(double yearFraction) {
		return SeasonalCurve.anomaly(yearFraction, 1.0, ClimateZone.TEMPERATE.seasonalLag());
	}

	private static double unit(long seed, long salt, long index) {
		return ClimateHash.unit(ClimateHash.hash(seed, salt, index));
	}

	/** Random values at whole numbers, joined by a smooth curve. From 0 to 1. */
	private static double valueNoise(long seed, long salt, double x) {
		double floor = StrictMath.floor(x);
		long index = (long) floor;
		double t = x - floor;
		double smooth = t * t * (3.0 - 2.0 * t);
		double a = unit(seed, salt, index);
		double b = unit(seed, salt, index + 1);
		return a + (b - a) * smooth;
	}
}
