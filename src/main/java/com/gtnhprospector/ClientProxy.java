package com.gtnhprospector;

import net.minecraftforge.common.MinecraftForge;

import com.gtnewhorizons.navigator.api.NavigatorApi;
import com.gtnhprospector.guess.VeinGuessStore;
import com.gtnhprospector.map.GuessLayerManager;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

public final class ClientProxy extends CommonProxy {

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        // VisualProspecting registers its layers in preInit, so its ore vein layer already exists here.
        GuessLayerManager guessLayer = GuessLayerManager.createSharingVisualProspectingButton();
        NavigatorApi.registerLayerManager(guessLayer);
        VeinGuessStore.INSTANCE.setChangeListener(guessLayer);

        ClientEventHandler eventHandler = new ClientEventHandler();
        FMLCommonHandler.instance()
            .bus()
            .register(eventHandler);
        MinecraftForge.EVENT_BUS.register(eventHandler);
    }
}
