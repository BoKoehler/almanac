package io.github.bokoehler.almanac.climate;

/**
 * The wind at one moment.
 *
 * @param fromDegrees where the wind blows from, in degrees clockwise from north (Minecraft's north is
 *                    -Z, east is +X), as weather reports give it
 * @param strength    0 for calm to 1 for a gale
 */
public record Wind(double fromDegrees, double strength) {
	private static final String[] COMPASS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

	public Wind {
		fromDegrees = YearCycle.wrap(fromDegrees / 360.0) * 360.0;
		strength = Double.isNaN(strength) ? 0.0 : Math.clamp(strength, 0.0, 1.0);
	}

	/** The nearest of the eight compass points the wind blows from: "n", "ne", ... "nw". */
	public String compassPoint() {
		return COMPASS[(int) Math.floor(fromDegrees / 45.0 + 0.5) % COMPASS.length];
	}

	/** A word for the strength: calm, light, breezy, strong or gale. */
	public Force force() {
		if (strength < 0.15) {
			return Force.CALM;
		} else if (strength < 0.35) {
			return Force.LIGHT;
		} else if (strength < 0.55) {
			return Force.BREEZY;
		} else if (strength < 0.75) {
			return Force.STRONG;
		}
		return Force.GALE;
	}

	/** East-west part of the direction the air moves (+1 towards +X), scaled by strength. */
	public double flowX() {
		return -StrictMath.sin(Math.toRadians(fromDegrees)) * strength;
	}

	/** North-south part of the direction the air moves (+1 towards +Z, south), scaled by strength. */
	public double flowZ() {
		return StrictMath.cos(Math.toRadians(fromDegrees)) * strength;
	}

	public enum Force {
		CALM, LIGHT, BREEZY, STRONG, GALE;

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}
}
