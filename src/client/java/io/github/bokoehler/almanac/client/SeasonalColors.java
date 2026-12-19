package io.github.bokoehler.almanac.client;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.AlmanacCalendar;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.climate.TintKind;
import io.github.bokoehler.almanac.config.AlmanacConfig;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.world.BiomeClimateTable;
import io.github.bokoehler.almanac.world.BiomeClimates;
import io.github.bokoehler.almanac.world.ClimateSettings;
import io.github.bokoehler.almanac.world.WorldClimate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorResolverRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Seasonal grass, leaf and water colours.
 *
 * <p>Every vanilla block that takes a grass, foliage or water tint gets a tint source of the same shape
 * as vanilla's, but reading one of Almanac's colour resolvers (one per {@link TintKind}, so oak, birch and
 * dark oak can turn different colours in the same biome). Each resolver asks vanilla for the colour first
 * and then applies today's {@link SeasonalPalette}, so swamp and dark-forest grass keep their vanilla
 * patterns. The resolvers go through the client's normal biome blending and tint caches. They are
 * ordinary registered {@link ColorResolver}s, which Sodium also supports (still to check once Sodium has
 * a 26.3 build).
 *
 * <p>The palette is rebuilt when the date changes but only swapped in once the colours have moved by
 * {@link #REDRAW_THRESHOLD} or more, so the world is redrawn at most about once a day, usually less.
 * Redrawing marks loaded chunk columns for rebuilding a few at a time, nearest first, over about two
 * seconds, instead of all at once.
 */
public final class SeasonalColors {
	/** How far colours must move, in 0–255 steps, before the world is redrawn with them. */
	static final double REDRAW_THRESHOLD = 4.0;
	/** A redraw is spread over this many client ticks. */
	static final int REDRAW_TICKS = 40;
	/** But always at least this many chunk columns per tick. */
	static final int MIN_COLUMNS_PER_TICK = 8;

	private static final int VANILLA_FOLIAGE = -12012264;
	private static final int VANILLA_BIRCH = -8345771;
	private static final int VANILLA_SPRUCE = -10380959;

	private static final Map<TintKind, ColorResolver> RESOLVERS = new EnumMap<>(TintKind.class);

	private static volatile SeasonalPalette palette = SeasonalPalette.VANILLA;
	private static @Nullable Key appliedFor;
	private static @Nullable Key builtFor;
	private static long redraws;

	private static final List<long[]> pending = new ArrayList<>();
	private static int pendingIndex;
	private static int columnsPerTick;

	private SeasonalColors() {
	}

	static void register() {
		for (TintKind kind : TintKind.values()) {
			ColorResolver resolver = (biome, x, z) -> palette.apply(kind, biome, x, z, vanillaColor(kind, biome, x, z));
			RESOLVERS.put(kind, resolver);
			ColorResolverRegistry.register(resolver);
		}

		ColorResolver grass = resolver(TintKind.GRASS);
		BlockColorRegistry.register(List.of(grassBlock(grass)), Blocks.GRASS_BLOCK);
		BlockColorRegistry.register(List.of(grass(grass)), Blocks.FERN, Blocks.SHORT_GRASS, Blocks.POTTED_FERN, Blocks.BUSH);
		BlockColorRegistry.register(List.of(doubleTallGrass(grass)), Blocks.LARGE_FERN, Blocks.TALL_GRASS);
		BlockColorRegistry.register(List.of(BlockTintSources.constant(-1), grass(grass)), Blocks.PINK_PETALS, Blocks.WILDFLOWERS);
		BlockColorRegistry.register(List.of(sugarCane(grass)), Blocks.SUGAR_CANE);

		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.OAK), VANILLA_FOLIAGE)), Blocks.OAK_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.BIRCH), VANILLA_BIRCH)), Blocks.BIRCH_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.SPRUCE), VANILLA_SPRUCE)), Blocks.SPRUCE_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.DARK_OAK), VANILLA_FOLIAGE)), Blocks.DARK_OAK_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.JUNGLE), VANILLA_FOLIAGE)), Blocks.JUNGLE_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.ACACIA), VANILLA_FOLIAGE)), Blocks.ACACIA_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.MANGROVE), VANILLA_FOLIAGE)), Blocks.MANGROVE_LEAVES);
		BlockColorRegistry.register(List.of(foliage(resolver(TintKind.VINE), VANILLA_FOLIAGE)), Blocks.VINE);

		ColorResolver water = resolver(TintKind.WATER);
		BlockColorRegistry.register(List.of(water(water)), Blocks.WATER_CAULDRON);
		BlockColorRegistry.register(List.of(waterParticles(water)), Blocks.WATER, Blocks.BUBBLE_COLUMN);
		// The same textures as vanilla's water model, with the seasonal tint.
		FluidRenderingRegistry.register(Fluids.WATER, Fluids.FLOWING_WATER, new FluidModel.Unbaked(
				new Material(Identifier.withDefaultNamespace("block/water_still")),
				new Material(Identifier.withDefaultNamespace("block/water_flow")),
				new Material(Identifier.withDefaultNamespace("block/water_overlay")),
				water(water)));

		ClientTickEvents.END_CLIENT_TICK.register(SeasonalColors::tick);
	}

	/** Almanac's colour resolver for one kind of tint. Public for tests and for mods that tint their own blocks. */
	public static ColorResolver resolver(TintKind kind) {
		return RESOLVERS.get(kind);
	}

	/** The palette in use. */
	static SeasonalPalette palette() {
		return palette;
	}

	/** The day the colours in use are for, or {@code null} while they are vanilla's. For tests. */
	public static @Nullable CalendarDate paletteDate() {
		return palette.date();
	}

	/** How many times the world has been redrawn with new colours. For tests. */
	public static long redraws() {
		return redraws;
	}

	/** Whether a redraw is still marking chunks. For tests. */
	public static boolean redrawing() {
		return pendingIndex < pending.size();
	}

	private static int vanillaColor(TintKind kind, Biome biome, double x, double z) {
		return switch (kind) {
			case GRASS -> biome.getGrassColor(x, z);
			case BIRCH -> VANILLA_BIRCH;
			case SPRUCE -> VANILLA_SPRUCE;
			case WATER -> biome.getWaterColor();
			default -> biome.getFoliageColor();
		};
	}

	/** What the palette depends on: when any of it changes the palette is rebuilt. */
	private record Key(ClientLevel level, @Nullable BiomeClimateTable table, CalendarDate date, ClimateSettings settings,
			boolean enabled, double strength) {
	}

	private static void tick(Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		if (level == null) {
			if (!palette.isVanilla()) {
				palette = SeasonalPalette.VANILLA;
			}
			appliedFor = null;
			builtFor = null;
			pending.clear();
			pendingIndex = 0;
			return;
		}
		AlmanacConfig config = Almanac.config();
		Key key = new Key(level, BiomeClimates.clientTable(), AlmanacCalendar.today(level), WorldClimate.settings(level),
				config.isEnabled(Feature.SEASONAL_COLORS), config.visuals().colorStrength());
		if (!key.equals(builtFor)) {
			builtFor = key;
			refresh(minecraft, level, key);
		}
		redrawSome(minecraft, level);
	}

	private static void refresh(Minecraft minecraft, ClientLevel level, Key key) {
		// Without the server's climate table this is a server without Almanac: keep vanilla colours.
		boolean active = key.enabled() && key.table() != null && key.strength() > 0.0;
		SeasonalPalette next = active
				? SeasonalPalette.build(level, key.date(), key.settings().variation(), key.settings().climateSeed(), key.strength())
				: SeasonalPalette.VANILLA;
		SeasonalPalette current = palette;
		boolean sameWorld = appliedFor != null && appliedFor.level() == level;
		if (sameWorld && next.isVanilla() == current.isVanilla() && next.maxDifference(current) < REDRAW_THRESHOLD) {
			return;
		}
		palette = next;
		appliedFor = key;
		level.clearTintCaches();
		scheduleRedraw(minecraft, level);
		redraws++;
	}

	/** Queues every chunk column in render distance, nearest the camera first. */
	private static void scheduleRedraw(Minecraft minecraft, ClientLevel level) {
		pending.clear();
		pendingIndex = 0;
		Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		int centerX = SectionPos.blockToSectionCoord(camera.x);
		int centerZ = SectionPos.blockToSectionCoord(camera.z);
		int radius = minecraft.options.getEffectiveRenderDistance() + 1;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				pending.add(new long[] {centerX + dx, centerZ + dz, (long) dx * dx + (long) dz * dz});
			}
		}
		pending.sort(Comparator.comparingLong(column -> column[2]));
		columnsPerTick = Math.max(MIN_COLUMNS_PER_TICK, (pending.size() + REDRAW_TICKS - 1) / REDRAW_TICKS);
	}

	private static void redrawSome(Minecraft minecraft, ClientLevel level) {
		int marked = 0;
		while (marked < columnsPerTick && pendingIndex < pending.size()) {
			long[] column = pending.get(pendingIndex++);
			int x = (int) column[0];
			int z = (int) column[1];
			// Chunks that aren't loaded yet will be built with the new colours when they arrive.
			if (level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) == null) {
				continue;
			}
			minecraft.levelExtractor.setSectionRangeDirty(x, level.getMinSectionY(), z, x, level.getMaxSectionY(), z);
			marked++;
		}
		if (pendingIndex >= pending.size() && !pending.isEmpty()) {
			pending.clear();
			pendingIndex = 0;
		}
	}

	private static BlockTintSource grass(ColorResolver resolver) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return GrassColor.getDefaultColor();
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(pos, resolver);
			}
		};
	}

	private static BlockTintSource grassBlock(ColorResolver resolver) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return GrassColor.getDefaultColor();
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(pos, resolver);
			}

			@Override
			public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				// As vanilla: grass block particles show the dirt side, untinted.
				return -1;
			}
		};
	}

	private static BlockTintSource doubleTallGrass(ColorResolver resolver) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return GrassColor.getDefaultColor();
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos, resolver);
			}

			@Override
			public Set<Property<?>> relevantProperties() {
				return Set.of(DoublePlantBlock.HALF);
			}
		};
	}

	private static BlockTintSource sugarCane(ColorResolver resolver) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return -1;
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(pos, resolver);
			}
		};
	}

	private static BlockTintSource foliage(ColorResolver resolver, int inHand) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return inHand;
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(pos, resolver);
			}
		};
	}

	private static BlockTintSource water(ColorResolver resolver) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return -1;
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(pos, resolver);
			}
		};
	}

	private static BlockTintSource waterParticles(ColorResolver resolver) {
		return new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return -1;
			}

			@Override
			public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockTint(pos, resolver);
			}
		};
	}
}
