package com.gtnhprospector.guess;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.gtnhprospector.scan.ChunkOreSummary;
import com.sinthoras.visualprospecting.Utils;
import com.sinthoras.visualprospecting.database.ClientCache;
import com.sinthoras.visualprospecting.database.OreVeinPosition;
import com.sinthoras.visualprospecting.database.veintypes.VeinType;

import gregtech.common.GTWorldgenerator;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Client-only guesses, kept apart from VisualProspecting's cache on purpose.
 * <p>
 * VisualProspecting skips its server request when its cache already holds a vein containing the ore, so a guess
 * written into that cache would never get confirmed. Its cache stays the source of truth: any centre it knows is
 * dropped from here.
 */
public final class VeinGuessStore {

    public static final VeinGuessStore INSTANCE = new VeinGuessStore();

    /** How far a chunk can lie from its centre chunk under either GT ore grid. */
    private static final int MAX_CENTER_OFFSET_CHUNKS = 2;

    private final Long2ObjectOpenHashMap<ChunkOreSummary> summariesByChunk = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<VeinGuess> guessesByCenter = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet dirtyCenters = new LongOpenHashSet();
    private final LongOpenHashSet dismissedCenters = new LongOpenHashSet();

    private IGuessChangeListener changeListener;
    private int dimensionId;
    private String dimensionName = "";
    private GTWorldgenerator.OregenPattern lastOregenPattern;

    private VeinGuessStore() {}

    public void setChangeListener(IGuessChangeListener listener) {
        changeListener = listener;
    }

    /** Starts over for a newly joined world or dimension. */
    public void reset(int newDimensionId, String newDimensionName) {
        summariesByChunk.clear();
        guessesByCenter.clear();
        dirtyCenters.clear();
        dismissedCenters.clear();
        dimensionId = newDimensionId;
        dimensionName = newDimensionName;
        lastOregenPattern = GTWorldgenerator.getOregenPattern();
        if (changeListener != null) changeListener.onAllGuessesCleared();
    }

    public int getDimensionId() {
        return dimensionId;
    }

    public void addSummaries(List<ChunkOreSummary> summaries) {
        for (int i = 0, count = summaries.size(); i < count; i++) {
            ChunkOreSummary summary = summaries.get(i);
            summariesByChunk.put(key(summary.chunkX, summary.chunkZ), summary);
            dirtyCenters.add(
                key(Utils.mapToCenterOreChunkCoord(summary.chunkX), Utils.mapToCenterOreChunkCoord(summary.chunkZ)));
        }
    }

    /** Rebuilds the guesses whose chunks changed. Call once per tick. */
    public void processDirtyCenters() {
        // The server sends its ore grid after joining; centres computed with the default grid are wrong.
        GTWorldgenerator.OregenPattern pattern = GTWorldgenerator.getOregenPattern();
        if (pattern != lastOregenPattern) rebuildAllGuesses(pattern);
        if (dirtyCenters.isEmpty()) return;

        LongIterator iterator = dirtyCenters.iterator();
        while (iterator.hasNext()) {
            long centerKey = iterator.nextLong();
            recomputeGuess(keyX(centerKey), keyZ(centerKey));
        }
        dirtyCenters.clear();
    }

    public Collection<VeinGuess> getGuesses() {
        return guessesByCenter.values();
    }

    public boolean contains(VeinGuess guess) {
        return guess.dimensionId == dimensionId
            && guessesByCenter.get(key(guess.centerChunkX, guess.centerChunkZ)) == guess;
    }

    /** Called with every vein VisualProspecting learns, from the server or a teammate. */
    public void onVeinProspected(OreVeinPosition vein) {
        if (vein.dimensionId != dimensionId) return;
        removeGuess(Utils.mapToCenterOreChunkCoord(vein.chunkX), Utils.mapToCenterOreChunkCoord(vein.chunkZ));
    }

    /** Drops guesses for centres VisualProspecting already knows, however it learned them. */
    public void dropGuessesKnownToVisualProspecting() {
        List<VeinGuess> known = new ArrayList<>();
        for (VeinGuess guess : guessesByCenter.values()) {
            if (isKnownToVisualProspecting(guess.centerChunkX, guess.centerChunkZ)) known.add(guess);
        }
        for (int i = 0, count = known.size(); i < count; i++) {
            removeGuess(known.get(i).centerChunkX, known.get(i).centerChunkZ);
        }
    }

    public boolean isKnownToVisualProspecting(int centerChunkX, int centerChunkZ) {
        return ClientCache.instance.getOreVein(dimensionId, centerChunkX, centerChunkZ).veinType != VeinType.NO_VEIN;
    }

    /** Removes a wrong guess for the rest of the session. */
    public void dismiss(VeinGuess guess) {
        if (!contains(guess)) return;
        dismissedCenters.add(key(guess.centerChunkX, guess.centerChunkZ));
        removeGuess(guess.centerChunkX, guess.centerChunkZ);
    }

    public void notifyChanged(VeinGuess guess) {
        if (changeListener != null) {
            changeListener.onGuessChanged(guess.dimensionId, guess.centerChunkX, guess.centerChunkZ);
        }
    }

    private void rebuildAllGuesses(GTWorldgenerator.OregenPattern pattern) {
        lastOregenPattern = pattern;
        guessesByCenter.clear();
        dismissedCenters.clear();
        dirtyCenters.clear();
        for (ChunkOreSummary summary : summariesByChunk.values()) {
            dirtyCenters.add(
                key(Utils.mapToCenterOreChunkCoord(summary.chunkX), Utils.mapToCenterOreChunkCoord(summary.chunkZ)));
        }
        if (changeListener != null) changeListener.onAllGuessesCleared();
    }

    private void recomputeGuess(int centerChunkX, int centerChunkZ) {
        long centerKey = key(centerChunkX, centerChunkZ);
        if (dismissedCenters.contains(centerKey) || isKnownToVisualProspecting(centerChunkX, centerChunkZ)) {
            removeGuess(centerChunkX, centerChunkZ);
            return;
        }

        List<ChunkOreSummary> chunks = collectChunksOfCenter(centerChunkX, centerChunkZ);
        VeinGuess guess = guessesByCenter.get(centerKey);
        boolean isNew = guess == null;
        if (isNew) guess = new VeinGuess(dimensionId, centerChunkX, centerChunkZ);

        if (!VeinGuesser.evaluate(chunks, dimensionName, guess)) {
            removeGuess(centerChunkX, centerChunkZ);
            return;
        }
        if (isNew) guessesByCenter.put(centerKey, guess);
        notifyChanged(guess);
    }

    private List<ChunkOreSummary> collectChunksOfCenter(int centerChunkX, int centerChunkZ) {
        List<ChunkOreSummary> chunks = new ArrayList<>();
        int minChunkX = centerChunkX - MAX_CENTER_OFFSET_CHUNKS;
        int maxChunkX = centerChunkX + MAX_CENTER_OFFSET_CHUNKS;
        int minChunkZ = centerChunkZ - MAX_CENTER_OFFSET_CHUNKS;
        int maxChunkZ = centerChunkZ + MAX_CENTER_OFFSET_CHUNKS;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            if (Utils.mapToCenterOreChunkCoord(chunkX) != centerChunkX) continue;
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (Utils.mapToCenterOreChunkCoord(chunkZ) != centerChunkZ) continue;
                ChunkOreSummary summary = summariesByChunk.get(key(chunkX, chunkZ));
                if (summary != null) chunks.add(summary);
            }
        }
        return chunks;
    }

    private void removeGuess(int centerChunkX, int centerChunkZ) {
        VeinGuess removed = guessesByCenter.remove(key(centerChunkX, centerChunkZ));
        if (removed != null) notifyChanged(removed);
    }

    private static long key(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    private static int keyX(long key) {
        return (int) (key >> 32);
    }

    private static int keyZ(long key) {
        return (int) key;
    }
}
