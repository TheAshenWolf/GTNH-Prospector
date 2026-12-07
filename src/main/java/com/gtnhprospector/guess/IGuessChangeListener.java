package com.gtnhprospector.guess;

public interface IGuessChangeListener {

    /** A guess at this centre chunk was added, changed or removed. */
    void onGuessChanged(int dimensionId, int centerChunkX, int centerChunkZ);

    /** Every guess was dropped at once. */
    void onAllGuessesCleared();
}
