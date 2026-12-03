package dev.echo.bridge16;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.registry.WorldGenRegistries;
import net.minecraft.world.ISeedReader;
import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkGenerator;
import net.minecraft.world.gen.GenerationStage;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.IFeatureConfig;
import net.minecraft.world.gen.feature.NoFeatureConfig;
import net.minecraftforge.event.world.BiomeLoadingEvent;

final class Cairn extends Feature<NoFeatureConfig> {
    Cairn() {
        super(NoFeatureConfig.CODEC);
    }

    static void configure() {
        Registry.register(WorldGenRegistries.CONFIGURED_FEATURE, Echo.id("cairn"), Echo.CAIRN.get().configured(IFeatureConfig.NONE));
    }

    static void addToBiome(BiomeLoadingEvent event) {
        event.getGeneration().addFeature(GenerationStage.Decoration.SURFACE_STRUCTURES.ordinal(),
                () -> WorldGenRegistries.CONFIGURED_FEATURE.get(Echo.id("cairn")));
    }

    @Override
    public boolean place(ISeedReader level, ChunkGenerator generator, Random random, BlockPos origin, NoFeatureConfig config) {
        RegistryKey<World> dimension = level.getLevel().dimension();
        if (!World.OVERWORLD.equals(dimension) && !World.NETHER.equals(dimension) && !World.END.equals(dimension)) return false;
        if (random.nextInt(World.OVERWORLD.equals(dimension) ? 28 : 34) != 0) return false;
        int x = ((origin.getX() >> 4) << 4) + 8;
        int z = ((origin.getZ() >> 4) << 4) + 8;
        if (World.END.equals(dimension) && (long) x * x + (long) z * z < 640L * 640L) return false;

        if (World.NETHER.equals(dimension)) {
            for (int y = 78; y >= 34; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos.below()).is(Blocks.NETHERRACK) && clear(level, pos)) {
                    return build(level, pos, Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.GLOWSTONE, "nether", random);
                }
            }
            return false;
        }
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Type.MOTION_BLOCKING, x, z), z);
        if (pos.getY() < 4 || pos.getY() > 250 || !clear(level, pos)) return false;
        Block ground = level.getBlockState(pos.below()).getBlock();
        if (World.END.equals(dimension) && ground == Blocks.END_STONE) {
            return build(level, pos, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.SEA_LANTERN, "end", random);
        }
        if (World.OVERWORLD.equals(dimension) && (ground == Blocks.GRASS_BLOCK || ground == Blocks.SAND
                || ground == Blocks.STONE || ground == Blocks.DIRT)) {
            return build(level, pos, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.SEA_LANTERN, "overworld", random);
        }
        return false;
    }

    private static boolean clear(ISeedReader level, BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1))) {
            if (!level.isEmptyBlock(pos)) return false;
        }
        return true;
    }

    private static boolean build(ISeedReader level, BlockPos center, Block bottom, Block middle, Block lamp,
                                 String region, Random random) {
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                BlockPos corner = center.offset(x, 0, z);
                level.setBlock(corner, bottom.defaultBlockState(), 2);
                level.setBlock(corner.above(), middle.defaultBlockState(), 2);
                if (x == z) level.setBlock(corner.above(2), lamp.defaultBlockState(), 2);
            }
        }
        level.setBlock(center, Blocks.CHEST.defaultBlockState(), 2);
        TileEntity tile = level.getBlockEntity(center);
        if (tile instanceof ChestTileEntity) ((ChestTileEntity) tile).setLootTable(Echo.id("cairns/" + region), random.nextLong());
        return true;
    }
}
