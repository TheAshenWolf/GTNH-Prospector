package com.gtnhprospector.scan;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import gregtech.api.interfaces.IOreMaterial;
import gregtech.common.ores.OreInfo;
import gregtech.common.ores.OreManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Reads loaded client chunks for natural vein ores, nearest chunks first.
 * <p>
 * The client holds every block of a loaded chunk, buried ones included, and GT stores the ore material in the
 * block's metadata (16-bit with EndlessIDs). EndlessIDs overwrites the section accessors used here, so reading
 * through them returns the full metadata.
 */
public final class OreChunkScanner {

    private static final int SECTION_SIZE = 16;

    /** Only vein ores are stored; a classified pair missing here is not one. */
    private final Long2ObjectOpenHashMap<IOreMaterial> veinOreByBlockAndMeta = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet classifiedBlockAndMeta = new LongOpenHashSet();
    private final LongOpenHashSet scannedChunks = new LongOpenHashSet();

    /** Forgets everything; block IDs can differ between servers. */
    public void reset() {
        scannedChunks.clear();
        veinOreByBlockAndMeta.clear();
        classifiedBlockAndMeta.clear();
    }

    /**
     * Scans up to {@code budget} not yet scanned chunks, nearest to the player first.
     *
     * @param results receives one summary per scanned chunk that contains vein ores
     */
    public void scanNearestChunks(World world, int playerChunkX, int playerChunkZ, int radiusChunks, int budget,
        List<ChunkOreSummary> results) {
        int scannedThisCall = 0;
        for (int ring = 0; ring <= radiusChunks; ring++) {
            int minChunkX = playerChunkX - ring;
            int maxChunkX = playerChunkX + ring;
            int minChunkZ = playerChunkZ - ring;
            int maxChunkZ = playerChunkZ + ring;
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                boolean onEdgeX = chunkX == minChunkX || chunkX == maxChunkX;
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                    // Only the ring's outline; inner chunks belong to smaller rings.
                    if (!onEdgeX && chunkZ != minChunkZ && chunkZ != maxChunkZ) continue;
                    if (!tryScanChunk(world, chunkX, chunkZ, results)) continue;
                    scannedThisCall++;
                    if (scannedThisCall >= budget) return;
                }
            }
        }
    }

    /** @return true when the chunk was scanned by this call */
    private boolean tryScanChunk(World world, int chunkX, int chunkZ, List<ChunkOreSummary> results) {
        long chunkKey = chunkKey(chunkX, chunkZ);
        if (scannedChunks.contains(chunkKey)) return false;

        // The client returns an empty placeholder chunk for chunks the server has not sent.
        Chunk chunk = world.getChunkProvider()
            .provideChunk(chunkX, chunkZ);
        if (chunk == null || chunk.isEmpty() || !chunk.isChunkLoaded) return false;

        scannedChunks.add(chunkKey);
        ChunkOreSummary summary = scanChunk(chunk);
        if (!summary.isEmpty()) results.add(summary);
        return true;
    }

    private ChunkOreSummary scanChunk(Chunk chunk) {
        ChunkOreSummary summary = new ChunkOreSummary(chunk.xPosition, chunk.zPosition);
        int chunkBlockX = chunk.xPosition << 4;
        int chunkBlockZ = chunk.zPosition << 4;
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int sectionIndex = 0, sectionCount = sections.length; sectionIndex < sectionCount; sectionIndex++) {
            ExtendedBlockStorage section = sections[sectionIndex];
            if (section == null || section.isEmpty()) continue;
            int sectionBlockY = section.getYLocation();
            for (int y = 0; y < SECTION_SIZE; y++) {
                for (int z = 0; z < SECTION_SIZE; z++) {
                    for (int x = 0; x < SECTION_SIZE; x++) {
                        Block block = section.getBlockByExtId(x, y, z);
                        if (block == Blocks.air) continue;
                        IOreMaterial material = classify(block, section.getExtBlockMetadata(x, y, z));
                        if (material == null) continue;
                        summary.addOre(chunkBlockX + x, sectionBlockY + y, chunkBlockZ + z, material);
                    }
                }
            }
        }
        return summary;
    }

    /** @return the material when the pair is a natural, non-small ore; otherwise null */
    private IOreMaterial classify(Block block, int meta) {
        long blockAndMetaKey = ((long) Block.getIdFromBlock(block) << 32) | (meta & 0xFFFFFFFFL);
        if (classifiedBlockAndMeta.contains(blockAndMetaKey)) {
            return veinOreByBlockAndMeta.get(blockAndMetaKey);
        }

        IOreMaterial material = null;
        // OreInfo objects are pooled: closing returns this one to the pool.
        try (OreInfo<IOreMaterial> info = OreManager.getOreInfo(block, meta)) {
            if (info != null && info.material != null && info.isNatural && !info.isSmall) {
                material = info.material;
            }
        }
        classifiedBlockAndMeta.add(blockAndMetaKey);
        if (material != null) veinOreByBlockAndMeta.put(blockAndMetaKey, material);
        return material;
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }
}
