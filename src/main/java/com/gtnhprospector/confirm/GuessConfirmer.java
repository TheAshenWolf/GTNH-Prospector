package com.gtnhprospector.confirm;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.gtnhprospector.ProspectorConstants;
import com.gtnhprospector.guess.GuessState;
import com.gtnhprospector.guess.VeinGuess;
import com.gtnhprospector.guess.VeinGuessStore;
import com.gtnhprospector.scan.OreSample;
import com.sinthoras.visualprospecting.Config;
import com.sinthoras.visualprospecting.VisualProspecting_API;
import com.sinthoras.visualprospecting.network.ProspectingRequest;

import gregtech.api.interfaces.IOreMaterial;
import gregtech.common.ores.OreInfo;
import gregtech.common.ores.OreManager;

/**
 * Turns guesses into server-confirmed veins by sending the same request as punching an ore.
 * <p>
 * VisualProspecting's server accepts a request only for an ore block within 32 blocks (3D) and at most one request
 * per player every {@code minDelayBetweenVeinRequests} milliseconds. It sends nothing back when it finds no vein, so
 * silence is handled with a timeout, never read as "no".
 */
public final class GuessConfirmer {

    private static final long CONFIRM_DISTANCE_SQUARED = (long) ProspectorConstants.CONFIRM_DISTANCE_BLOCKS
        * ProspectorConstants.CONFIRM_DISTANCE_BLOCKS;

    private VeinGuess pendingGuess;

    public void reset() {
        pendingGuess = null;
    }

    public void tick(EntityPlayer player, World world, VeinGuessStore store, long nowMillis) {
        if (!Config.enableProspecting) return;
        if (!resolvePendingGuess(store, nowMillis)) return;

        // Shares VisualProspecting's own spacing, so manual ore punches are respected too.
        long millisSinceLastRequest = nowMillis - ProspectingRequest.timestampLastRequest;
        if (millisSinceLastRequest
            <= Config.minDelayBetweenVeinRequests + ProspectorConstants.REQUEST_SPACING_MARGIN_MILLIS) {
            return;
        }

        // The server measures from the same rounded position.
        int playerX = MathHelper.floor_double(player.posX + 0.5);
        int playerY = MathHelper.floor_double(player.posY + 0.5);
        int playerZ = MathHelper.floor_double(player.posZ + 0.5);

        VeinGuess bestGuess = null;
        int bestSampleIndex = -1;
        long bestDistanceSquared = Long.MAX_VALUE;
        for (VeinGuess guess : store.getGuesses()) {
            if (guess.getState() != GuessState.Guessed) continue;
            int sampleIndex = findSampleInRange(guess, playerX, playerY, playerZ);
            if (sampleIndex < 0) continue;
            long distanceSquared = guess.getSamples()
                .get(sampleIndex)
                .distanceSquaredTo(playerX, playerY, playerZ);
            if (distanceSquared < bestDistanceSquared) {
                bestGuess = guess;
                bestSampleIndex = sampleIndex;
                bestDistanceSquared = distanceSquared;
            }
        }
        if (bestGuess == null) return;

        if (store.isKnownToVisualProspecting(bestGuess.centerChunkX, bestGuess.centerChunkZ)) {
            store.dropGuessesKnownToVisualProspecting();
            return;
        }

        OreSample sample = bestGuess.getSamples()
            .get(bestSampleIndex);
        if (!isStillOre(world, sample)) {
            // Mined since the scan; the next tick tries another sample.
            bestGuess.markSampleSkipped(bestSampleIndex);
            return;
        }

        long timestampBefore = ProspectingRequest.timestampLastRequest;
        VisualProspecting_API.LogicalClient
            .triggerProspectingForOreBlock(player, world, sample.blockX, sample.blockY, sample.blockZ);
        if (ProspectingRequest.timestampLastRequest == timestampBefore) {
            // Not sent: VisualProspecting already knows a vein holding this ore here.
            bestGuess.markSampleSkipped(bestSampleIndex);
            return;
        }

        bestGuess.markRequested(nowMillis, bestSampleIndex);
        pendingGuess = bestGuess;
        store.notifyChanged(bestGuess);
    }

    /**
     * Picks the next sample in range, preferring an ore the guess has not sent yet: if the server ignored coal, lignite
     * from the same vein is a better next try than another coal block.
     *
     * @return the sample index, or -1 when no sample is in range
     */
    private static int findSampleInRange(VeinGuess guess, int playerX, int playerY, int playerZ) {
        List<OreSample> samples = guess.getSamples();
        int sampleCount = samples.size();
        // Rotate from the last request so repeated tries also move to other blocks.
        int startIndex = guess.getNextSampleIndex();
        int firstInRangeIndex = -1;
        for (int offset = 0; offset < sampleCount; offset++) {
            int sampleIndex = (startIndex + offset) % sampleCount;
            OreSample sample = samples.get(sampleIndex);
            if (sample.distanceSquaredTo(playerX, playerY, playerZ) > CONFIRM_DISTANCE_SQUARED) continue;
            if (!guess.hasTriedMaterial(sample.material)) return sampleIndex;
            if (firstInRangeIndex < 0) firstInRangeIndex = sampleIndex;
        }
        return firstInRangeIndex;
    }

    /** @return true when no request is outstanding */
    private boolean resolvePendingGuess(VeinGuessStore store, long nowMillis) {
        if (pendingGuess == null) return true;
        if (!store.contains(pendingGuess)) {
            // Confirmed (or dismissed) while waiting.
            pendingGuess = null;
            return true;
        }
        if (nowMillis - pendingGuess.getRequestTimeMillis() < ProspectorConstants.RESPONSE_TIMEOUT_MILLIS) {
            return false;
        }
        pendingGuess.markUnanswered(ProspectorConstants.MAX_CONFIRM_ATTEMPTS);
        store.notifyChanged(pendingGuess);
        pendingGuess = null;
        return true;
    }

    private static boolean isStillOre(World world, OreSample sample) {
        try (OreInfo<IOreMaterial> info = OreManager.getOreInfo(world, sample.blockX, sample.blockY, sample.blockZ)) {
            return info != null && !info.isSmall && info.material == sample.material;
        }
    }
}
