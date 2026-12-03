package dev.echo.bridge20;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class Cairn extends Feature<NoneFeatureConfiguration> {
    Cairn() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        ResourceKey<Level> dimension = level.getLevel().dimension();
        if (dimension != Level.OVERWORLD && dimension != Level.NETHER && dimension != Level.END) return false;
        if (random.nextInt(dimension == Level.OVERWORLD ? 28 : 34) != 0) return false;

        BlockPos origin = context.origin();
        int x = ((origin.getX() >> 4) << 4) + 8;
        int z = ((origin.getZ() >> 4) << 4) + 8;
        if (dimension == Level.END && (long) x * x + (long) z * z < 640L * 640L) return false;

        if (dimension == Level.NETHER) {
            for (int y = 78; y >= 34; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos.below()).is(Blocks.NETHERRACK) && clear(level, pos)) {
                    return build(level, pos, Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.GLOWSTONE, "nether", random);
                }
            }
            return false;
        }
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        if (pos.getY() < level.getMinBuildHeight() + 4 || pos.getY() > level.getMaxBuildHeight() - 3 || !clear(level, pos)) {
            return false;
        }
        Block ground = level.getBlockState(pos.below()).getBlock();
        if (dimension == Level.END && ground == Blocks.END_STONE) {
            return build(level, pos, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.SEA_LANTERN, "end", random);
        }
        if (dimension == Level.OVERWORLD && (ground == Blocks.GRASS_BLOCK || ground == Blocks.SAND
                || ground == Blocks.STONE || ground == Blocks.DIRT)) {
            return build(level, pos, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.SEA_LANTERN, "overworld", random);
        }
        return false;
    }

    private static boolean clear(WorldGenLevel level, BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1))) {
            if (!level.isEmptyBlock(pos)) return false;
        }
        return true;
    }

    private static boolean build(WorldGenLevel level, BlockPos center, Block bottom, Block middle, Block lamp,
                                 String region, RandomSource random) {
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                BlockPos corner = center.offset(x, 0, z);
                level.setBlock(corner, bottom.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(corner.above(), middle.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (x == z) level.setBlock(corner.above(2), lamp.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(center, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(center) instanceof ChestBlockEntity chest) {
            chest.setLootTable(Echo.id("cairns/" + region), random.nextLong());
        }
        return true;
    }
}
