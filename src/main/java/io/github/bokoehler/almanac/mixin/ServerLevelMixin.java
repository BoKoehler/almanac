package io.github.bokoehler.almanac.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.bokoehler.almanac.world.SeasonalPrecipitation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * In the random precipitation tick: cauldrons fill with what Almanac says falls, and vanilla's own snow
 * layers and ice form only where Almanac agrees it is cold (Almanac's snow system replaces them later).
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@WrapOperation(
			method = "tickPrecipitation",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean almanac$freezeOnlyWhenCold(Biome biome, LevelReader level, BlockPos pos, Operation<Boolean> original) {
		return original.call(biome, level, pos) && SeasonalPrecipitation.coldEnough((ServerLevel) (Object) this, biome, pos);
	}

	@WrapOperation(
			method = "tickPrecipitation",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean almanac$snowOnlyWhenCold(Biome biome, LevelReader level, BlockPos pos, Operation<Boolean> original) {
		return original.call(biome, level, pos) && SeasonalPrecipitation.coldEnough((ServerLevel) (Object) this, biome, pos);
	}

	@WrapOperation(
			method = "tickPrecipitation",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation almanac$seasonalPrecipitation(Biome biome, BlockPos pos, int seaLevel, Operation<Biome.Precipitation> original) {
		return SeasonalPrecipitation.adjust((ServerLevel) (Object) this, biome, pos, original.call(biome, pos, seaLevel));
	}
}
