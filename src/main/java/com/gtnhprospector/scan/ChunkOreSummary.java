package com.gtnhprospector.scan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnhprospector.ProspectorConstants;

import gregtech.api.interfaces.IOreMaterial;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

/** The natural vein ores found in one chunk. */
public final class ChunkOreSummary {

    public final int chunkX;
    public final int chunkZ;

    private final Reference2IntOpenHashMap<IOreMaterial> oreCounts = new Reference2IntOpenHashMap<>();
    private final Map<IOreMaterial, List<OreSample>> samplesByMaterial = new IdentityHashMap<>();
    private final List<Set<IOreMaterial>> materialsPerY = new ArrayList<>(
        Collections.nCopies(ProspectorConstants.WORLD_HEIGHT, (Set<IOreMaterial>) null));

    public ChunkOreSummary(int chunkX, int chunkZ) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    public void addOre(int blockX, int blockY, int blockZ, IOreMaterial material) {
        oreCounts.addTo(material, 1);

        Set<IOreMaterial> materialsAtY = materialsPerY.get(blockY);
        if (materialsAtY == null) {
            materialsAtY = new ReferenceOpenHashSet<>();
            materialsPerY.set(blockY, materialsAtY);
        }
        materialsAtY.add(material);

        List<OreSample> samples = samplesByMaterial.computeIfAbsent(material, unused -> new ArrayList<>());
        if (samples.size() < ProspectorConstants.SAMPLES_PER_MATERIAL_PER_CHUNK
            && !containsSampleAtY(samples, blockY)) {
            samples.add(new OreSample(blockX, blockY, blockZ, material));
        }
    }

    public boolean isEmpty() {
        return oreCounts.isEmpty();
    }

    public Reference2IntOpenHashMap<IOreMaterial> getOreCounts() {
        return oreCounts;
    }

    public Map<IOreMaterial, List<OreSample>> getSamplesByMaterial() {
        return samplesByMaterial;
    }

    /** @return the ores at this height, or null when there are none */
    public Set<IOreMaterial> getMaterialsAtY(int blockY) {
        return materialsPerY.get(blockY);
    }

    private static boolean containsSampleAtY(List<OreSample> samples, int blockY) {
        for (int i = 0, count = samples.size(); i < count; i++) {
            if (samples.get(i).blockY == blockY) return true;
        }
        return false;
    }
}
