# GTNH Prospector

Client-side addon for GTNH 2.9.2 (GregTech 5.09.54.277, VisualProspecting 1.5.42, Navigator 1.1.10).

It guesses GregTech ore veins from the chunks your client has loaded and shows each guess on the map with a
**?**. When you get within 28 blocks of one of the guessed vein's ore blocks, it asks the server through
VisualProspecting's normal "punched an ore" request. The server's answer replaces the guess.

## How it works

1. **Scan** (`scan/`): the client holds every block of a loaded chunk, buried ones included. GT ores keep their
   material in 16-bit metadata (EndlessIDs). Chunks are read a few per tick, nearest first, keeping natural,
   non-small ores.
2. **Guess** (`guess/`): ores are grouped by GT's vein centre chunk (`Utils.mapToCenterOreChunkCoord`) and matched
   against VisualProspecting's ore mixes, like its region-file analysis. Guesses live in their own store: VisualProspecting
   skips the server request when its cache already holds a vein with that ore, so a guess written there would never
   be confirmed.
3. **Confirm** (`confirm/`): one request at a time, spaced by VisualProspecting's request delay plus a margin,
   for a sample ore block within 28 blocks (the server allows 32, measured in 3D). No answer within 6 s counts as
   a failed attempt; three failed attempts mark the guess red.
4. **Reconcile**: `ProspectingNotificationEvent.OreVein` (and a periodic check of VisualProspecting's cache)
   removes guesses the server has confirmed.
5. **Map** (`map/`): a Navigator layer on VisualProspecting's ore vein button, so guesses and confirmed veins show
   together. Hover a guess for details; the Navigator action key (Delete) dismisses it for the session.

## Marker colours

| ? colour | Meaning |
| --- | --- |
| White | Guess, waiting for you to get close |
| Gold | Request sent, waiting for the server |
| Red | Server never confirmed it (wrong guess, or no VisualProspecting data for the area) |

## Build

```
./gradlew build
```

The jar is written to `build/libs/`. Install it into the instance's `mods` folder.
