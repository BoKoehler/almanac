package io.github.bokoehler.almanac.climate;

/**
 * A change applied to a vanilla tint colour: each channel becomes {@code channel * scale + offset}.
 *
 * <p>Fading a colour toward a target ({@link #toward}) is a transform of this shape, and so is any chain
 * of fades, so a whole season's worth of changes (autumn colour, then dry-season straw, then frost) costs
 * one multiply and one add per channel when a block is tinted. Grass needs that: its vanilla colour
 * changes block by block in swamps and dark forests, so the season is applied on top of whatever colour
 * vanilla picked.
 *
 * @param scale how much of the vanilla colour is kept, 0 to 1
 * @param red   added to the red channel, 0 to 255
 * @param green added to the green channel, 0 to 255
 * @param blue  added to the blue channel, 0 to 255
 */
public record TintTransform(float scale, float red, float green, float blue) {
	/** Leaves the colour as vanilla picked it. */
	public static final TintTransform IDENTITY = new TintTransform(1.0F, 0.0F, 0.0F, 0.0F);

	/** This transform, then a fade toward {@code rgb} by {@code weight} (0 changes nothing, 1 gives {@code rgb}). */
	public TintTransform toward(int rgb, double weight) {
		float w = (float) Math.clamp(weight, 0.0, 1.0);
		if (w == 0.0F) {
			return this;
		}
		float keep = 1.0F - w;
		return new TintTransform(scale * keep,
				red * keep + ((rgb >> 16) & 0xFF) * w,
				green * keep + ((rgb >> 8) & 0xFF) * w,
				blue * keep + (rgb & 0xFF) * w);
	}

	/** A transform part way between {@code from} (t = 0) and {@code to} (t = 1). */
	public static TintTransform mix(TintTransform from, TintTransform to, double t) {
		float w = (float) Math.clamp(t, 0.0, 1.0);
		if (w == 0.0F) {
			return from;
		}
		if (w == 1.0F) {
			return to;
		}
		float keep = 1.0F - w;
		return new TintTransform(from.scale * keep + to.scale * w,
				from.red * keep + to.red * w,
				from.green * keep + to.green * w,
				from.blue * keep + to.blue * w);
	}

	/** Applies the transform to an RGB or ARGB colour. Alpha is set to opaque, as vanilla's tints are. */
	public int apply(int rgb) {
		int r = channel(((rgb >> 16) & 0xFF) * scale + red);
		int g = channel(((rgb >> 8) & 0xFF) * scale + green);
		int b = channel((rgb & 0xFF) * scale + blue);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/**
	 * The most any channel of any colour can differ between this transform and {@code other}, in 0–255
	 * steps. Used to decide whether a new day's colours are different enough to redraw the world for.
	 */
	public double maxDifference(TintTransform other) {
		// The difference is linear in the channel value, so the worst case is a channel at 0 or at 255.
		double scaleDelta = (scale - other.scale) * 255.0;
		return Math.max(Math.max(
				channelDifference(red - other.red, scaleDelta),
				channelDifference(green - other.green, scaleDelta)),
				channelDifference(blue - other.blue, scaleDelta));
	}

	private static double channelDifference(double offsetDelta, double scaleDelta) {
		return Math.max(Math.abs(offsetDelta), Math.abs(offsetDelta + scaleDelta));
	}

	private static int channel(float value) {
		return Math.clamp(Math.round(value), 0, 255);
	}
}
