package io.github.bokoehler.almanac.climate;

/**
 * Seasonal colours for grass, leaves and water, worked out from the climate.
 *
 * <p>Nothing here follows the calendar directly: every colour comes from the same temperature and rain
 * curves as the weather, so each climate changes at its own pace. Taiga turns in early autumn and
 * forests in mid to late autumn; jungles never turn but brown a little in their dry season; savanna grass
 * greens up in the wet season; a warm-autumn year keeps its leaves longer and a drought yellows the grass.
 *
 * <p>Leaves go through four stages: summer green, autumn colour, winter dormancy (brown leaves, dull
 * grass) and the light green of spring. Which stage a place is in depends on where today's temperature
 * sits in its own yearly range, and on whether it is warming or cooling, so the same temperature looks
 * different in spring and autumn. Neighbouring groves differ a little in timing ({@link TintPatches}).
 */
public final class SeasonalTints {
	/** How strong the colours are by default: 1 as designed, 0 vanilla. */
	public static final double DEFAULT_STRENGTH = 1.0;
	/** The strongest setting. */
	public static final double MAX_STRENGTH = 1.5;
	/** How many timing variations each tint has: neighbouring groves pick one by {@link TintPatches}. */
	public static final int PATCH_STEPS = 8;
	/** How far apart in timing the earliest and latest groves are, as a share of the yearly range. */
	static final double PATCH_SPREAD = 0.12;

	/** Half-width of the blend between the cooling and warming halves of the year, as a fraction of the year. */
	private static final double TURN_BLEND = 0.04;
	/** How long the ground remembers rain: wetness averages this many samples, {@link #WETNESS_STEP} apart. */
	private static final int WETNESS_SAMPLES = 4;
	private static final double WETNESS_STEP = 0.015;

	private SeasonalTints() {
	}

	/**
	 * Everything a place's colours depend on today. Cheap enough to call once per biome per day.
	 *
	 * @param yearFraction the calendar's year fraction; use midday so colours change once a day
	 */
	public static TintSeason season(ClimateProfile profile, YearVariation variation, long year, double yearFraction) {
		double local = ClimateModel.localYearFraction(profile, yearFraction);
		double temperature = ClimateModel.dailyMean(profile, variation, year, yearFraction);
		double amplitude = profile.seasonalAmplitude();
		double coldest = profile.meanTemperature() - amplitude;

		double warmth = amplitude < 0.5 ? 1.0 : Math.clamp((temperature - coldest) / (2.0 * amplitude), 0.0, 1.0);

		// 0 at the warmest point, 0.5 at the coldest: sin() is positive while cooling and negative while warming.
		double sinceWarmest = YearCycle.wrap(local - SeasonalCurve.warmestPoint(profile.seasonalLag()));
		double cooling = Math.clamp(0.5 + 0.5 * StrictMath.sin(YearCycle.TAU * sinceWarmest)
				/ StrictMath.sin(YearCycle.TAU * TURN_BLEND), 0.0, 1.0);

		double deciduous = 1.0 - smoothstep(4.0, 14.0, coldest);

		PrecipitationRegime regime = profile.zone().precipitation();
		double wet = 0.0;
		for (int i = 0; i < WETNESS_SAMPLES; i++) {
			double past = YearCycle.wrap(local - i * WETNESS_STEP);
			wet += regime.factor(past) * variation.moistureFactor(year, past);
		}
		wet /= WETNESS_SAMPLES;
		double wetness = Math.clamp(log2(Math.max(wet, 1.0e-4) / regime.typicalFactor()) / 2.0, -1.0, 1.0);

		double daylight = Daylight.dayLength(profile.latitude(), yearFraction);
		double night = temperature + DiurnalCycle.offset(DiurnalCycle.COLDEST, profile.diurnalRange(), 0.0, daylight);
		double frost = Math.clamp(-night / 10.0, 0.0, 1.0);

		return new TintSeason(temperature, warmth, cooling, deciduous, wetness, frost);
	}

	/**
	 * The change to apply to a vanilla tint today.
	 *
	 * @param patch    this spot's timing, from {@link TintPatches#at}: -1 to 1
	 * @param strength 0 leaves vanilla colours, 1 as designed, up to {@link #MAX_STRENGTH}
	 */
	public static TintTransform transform(TintKind kind, TintSeason season, double patch, double strength) {
		double s = Math.clamp(Double.isNaN(strength) ? 0.0 : strength, 0.0, MAX_STRENGTH);
		if (s == 0.0) {
			return TintTransform.IDENTITY;
		}
		if (kind == TintKind.WATER) {
			double cold = smoothstep(8.0, -2.0, season.temperature());
			return TintTransform.IDENTITY.toward(TintKind.COLD_WATER, cold * TintKind.COLD_WATER_WEIGHT * s);
		}

		// Higher warmth means later in autumn and earlier in spring, so patches with a high value turn late.
		double warmth = Math.clamp(season.warmth() + patch * PATCH_SPREAD * 0.5 * kind.patchiness, 0.0, 1.0);

		// Cooling half: summer green, then autumn colour, then brown.
		double colouring = smoothstep(0.88, 0.62, warmth);
		double browning = smoothstep(0.40, 0.18, warmth);
		int coolTarget = browning > 0.0 ? mixColor(kind.autumn, kind.dormant, browning) : kind.autumn;
		double coolWeight = browning > 0.0 ? lerp(kind.autumnWeight, kind.dormantWeight, browning) : kind.autumnWeight * colouring;

		// Warming half: brown, then fresh spring green, then summer green.
		double leafOut = smoothstep(0.18, 0.42, warmth);
		double maturing = smoothstep(0.50, 0.75, warmth);
		int warmTarget = leafOut < 1.0 ? mixColor(kind.dormant, kind.fresh, leafOut) : kind.fresh;
		double warmWeight = leafOut < 1.0 ? lerp(kind.dormantWeight, kind.freshWeight, leafOut) : kind.freshWeight * (1.0 - maturing);

		double seasonal = season.deciduous() * s;
		TintTransform cool = TintTransform.IDENTITY.toward(coolTarget, coolWeight * seasonal);
		TintTransform warm = TintTransform.IDENTITY.toward(warmTarget, warmWeight * seasonal);
		TintTransform result = TintTransform.mix(warm, cool, season.cooling());

		// Dormant plants don't green up after rain.
		double dormancy = lerp(1.0 - leafOut, browning, season.cooling()) * season.deciduous();
		double active = 1.0 - dormancy;
		if (season.wetness() > 0.0) {
			result = result.toward(kind.lush, season.wetness() * kind.lushWeight * active * s);
		} else {
			result = result.toward(kind.dry, -season.wetness() * kind.dryWeight * active * s);
		}
		return result.toward(TintKind.FROST, season.frost() * kind.frostWeight * s);
	}

	/** The transforms for every timing variation, indexed as {@link #patchIndex} returns. */
	public static TintTransform[] transforms(TintKind kind, TintSeason season, double strength) {
		TintTransform[] result = new TintTransform[PATCH_STEPS];
		for (int i = 0; i < PATCH_STEPS; i++) {
			result[i] = transform(kind, season, patchValue(i), strength);
		}
		return result;
	}

	/** Which of the {@link #PATCH_STEPS} variations a {@link TintPatches} value uses. */
	public static int patchIndex(double patch) {
		return Math.clamp(Math.round((patch + 1.0) * 0.5 * (PATCH_STEPS - 1)), 0, PATCH_STEPS - 1);
	}

	/** The {@link TintPatches} value a variation stands for. */
	static double patchValue(int index) {
		return index * 2.0 / (PATCH_STEPS - 1) - 1.0;
	}

	/** 0 at {@code from}, 1 at {@code to}, eased; works with {@code from > to} too. */
	static double smoothstep(double from, double to, double value) {
		double t = Math.clamp((value - from) / (to - from), 0.0, 1.0);
		return smooth(t);
	}

	static double smooth(double t) {
		return t * t * (3.0 - 2.0 * t);
	}

	static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static double log2(double value) {
		return StrictMath.log(value) / StrictMath.log(2.0);
	}

	private static int mixColor(int from, int to, double t) {
		int r = (int) Math.round(lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, t));
		int g = (int) Math.round(lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, t));
		int b = (int) Math.round(lerp(from & 0xFF, to & 0xFF, t));
		return r << 16 | g << 8 | b;
	}
}
