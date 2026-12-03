package dev.echo.current;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;

final class Cairns {
    private static final Map<ServerLevel, ArrayDeque<ChunkPos>> PENDING = new WeakHashMap<>();

    static void register() {
        ChunkEvent.Load.BUS.addListener(Cairns::loaded);
        TickEvent.LevelTickEvent.Post.BUS.addListener(Cairns::afterTick);
    }

    private static void loaded(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getChunk() instanceof LevelChunk chunk)
                || !(chunk.getLevel() instanceof ServerLevel level)) return;
        var dimension = level.dimension();
        if (dimension != Level.OVERWORLD && dimension != Level.NETHER && dimension != Level.END) return;

        ChunkPos pos = chunk.getPos();
        long x = pos.getMinBlockX() + 8L;
        long z = pos.getMinBlockZ() + 8L;
        if (dimension == Level.END && x * x + z * z < 640L * 640L) return;
        long salt = x * 341873128712L ^ z * 132897987541L ^ level.getSeed();
        if (Math.floorMod(salt ^ (salt >>> 16), dimension == Level.OVERWORLD ? 28 : 34) != 0) return;

        ArrayDeque<ChunkPos> queue = PENDING.computeIfAbsent(level, ignored -> new ArrayDeque<>());
        if (queue.size() < 64) queue.addLast(pos);
    }

    private static void afterTick(TickEvent.LevelTickEvent.Post event) {
        if (!(event.level() instanceof ServerLevel level)) return;
        ArrayDeque<ChunkPos> queue = PENDING.get(level);
        ChunkPos chunk = queue == null ? null : queue.pollFirst();
        if (chunk == null || level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) return;

        int x = chunk.getMinBlockX() + 8;
        int z = chunk.getMinBlockZ() + 8;
        if (level.dimension() == Level.NETHER) {
            for (int y = 78; y >= 34; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos.below()).is(Blocks.NETHERRACK) && clear(level, pos)) {
                    place(level, pos, Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.GLOWSTONE, "nether");
                    break;
                }
            }
            return;
        }

        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        if (pos.getY() <= level.getMinY() + 2 || pos.getY() >= level.getMaxY() - 3 || !clear(level, pos)) return;
        Block ground = level.getBlockState(pos.below()).getBlock();
        if (level.dimension() == Level.END && ground == Blocks.END_STONE) {
            place(level, pos, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.SEA_LANTERN, "end");
        } else if (level.dimension() == Level.OVERWORLD && (ground == Blocks.GRASS_BLOCK || ground == Blocks.SAND
                || ground == Blocks.STONE || ground == Blocks.DIRT)) {
            place(level, pos, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.SEA_LANTERN, "overworld");
        }
    }

    private static boolean clear(ServerLevel level, BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1))) {
            if (!level.isEmptyBlock(pos)) return false;
        }
        return true;
    }

    private static void place(ServerLevel level, BlockPos pos, Block bottom, Block middle, Block lamp, String region) {
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                BlockPos corner = pos.offset(x, 0, z);
                level.setBlockAndUpdate(corner, bottom.defaultBlockState());
                level.setBlockAndUpdate(corner.above(), middle.defaultBlockState());
                if (x == z) level.setBlockAndUpdate(corner.above(2), lamp.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, Echo.id("cairns/" + region)));
            chest.setLootTableSeed(level.getRandom().nextLong());
        }
    }

    private Cairns() {
    }
}
