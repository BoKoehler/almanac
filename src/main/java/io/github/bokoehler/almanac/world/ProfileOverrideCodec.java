package io.github.bokoehler.almanac.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.github.bokoehler.almanac.climate.ProfileOverride;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * The JSON format of a biome profile. Every field is optional. A value that is present but wrong (an
 * unknown zone, a number out of range) makes the whole file fail with a clear message in the log, and
 * the biome falls back to its auto-classified profile.
 *
 * <pre>{@code
 * {
 *   "zone": "temperate",          // temperate, boreal, polar, arid, tropical, monsoon, highland, oceanic
 *   "mean_temperature": 13.0,     // °C, yearly mean at or below y=80 (-60 to 60)
 *   "seasonal_amplitude": 13.0,   // ±°C between the warmest and coldest weeks (0 to 40)
 *   "diurnal_range": 9.0,         // °C between the warmest and coldest hour of a clear day (0 to 40)
 *   "seasonal_lag": 0.08,         // fraction of a year the warmest weeks trail the solstice (0 to 0.25)
 *   "latitude": 45.0,             // degrees, sets day length (-90 to 90)
 *   "moisture": 0.4               // yearly wetness on vanilla's downfall scale (0 to 2)
 * }
 * }</pre>
 */
public final class ProfileOverrideCodec {
	public static final Codec<ClimateZone> ZONE = Codec.STRING.comapFlatMap(ProfileOverrideCodec::parseZone, ClimateZone::id);

	public static final Codec<ProfileOverride> CODEC = RecordCodecBuilder.create(i -> i.group(
			ZONE.optionalFieldOf("zone").forGetter(ProfileOverride::zone),
			Codec.doubleRange(-60.0, 60.0).optionalFieldOf("mean_temperature").forGetter(ProfileOverride::meanTemperature),
			Codec.doubleRange(0.0, 40.0).optionalFieldOf("seasonal_amplitude").forGetter(ProfileOverride::seasonalAmplitude),
			Codec.doubleRange(0.0, 40.0).optionalFieldOf("diurnal_range").forGetter(ProfileOverride::diurnalRange),
			Codec.doubleRange(0.0, 0.25).optionalFieldOf("seasonal_lag").forGetter(ProfileOverride::seasonalLag),
			Codec.doubleRange(-90.0, 90.0).optionalFieldOf("latitude").forGetter(ProfileOverride::latitude),
			Codec.doubleRange(0.0, 2.0).optionalFieldOf("moisture").forGetter(ProfileOverride::moisture)
	).apply(i, ProfileOverride::new));

	private ProfileOverrideCodec() {
	}

	private static DataResult<ClimateZone> parseZone(String id) {
		for (ClimateZone zone : ClimateZone.values()) {
			if (zone.id().equals(id)) {
				return DataResult.success(zone);
			}
		}
		String known = Arrays.stream(ClimateZone.values()).map(ClimateZone::id).collect(Collectors.joining(", "));
		return DataResult.error(() -> "Unknown climate zone '" + id + "'; expected one of: " + known);
	}
}
