package com.gtnhprospector.scan;

import gregtech.api.interfaces.IOreMaterial;

/** One ore block seen in a scanned chunk. */
public final class OreSample {

    public final int blockX;
    public final int blockY;
    public final int blockZ;
    public final IOreMaterial material;

    public OreSample(int blockX, int blockY, int blockZ, IOreMaterial material) {
        this.blockX = blockX;
        this.blockY = blockY;
        this.blockZ = blockZ;
        this.material = material;
    }

    public long distanceSquaredTo(int otherX, int otherY, int otherZ) {
        long deltaX = blockX - otherX;
        long deltaY = blockY - otherY;
        long deltaZ = blockZ - otherZ;
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
    }
}
