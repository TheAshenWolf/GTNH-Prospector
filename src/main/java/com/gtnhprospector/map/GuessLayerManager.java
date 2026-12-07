package com.gtnhprospector.map;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import com.gtnewhorizons.navigator.api.journeymap.waypoints.JMWaypointManager;
import com.gtnewhorizons.navigator.api.model.SupportedMods;
import com.gtnewhorizons.navigator.api.model.layers.InteractableLayerManager;
import com.gtnewhorizons.navigator.api.model.layers.LayerRenderer;
import com.gtnewhorizons.navigator.api.model.layers.UniversalInteractableRenderer;
import com.gtnewhorizons.navigator.api.model.locations.ILocationProvider;
import com.gtnewhorizons.navigator.api.model.waypoints.WaypointManager;
import com.gtnewhorizons.navigator.api.xaero.waypoints.XaeroWaypointManager;
import com.gtnhprospector.guess.IGuessChangeListener;
import com.gtnhprospector.guess.VeinGuess;
import com.gtnhprospector.guess.VeinGuessStore;
import com.sinthoras.visualprospecting.integration.model.buttons.OreVeinButtonManager;
import com.sinthoras.visualprospecting.integration.model.layers.OreVeinLayerManager;

/**
 * Map layer for guesses. It shares VisualProspecting's ore vein button, so guesses and confirmed veins show
 * together: Navigator allows only one active button at a time.
 */
public final class GuessLayerManager extends InteractableLayerManager implements IGuessChangeListener {

    private GuessLayerManager() {
        super(OreVeinButtonManager.instance);
    }

    /**
     * Creates the layer on VisualProspecting's button. A button keeps a single layer callback and this layer's
     * constructor replaces VisualProspecting's, so both layers are chained back onto it here.
     */
    public static GuessLayerManager createSharingVisualProspectingButton() {
        // Touching the instance first guarantees VisualProspecting's layer registered its callback before ours.
        OreVeinLayerManager visualProspectingLayer = OreVeinLayerManager.instance;
        GuessLayerManager guessLayer = new GuessLayerManager();
        OreVeinButtonManager.instance.setLayerNotify(toEnable -> {
            visualProspectingLayer.onLayerToggled(toEnable);
            visualProspectingLayer.forceRefresh();
            guessLayer.onLayerToggled(toEnable);
            guessLayer.forceRefresh();
        });
        return guessLayer;
    }

    @Override
    protected LayerRenderer addLayerRenderer(InteractableLayerManager manager, SupportedMods mod) {
        return new UniversalInteractableRenderer(manager)
            .withRenderStep(location -> new GuessRenderStep((GuessLocation) location));
    }

    @Override
    protected WaypointManager addWaypointManager(InteractableLayerManager manager, SupportedMods mod) {
        switch (mod) {
            case JourneyMap:
                return new JMWaypointManager(manager);
            case XaeroWorldMap:
                return new XaeroWaypointManager(manager, "?");
            default:
                return null;
        }
    }

    @Override
    protected Collection<? extends ILocationProvider> generateVisibleLocations(int minBlockX, int minBlockZ,
        int maxBlockX, int maxBlockZ, int dimension) {
        VeinGuessStore store = VeinGuessStore.INSTANCE;
        if (store.getDimensionId() != dimension) return Collections.emptyList();

        List<GuessLocation> locations = new ArrayList<>();
        for (VeinGuess guess : store.getGuesses()) {
            GuessLocation location = new GuessLocation(guess);
            double blockX = location.getBlockX();
            double blockZ = location.getBlockZ();
            if (blockX >= minBlockX && blockX <= maxBlockX && blockZ >= minBlockZ && blockZ <= maxBlockZ) {
                locations.add(location);
            }
        }
        return locations;
    }

    @Override
    public void onGuessChanged(int dimensionId, int centerChunkX, int centerChunkZ) {
        // Navigator keeps the first location object per chunk; dropping it makes the next recache build a new one.
        invalidateLocation(dimensionId, centerChunkX, centerChunkZ);
    }

    @Override
    public void onAllGuessesCleared() {
        clearFullCache();
        forceRefresh();
    }
}
