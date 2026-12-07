package com.gtnhprospector.guess;

public enum GuessState {
    /** Seen on the client only, waiting for the player to get close. */
    Guessed,
    /** A prospecting request for one of its ores is out. */
    Requested,
    /** Every attempt went unanswered: the server found no vein for its ores here. */
    NoAnswer
}
