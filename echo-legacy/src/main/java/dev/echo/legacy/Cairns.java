package dev.echo.legacy;

import java.util.Random;

import cpw.mods.fml.common.IWorldGenerator;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

final class Cairns implements IWorldGenerator {
    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator, IChunkProvider provider) {
        if (world.provider.dimensionId != 0 || random.nextInt(30) != 0) return;
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        int y = world.getTopSolidOrLiquidBlock(x, z);
        Block ground = world.getBlock(x, y - 1, z);
        if (y < 4 || y > 248 || (ground != Blocks.grass && ground != Blocks.sand && ground != Blocks.stone)) return;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy < 3; dy++) if (!world.isAirBlock(x + dx, y + dy, z + dz)) return;
            }
        }
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                world.setBlock(x + dx, y, z + dz, Blocks.stonebrick, 0, 2);
                world.setBlock(x + dx, y + 1, z + dz, Blocks.mossy_cobblestone, 0, 2);
                if (dx == dz) world.setBlock(x + dx, y + 2, z + dz, Blocks.glowstone, 0, 2);
            }
        }
        world.setBlock(x, y, z, Blocks.chest, 3, 2);
        TileEntity entity = world.getTileEntity(x, y, z);
        if (entity instanceof TileEntityChest) {
            TileEntityChest chest = (TileEntityChest) entity;
            chest.setInventorySlotContents(4, new ItemStack(Echo.Route.TRAIL.echo, random.nextInt(3) + 1));
            chest.setInventorySlotContents(13, new ItemStack(Items.bread, random.nextInt(2) + 1));
        }
    }
}
