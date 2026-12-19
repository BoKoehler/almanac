package io.github.bokoehler.almanac.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bokoehler.almanac.climate.YearVariation;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The world-wide inputs of the climate engine that clients need too. Worked out again every time the
 * server starts.
 *
 * @param climateSeed           derived one-way from the world seed
 * @param variationStrength     how strongly years differ
 * @param seasonalPrecipitation whether rain or snow follows Almanac's temperature
 *                              ({@link io.github.bokoehler.almanac.config.Feature#SEASONAL_PRECIPITATION}),
 *                              so a client draws what the server decides
 */
public record ClimateSettings(long climateSeed, double variationStrength, boolean seasonalPrecipitation) {
	public static final Codec<ClimateSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("climate_seed").forGetter(ClimateSettings::climateSeed),
			Codec.DOUBLE.fieldOf("variation_strength").forGetter(ClimateSettings::variationStrength),
			Codec.BOOL.optionalFieldOf("seasonal_precipitation", false).forGetter(ClimateSettings::seasonalPrecipitation)
	).apply(i, ClimateSettings::new));

	public static final StreamCodec<ByteBuf, ClimateSettings> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.LONG, ClimateSettings::climateSeed,
			ByteBufCodecs.DOUBLE, ClimateSettings::variationStrength,
			ByteBufCodecs.BOOL, ClimateSettings::seasonalPrecipitation,
			ClimateSettings::new);

	/**
	 * Before the server's settings have reached a client (or on a server without Almanac): every year the
	 * same, and vanilla's rain and snow.
	 */
	public static final ClimateSettings NONE = new ClimateSettings(0L, 0.0, false);

	public YearVariation variation() {
		return new YearVariation(climateSeed, variationStrength);
	}
}
