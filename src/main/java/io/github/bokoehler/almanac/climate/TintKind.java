package io.github.bokoehler.almanac.climate;

/**
 * Everything that changes colour with the seasons, and the colours it fades toward.
 *
 * <p>Each stage is a target colour and how far toward it the vanilla colour fades at the stage's peak:
 * <ul>
 *   <li><b>autumn</b>: the peak of autumn colour (birch gold, oak russet, dark oak deep red);</li>
 *   <li><b>dormant</b>: winter, after the colour has gone (brown dead leaves, dull winter grass);</li>
 *   <li><b>fresh</b>: the light green of new spring growth;</li>
 *   <li><b>dry</b> and <b>lush</b>: drier or wetter than the place usually is (straw-coloured grass in a dry
 *       season or a drought, deep green in a wet season);</li>
 *   <li><b>frost</b>: how pale it turns on frosty days.</li>
 * </ul>
 * Tints multiply grey-scale vanilla textures, so the targets are a little brighter than the colours seen.
 */
public enum TintKind {
	//        autumn            dormant           fresh             dry               lush              frost  patches
	GRASS(    0xC2B160, 0.35,   0xA89A62, 0.55,   0x8FD85A, 0.30,   0xCDB36A, 0.50,   0x5FBF45, 0.60,   0.35,  0.6),
	OAK(      0xD2691E, 0.85,   0x8B6B42, 0.75,   0xA8DC5C, 0.35,   0xB4A050, 0.30,   0x4FAF30, 0.25,   0.15,  1.0),
	BIRCH(    0xF2C230, 0.90,   0xA6977A, 0.70,   0xB8E070, 0.35,   0xC8B458, 0.25,   0x6CB848, 0.15,   0.15,  1.0),
	DARK_OAK( 0xB22A1C, 0.85,   0x6B4630, 0.75,   0x8CCB50, 0.30,   0x9A8A40, 0.25,   0x3F9A28, 0.20,   0.15,  1.0),
	SPRUCE(   0x619961, 0.00,   0x4A6E5A, 0.30,   0x8CC870, 0.15,   0x8A9A50, 0.15,   0x4C9A50, 0.10,   0.25,  0.5),
	JUNGLE(   0xA9A23A, 0.30,   0x7C7F40, 0.40,   0x7ED84A, 0.25,   0xA8A048, 0.45,   0x3FBF2A, 0.30,   0.10,  0.8),
	ACACIA(   0xD0A030, 0.60,   0x9A8858, 0.55,   0xA0D060, 0.25,   0xC2A44A, 0.55,   0x5CB838, 0.65,   0.10,  0.8),
	MANGROVE( 0x9AA040, 0.20,   0x708040, 0.25,   0x80D050, 0.15,   0x98A048, 0.20,   0x4AAF30, 0.20,   0.10,  0.6),
	VINE(     0xB0562A, 0.80,   0x7A5A3A, 0.70,   0x9CD458, 0.30,   0xA89A4A, 0.30,   0x4FAF30, 0.25,   0.15,  1.0),
	/** Water is handled on its own: it turns darker and greyer as it nears freezing. */
	WATER(    0x000000, 0.00,   0x000000, 0.00,   0x000000, 0.00,   0x000000, 0.00,   0x000000, 0.00,   0.00,  0.0);

	/** Water fades toward this when it is near freezing. */
	static final int COLD_WATER = 0x2F4F86;
	/** How far cold water fades toward {@link #COLD_WATER}. */
	static final double COLD_WATER_WEIGHT = 0.40;
	/** Frost fades toward this pale blue-grey. */
	static final int FROST = 0xD4E2E4;

	final int autumn;
	final double autumnWeight;
	final int dormant;
	final double dormantWeight;
	final int fresh;
	final double freshWeight;
	final int dry;
	final double dryWeight;
	final int lush;
	final double lushWeight;
	final double frostWeight;
	/** How much neighbouring groves differ in timing, as a share of {@link SeasonalTints#PATCH_SPREAD}. */
	final double patchiness;

	TintKind(int autumn, double autumnWeight, int dormant, double dormantWeight, int fresh, double freshWeight,
			int dry, double dryWeight, int lush, double lushWeight, double frostWeight, double patchiness) {
		this.autumn = autumn;
		this.autumnWeight = autumnWeight;
		this.dormant = dormant;
		this.dormantWeight = dormantWeight;
		this.fresh = fresh;
		this.freshWeight = freshWeight;
		this.dry = dry;
		this.dryWeight = dryWeight;
		this.lush = lush;
		this.lushWeight = lushWeight;
		this.frostWeight = frostWeight;
		this.patchiness = patchiness;
	}
}
