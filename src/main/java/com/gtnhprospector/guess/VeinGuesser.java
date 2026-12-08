package com.gtnhprospector.guess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnhprospector.ProspectorConstants;
import com.gtnhprospector.scan.ChunkOreSummary;
import com.gtnhprospector.scan.OreSample;
import com.sinthoras.visualprospecting.database.veintypes.VeinType;
import com.sinthoras.visualprospecting.database.veintypes.VeinTypeCaching;

import gregtech.api.interfaces.IOreMaterial;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

/**
 * Matches the ores seen around one centre chunk against GT's ore mixes.
 * <p>
 * Same approach as VisualProspecting's region-file analysis: the most common ore picks the candidate mixes, every
 * ore of a mix must have been seen, and ties are broken by the mix's 9-layer pattern. Unlike that analysis, ties
 * that remain are kept as several candidates instead of being discarded.
 */
public final class VeinGuesser {

    private VeinGuesser() {}

    /**
     * Rebuilds a guess from the scanned chunks that belong to its centre chunk.
     *
     * @return false when there is not enough ore for a guess
     */
    public static boolean evaluate(List<ChunkOreSummary> chunks, String dimensionName, VeinGuess guess) {
        Reference2IntOpenHashMap<IOreMaterial> oreTotals = new Reference2IntOpenHashMap<>();
        List<Set<IOreMaterial>> materialsPerY = new ArrayList<>(
            Collections.nCopies(ProspectorConstants.WORLD_HEIGHT, (Set<IOreMaterial>) null));
        List<OreSample> allSamples = new ArrayList<>();
        collectEvidence(chunks, oreTotals, materialsPerY, allSamples);

        IOreMaterial dominantOre = null;
        int dominantCount = 0;
        for (Reference2IntMap.Entry<IOreMaterial> entry : oreTotals.reference2IntEntrySet()) {
            if (entry.getIntValue() > dominantCount) {
                dominantCount = entry.getIntValue();
                dominantOre = entry.getKey();
            }
        }
        if (dominantOre == null || dominantCount < ProspectorConstants.MIN_DOMINANT_ORE_BLOCKS) return false;

        List<IOreMaterial> foundOres = new ArrayList<>(oreTotals.keySet());
        foundOres.sort((first, second) -> Integer.compare(oreTotals.getInt(second), oreTotals.getInt(first)));

        List<VeinType> candidates = findCandidates(oreTotals.keySet(), materialsPerY, dimensionName, dominantOre);
        IOreMaterial displayOre = candidates.isEmpty() ? dominantOre : candidates.get(0).primaryOre;
        List<OreSample> samples = interleaveByOre(selectSamples(allSamples, candidates), foundOres);
        guess.update(candidates, foundOres, samples, displayOre);
        return true;
    }

    private static void collectEvidence(List<ChunkOreSummary> chunks, Reference2IntOpenHashMap<IOreMaterial> oreTotals,
        List<Set<IOreMaterial>> materialsPerY, List<OreSample> allSamples) {
        for (int chunkIndex = 0, chunkCount = chunks.size(); chunkIndex < chunkCount; chunkIndex++) {
            ChunkOreSummary chunk = chunks.get(chunkIndex);
            for (Reference2IntMap.Entry<IOreMaterial> entry : chunk.getOreCounts()
                .reference2IntEntrySet()) {
                oreTotals.addTo(entry.getKey(), entry.getIntValue());
            }
            for (int blockY = 0; blockY < ProspectorConstants.WORLD_HEIGHT; blockY++) {
                Set<IOreMaterial> chunkMaterials = chunk.getMaterialsAtY(blockY);
                if (chunkMaterials == null) continue;
                Set<IOreMaterial> merged = materialsPerY.get(blockY);
                if (merged == null) {
                    merged = new ReferenceOpenHashSet<>();
                    materialsPerY.set(blockY, merged);
                }
                merged.addAll(chunkMaterials);
            }
            for (Map.Entry<IOreMaterial, List<OreSample>> entry : chunk.getSamplesByMaterial()
                .entrySet()) {
                allSamples.addAll(entry.getValue());
            }
        }
    }

    private static List<VeinType> findCandidates(Set<IOreMaterial> foundOres, List<Set<IOreMaterial>> materialsPerY,
        String dimensionName, IOreMaterial dominantOre) {
        List<VeinType> veinTypesWithOre = VeinTypeCaching.getVeinTypesForOre(dominantOre);
        if (veinTypesWithOre == null || veinTypesWithOre.isEmpty()) return Collections.emptyList();
        int veinTypeCount = veinTypesWithOre.size();

        List<VeinType> fullMatches = new ArrayList<>();
        for (int i = 0; i < veinTypeCount; i++) {
            VeinType veinType = veinTypesWithOre.get(i);
            if (veinType.matchesWithSpecificPrimaryOrSecondary(foundOres, dimensionName, dominantOre)) {
                fullMatches.add(veinType);
            }
        }

        if (fullMatches.size() >= 2) {
            List<VeinType> layerMatches = new ArrayList<>();
            for (int i = 0, count = fullMatches.size(); i < count; i++) {
                VeinType veinType = fullMatches.get(i);
                if (hasLayerPatternSomewhere(veinType, materialsPerY)) layerMatches.add(veinType);
            }
            if (!layerMatches.isEmpty()) return layerMatches;
        }
        if (!fullMatches.isEmpty()) return fullMatches;

        // A vein whose fourth ore is rare can be seen with only three of its ores.
        List<VeinType> oneMissingMatches = new ArrayList<>();
        for (int i = 0; i < veinTypeCount; i++) {
            VeinType veinType = veinTypesWithOre.get(i);
            if (veinType.matchesWithOneMissingOre(foundOres, dimensionName, dominantOre)) {
                oneMissingMatches.add(veinType);
            }
        }
        return oneMissingMatches;
    }

    /** True when the mix's 9-layer ore pattern appears at some height inside its Y range. */
    private static boolean hasLayerPatternSomewhere(VeinType veinType, List<Set<IOreMaterial>> materialsPerY) {
        int lastStartY = Math.min(veinType.maxBlockY, ProspectorConstants.WORLD_HEIGHT - VeinType.veinHeight);
        for (int startY = veinType.minBlockY; startY < lastStartY; startY++) {
            if (layerPatternMatchesAt(veinType, materialsPerY, startY)) return true;
        }
        return false;
    }

    private static boolean layerPatternMatchesAt(VeinType veinType, List<Set<IOreMaterial>> materialsPerY, int startY) {
        for (int layer = 0; layer < VeinType.veinHeight; layer++) {
            Set<IOreMaterial> materialsAtY = materialsPerY.get(startY + layer);
            if (materialsAtY == null || !materialsAtY.containsAll(veinType.getOresAtLayer(layer))) return false;
        }
        return true;
    }

    /**
     * Orders samples one ore at a time, most common ore first (coal, lignite, ..., coal, lignite, ...), so the order of
     * requests walks through the vein's ores instead of trying the same ore again.
     */
    private static List<OreSample> interleaveByOre(List<OreSample> samples, List<IOreMaterial> oresByCount) {
        int oreCount = oresByCount.size();
        List<List<OreSample>> samplesPerOre = new ArrayList<>(oreCount);
        for (int oreIndex = 0; oreIndex < oreCount; oreIndex++) {
            samplesPerOre.add(new ArrayList<>());
        }
        for (int sampleIndex = 0, sampleCount = samples.size(); sampleIndex < sampleCount; sampleIndex++) {
            OreSample sample = samples.get(sampleIndex);
            int oreIndex = oresByCount.indexOf(sample.material);
            if (oreIndex >= 0) samplesPerOre.get(oreIndex)
                .add(sample);
        }

        List<OreSample> interleaved = new ArrayList<>(samples.size());
        boolean addedAny = true;
        for (int round = 0; addedAny; round++) {
            addedAny = false;
            for (int oreIndex = 0; oreIndex < oreCount; oreIndex++) {
                List<OreSample> oreSamples = samplesPerOre.get(oreIndex);
                if (round >= oreSamples.size()) continue;
                interleaved.add(oreSamples.get(round));
                addedAny = true;
            }
        }
        return interleaved;
    }

    /** Keeps samples of ores the candidates contain, since the server only confirms with such an ore. */
    private static List<OreSample> selectSamples(List<OreSample> allSamples, List<VeinType> candidates) {
        if (candidates.isEmpty()) return allSamples;
        List<OreSample> usable = new ArrayList<>();
        for (int sampleIndex = 0, sampleCount = allSamples.size(); sampleIndex < sampleCount; sampleIndex++) {
            OreSample sample = allSamples.get(sampleIndex);
            for (int candidateIndex = 0, candidateCount = candidates.size(); candidateIndex
                < candidateCount; candidateIndex++) {
                if (candidates.get(candidateIndex)
                    .containsOre(sample.material)) {
                    usable.add(sample);
                    break;
                }
            }
        }
        return usable;
    }
}
