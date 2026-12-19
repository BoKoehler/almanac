package io.github.bokoehler.almanac.world;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.climate.ClimateProfile;
import io.github.bokoehler.almanac.climate.ClimateZone;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Sends the server's biome climate table to a player, so the client works out the same temperatures
 * (and so the same rain and snow) as the server. Sent during configuration when a player joins and
 * again to everyone after {@code /reload}. About 5 KB for vanilla's biomes.
 */
public record BiomeClimatesPayload(Map<ResourceKey<Biome>, ClimateProfile> profiles, Set<ResourceKey<Biome>> thinWater)
		implements CustomPacketPayload {
	public static final Type<BiomeClimatesPayload> TYPE = new Type<>(Almanac.id("biome_climates"));
	private static final int MAX_BIOMES = 65_536;

	private static final StreamCodec<ByteBuf, ClimateZone> ZONE = ByteBufCodecs.VAR_INT.map(
			ordinal -> {
				ClimateZone[] zones = ClimateZone.values();
				if (ordinal < 0 || ordinal >= zones.length) {
					throw new DecoderException("Unknown climate zone number " + ordinal);
				}
				return zones[ordinal];
			},
			ClimateZone::ordinal);

	public static final StreamCodec<ByteBuf, ClimateProfile> PROFILE = StreamCodec.composite(
			ZONE, ClimateProfile::zone,
			ByteBufCodecs.DOUBLE, ClimateProfile::meanTemperature,
			ByteBufCodecs.DOUBLE, ClimateProfile::seasonalAmplitude,
			ByteBufCodecs.DOUBLE, ClimateProfile::diurnalRange,
			ByteBufCodecs.DOUBLE, ClimateProfile::seasonalLag,
			ByteBufCodecs.DOUBLE, ClimateProfile::latitude,
			ByteBufCodecs.DOUBLE, ClimateProfile::moisture,
			ClimateProfile::new);

	public static final StreamCodec<ByteBuf, BiomeClimatesPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.<ByteBuf, ResourceKey<Biome>, ClimateProfile, Map<ResourceKey<Biome>, ClimateProfile>>map(
					HashMap::new, ResourceKey.streamCodec(Registries.BIOME), PROFILE, MAX_BIOMES),
			BiomeClimatesPayload::profiles,
			ByteBufCodecs.<ByteBuf, ResourceKey<Biome>, Set<ResourceKey<Biome>>>collection(
					HashSet::new, ResourceKey.streamCodec(Registries.BIOME), MAX_BIOMES),
			BiomeClimatesPayload::thinWater,
			BiomeClimatesPayload::new);

	public BiomeClimatesPayload {
		profiles = Map.copyOf(profiles);
		thinWater = Set.copyOf(thinWater);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
