package dev.surprise2;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;

final class Cairns implements IWorldGenerator {
    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator, IChunkProvider chunks) {
        if (!SurpriseConfig.generateLandmarks) return;
        int dimension = world.provider.getDimension();
        if (dimension != 0 && dimension != -1 && dimension != 1) return;
        if (random.nextInt(dimension == 0 ? 28 : 34) != 0) return;

        BlockPos column = new BlockPos((chunkX << 4) + 8, 0, (chunkZ << 4) + 8);
        if (dimension == 1 && column.getX() * (long) column.getX() + column.getZ() * (long) column.getZ() < 640L * 640L) return;

        BlockPos surface = findGround(world, dimension, column, random);
        if (surface == null) return;

        if (dimension == 0) {
            build(world, surface, Blocks.STONEBRICK, Blocks.MOSSY_COBBLESTONE, Blocks.SEA_LANTERN, "overworld", random.nextLong());
        } else if (dimension == -1) {
            build(world, surface, Blocks.NETHER_BRICK, Blocks.RED_NETHER_BRICK, Blocks.GLOWSTONE, "nether", random.nextLong());
        } else {
            build(world, surface, Blocks.END_BRICKS, Blocks.PURPUR_BLOCK, Blocks.SEA_LANTERN, "end", random.nextLong());
        }
    }

    private static BlockPos findGround(World world, int dimension, BlockPos column, Random random) {
        if (dimension != -1) {
            BlockPos top = world.getHeight(column);
            if (top.getY() < 4 || top.getY() > 248) return null;

            Block ground = world.getBlockState(top.down()).getBlock();
            boolean natural = dimension == 1 ? ground == Blocks.END_STONE
                    : ground == Blocks.GRASS || ground == Blocks.SAND || ground == Blocks.STONE
                    || ground == Blocks.DIRT || ground == Blocks.HARDENED_CLAY || ground == Blocks.STAINED_HARDENED_CLAY
                    || ground == Blocks.SNOW || ground == Blocks.SNOW_LAYER;
            return natural && canBuild(world, top) ? top : null;
        }

        int start = 38 + random.nextInt(43);
        for (int y = start; y > 30; y--) {
            BlockPos spot = column.up(y);
            if (world.getBlockState(spot.down()).getBlock() == Blocks.NETHERRACK && canBuild(world, spot)) return spot;
        }
        return null;
    }

    private static boolean canBuild(World world, BlockPos center) {
        if (!world.getBlockState(center.down()).isFullBlock()) return false;
        for (BlockPos position : BlockPos.getAllInBoxMutable(center.add(-1, 0, -1), center.add(1, 3, 1))) {
            if (!world.isAirBlock(position)) return false;
        }
        return true;
    }

    private static void build(World world, BlockPos center, Block footing, Block trim, Block lamp, String region, long seed) {
        IBlockState base = footing.getDefaultState();
        IBlockState accent = trim.getDefaultState();
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                BlockPos corner = center.add(x, 0, z);
                world.setBlockState(corner, base, 2);
                world.setBlockState(corner.up(), accent, 2);
                if (x == z) world.setBlockState(corner.up(2), lamp.getDefaultState(), 2);
            }
        }
        world.setBlockState(center.north(), base, 2);
        world.setBlockState(center.north().up(), accent, 2);
        world.setBlockState(center.north().up(2), base, 2);
        world.setBlockState(center, Blocks.CHEST.getDefaultState(), 2);
        TileEntity tile = world.getTileEntity(center);
        if (tile instanceof TileEntityChest) {
            ((TileEntityChest) tile).setLootTable(Surprise.id("cairns/" + region), seed);
        }
    }
}
