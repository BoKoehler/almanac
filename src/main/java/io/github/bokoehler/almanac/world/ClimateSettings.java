package io.github.bokoehler.almanac.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bokoehler.almanac.climate.YearVariation;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The world-wide inputs of the climate engine that clients need too: the climate seed (derived one-way
 * from the world seed) and how strongly years differ. Worked out again every time the server starts.
 */
public record ClimateSettings(long climateSeed, double variationStrength) {
	public static final Codec<ClimateSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("climate_seed").forGetter(ClimateSettings::climateSeed),
			Codec.DOUBLE.fieldOf("variation_strength").forGetter(ClimateSettings::variationStrength)
	).apply(i, ClimateSettings::new));

	public static final StreamCodec<ByteBuf, ClimateSettings> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.LONG, ClimateSettings::climateSeed,
			ByteBufCodecs.DOUBLE, ClimateSettings::variationStrength,
			ClimateSettings::new);

	/** Before the server's settings have reached a client: every year the same. */
	public static final ClimateSettings NONE = new ClimateSettings(0L, 0.0);

	public YearVariation variation() {
		return new YearVariation(climateSeed, variationStrength);
	}
}
