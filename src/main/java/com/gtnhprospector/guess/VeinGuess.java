package com.gtnhprospector.guess;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.gtnhprospector.scan.OreSample;
import com.sinthoras.visualprospecting.database.veintypes.VeinType;

import gregtech.api.interfaces.IOreMaterial;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

/** A vein the client believes is at a centre chunk, before the server has confirmed it. */
public final class VeinGuess {

    public final int dimensionId;
    public final int centerChunkX;
    public final int centerChunkZ;

    private List<VeinType> candidates = Collections.emptyList();
    private List<IOreMaterial> foundOres = Collections.emptyList();
    private List<OreSample> samples = Collections.emptyList();
    private IOreMaterial displayOre;

    private GuessState state = GuessState.Guessed;
    private int attempts;
    private long requestTimeMillis;
    private int nextSampleIndex;
    /** Ores already sent to the server, so each retry tries another ore of the vein. */
    private final Set<IOreMaterial> triedMaterials = new ReferenceOpenHashSet<>();

    public VeinGuess(int dimensionId, int centerChunkX, int centerChunkZ) {
        this.dimensionId = dimensionId;
        this.centerChunkX = centerChunkX;
        this.centerChunkZ = centerChunkZ;
    }

    /**
     * Replaces the evidence. A change of candidates restarts confirmation, since the server may now agree.
     *
     * @return true when anything visible changed
     */
    public boolean update(List<VeinType> newCandidates, List<IOreMaterial> newFoundOres, List<OreSample> newSamples,
        IOreMaterial newDisplayOre) {
        boolean candidatesChanged = !candidates.equals(newCandidates);
        boolean visibleChange = candidatesChanged || !foundOres.equals(newFoundOres) || displayOre != newDisplayOre;
        candidates = newCandidates;
        foundOres = newFoundOres;
        samples = newSamples;
        displayOre = newDisplayOre;
        if (candidatesChanged && state == GuessState.NoAnswer) {
            state = GuessState.Guessed;
            attempts = 0;
            triedMaterials.clear();
        }
        return visibleChange;
    }

    public List<VeinType> getCandidates() {
        return candidates;
    }

    public List<IOreMaterial> getFoundOres() {
        return foundOres;
    }

    public List<OreSample> getSamples() {
        return samples;
    }

    public IOreMaterial getDisplayOre() {
        return displayOre;
    }

    public GuessState getState() {
        return state;
    }

    public int getAttempts() {
        return attempts;
    }

    public long getRequestTimeMillis() {
        return requestTimeMillis;
    }

    public int getNextSampleIndex() {
        return nextSampleIndex;
    }

    public boolean hasTriedMaterial(IOreMaterial material) {
        return triedMaterials.contains(material);
    }

    public void markRequested(long nowMillis, int usedSampleIndex) {
        state = GuessState.Requested;
        requestTimeMillis = nowMillis;
        nextSampleIndex = usedSampleIndex + 1;
        triedMaterials.add(samples.get(usedSampleIndex).material);
    }

    /** Moves past a sample that can no longer be used for a request. */
    public void markSampleSkipped(int sampleIndex) {
        nextSampleIndex = sampleIndex + 1;
    }

    /** @return true when the guess ran out of attempts */
    public boolean markUnanswered(int maxAttempts) {
        attempts++;
        state = attempts >= maxAttempts ? GuessState.NoAnswer : GuessState.Guessed;
        return state == GuessState.NoAnswer;
    }
}
