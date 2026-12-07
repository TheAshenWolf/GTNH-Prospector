package com.gtnhprospector;

/** Fixed tuning values. */
public final class ProspectorConstants {

    /** Chunks read per client tick. Each chunk is up to 65 536 block lookups. */
    public static final int CHUNKS_SCANNED_PER_TICK = 2;

    /** Minimum blocks of the most common ore before a centre chunk gets a guess. */
    public static final int MIN_DOMINANT_ORE_BLOCKS = 6;

    /** Sample positions kept per ore material per chunk, used to ask the server. */
    public static final int SAMPLES_PER_MATERIAL_PER_CHUNK = 4;

    /** Blocks. VisualProspecting's server accepts up to 32; the margin covers position lag. */
    public static final int CONFIRM_DISTANCE_BLOCKS = 28;

    /** Milliseconds added to VisualProspecting's request delay before the next request. */
    public static final long REQUEST_SPACING_MARGIN_MILLIS = 500;

    /** Milliseconds to wait for the server's answer before counting a request as unanswered. */
    public static final long RESPONSE_TIMEOUT_MILLIS = 6000;

    /** Unanswered requests before a guess is marked as not confirmed. */
    public static final int MAX_CONFIRM_ATTEMPTS = 3;

    /** Ticks between confirmation checks. */
    public static final int CONFIRM_CHECK_INTERVAL_TICKS = 5;

    /** Ticks between sweeps that drop guesses VisualProspecting already knows. */
    public static final int KNOWN_VEIN_SWEEP_INTERVAL_TICKS = 100;

    /** Block height of a 1.7.10 world. */
    public static final int WORLD_HEIGHT = 256;

    private ProspectorConstants() {}
}
