package com.gtnhprospector.map;

import java.util.List;

import net.minecraft.client.resources.I18n;

import com.gtnewhorizons.navigator.api.model.locations.IWaypointAndLocationProvider;
import com.gtnewhorizons.navigator.api.model.waypoints.Waypoint;
import com.gtnhprospector.guess.VeinGuess;
import com.sinthoras.visualprospecting.Utils;
import com.sinthoras.visualprospecting.database.veintypes.VeinType;
import com.sinthoras.visualprospecting.database.veintypes.VeinTypeCaching;

import gregtech.api.enums.OrePrefixes;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.IOreMaterial;
import gregtech.api.util.LightingHelper;

/** One guess on the map, placed where VisualProspecting would draw the confirmed vein. */
public final class GuessLocation implements IWaypointAndLocationProvider {

    /** VisualProspecting's waypoint height for veins. */
    private static final int WAYPOINT_BLOCK_Y = 65;

    private final VeinGuess guess;
    private final String name;
    private final IIconContainer oreIcon;
    private final int color;
    private boolean isActiveAsWaypoint;

    public GuessLocation(VeinGuess guess) {
        this.guess = guess;
        name = buildName(guess.getCandidates());
        IOreMaterial displayOre = guess.getDisplayOre();
        oreIcon = displayOre == null ? null : displayOre.getTextureSet().mTextures[OrePrefixes.ore.getTextureIndex()];
        color = displayOre == null ? 0xFFFFFF : LightingHelper.getColor(displayOre.getRGBA());
    }

    public VeinGuess getGuess() {
        return guess;
    }

    /** Candidate vein names, or "Unknown vein" when no ore mix matched. */
    public String getName() {
        return name;
    }

    public IIconContainer getOreIcon() {
        return oreIcon;
    }

    public int getColor() {
        return color;
    }

    /**
     * True when the map search matches this guess, or no search is active. VisualProspecting's search marks matching
     * vein types (all of them when the search is empty), so a guess matches when one of its candidates is marked, or,
     * without candidates, when any vein holding its ore is.
     */
    public boolean isSearchMatch() {
        List<VeinType> veinTypes = guess.getCandidates();
        if (veinTypes.isEmpty()) {
            IOreMaterial displayOre = guess.getDisplayOre();
            if (displayOre == null) return true;
            veinTypes = VeinTypeCaching.getVeinTypesForOre(displayOre);
            if (veinTypes == null) return true;
        }
        for (int i = 0, count = veinTypes.size(); i < count; i++) {
            if (veinTypes.get(i)
                .isHighlighted()) return true;
        }
        return false;
    }

    @Override
    public int getDimensionId() {
        return guess.dimensionId;
    }

    @Override
    public double getBlockX() {
        return Utils.coordChunkToBlock(guess.centerChunkX) + 8 + 0.5;
    }

    @Override
    public double getBlockZ() {
        return Utils.coordChunkToBlock(guess.centerChunkZ) + 8 + 0.5;
    }

    @Override
    public Waypoint toWaypoint() {
        return new Waypoint(
            Utils.coordChunkToBlock(guess.centerChunkX) + 8,
            WAYPOINT_BLOCK_Y,
            Utils.coordChunkToBlock(guess.centerChunkZ) + 8,
            guess.dimensionId,
            I18n.format("gtnhprospector.waypoint", name),
            color);
    }

    @Override
    public boolean isActiveAsWaypoint() {
        return isActiveAsWaypoint;
    }

    @Override
    public void onWaypointCleared() {
        isActiveAsWaypoint = false;
    }

    @Override
    public void onWaypointUpdated(Waypoint waypoint) {
        isActiveAsWaypoint = waypoint.dimensionId == guess.dimensionId
            && waypoint.blockX == Utils.coordChunkToBlock(guess.centerChunkX) + 8
            && waypoint.blockZ == Utils.coordChunkToBlock(guess.centerChunkZ) + 8;
    }

    private static String buildName(List<VeinType> candidates) {
        int candidateCount = candidates.size();
        if (candidateCount == 0) return I18n.format("gtnhprospector.guess.unknown");
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < candidateCount; i++) {
            if (i > 0) builder.append(" / ");
            builder.append(
                candidates.get(i)
                    .getVeinName());
        }
        return builder.toString();
    }
}
