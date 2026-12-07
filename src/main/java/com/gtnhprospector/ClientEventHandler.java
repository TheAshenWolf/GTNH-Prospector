package com.gtnhprospector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.gtnhprospector.confirm.GuessConfirmer;
import com.gtnhprospector.guess.VeinGuessStore;
import com.gtnhprospector.scan.ChunkOreSummary;
import com.gtnhprospector.scan.OreChunkScanner;
import com.sinthoras.visualprospecting.database.OreVeinPosition;
import com.sinthoras.visualprospecting.database.veintypes.VeinTypeCaching;
import com.sinthoras.visualprospecting.hooks.ProspectingNotificationEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Drives scanning, guessing and confirming from the client tick. */
public final class ClientEventHandler {

    private final OreChunkScanner scanner = new OreChunkScanner();
    private final GuessConfirmer confirmer = new GuessConfirmer();
    private final List<ChunkOreSummary> scanResults = new ArrayList<>();

    /**
     * Veins VisualProspecting just learned. Its network handlers run on the Netty thread, so the event can arrive
     * off the main thread; the queue hands them to the tick.
     */
    private final ConcurrentLinkedQueue<OreVeinPosition> prospectedVeins = new ConcurrentLinkedQueue<>();

    private WorldClient currentWorld;
    private int tickCounter;

    @SubscribeEvent
    public void onVeinProspected(ProspectingNotificationEvent.OreVein event) {
        prospectedVeins.add(event.getPosition());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft minecraft = Minecraft.getMinecraft();
        WorldClient world = minecraft.theWorld;
        EntityClientPlayerMP player = minecraft.thePlayer;
        if (world == null || player == null) {
            currentWorld = null;
            return;
        }
        VeinGuessStore store = VeinGuessStore.INSTANCE;

        // A new WorldClient is created on joining a server and on every dimension change.
        if (world != currentWorld) {
            currentWorld = world;
            scanner.reset();
            confirmer.reset();
            prospectedVeins.clear();
            store.reset(player.dimension, resolveDimensionName(world));
        }

        OreVeinPosition prospectedVein = prospectedVeins.poll();
        while (prospectedVein != null) {
            store.onVeinProspected(prospectedVein);
            prospectedVein = prospectedVeins.poll();
        }

        scanResults.clear();
        int playerChunkX = MathHelper.floor_double(player.posX) >> 4;
        int playerChunkZ = MathHelper.floor_double(player.posZ) >> 4;
        scanner.scanNearestChunks(
            world,
            playerChunkX,
            playerChunkZ,
            minecraft.gameSettings.renderDistanceChunks,
            ProspectorConstants.CHUNKS_SCANNED_PER_TICK,
            scanResults);
        store.addSummaries(scanResults);
        store.processDirtyCenters();

        tickCounter++;
        if (tickCounter % ProspectorConstants.KNOWN_VEIN_SWEEP_INTERVAL_TICKS == 0) {
            store.dropGuessesKnownToVisualProspecting();
        }
        if (tickCounter % ProspectorConstants.CONFIRM_CHECK_INTERVAL_TICKS == 0) {
            confirmer.tick(player, world, store, System.currentTimeMillis());
        }
    }

    /** VisualProspecting filters ore mixes by dimension name; an empty name turns that filter off. */
    private static String resolveDimensionName(World world) {
        String name = world.provider.getDimensionName();
        if (name == null || !VeinTypeCaching.hasVeinsInDimension(name)) return "";
        return name;
    }
}
