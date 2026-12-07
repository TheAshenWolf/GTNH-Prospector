package com.gtnhprospector;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

@Mod(
    modid = GTNHProspector.MOD_ID,
    version = Tags.VERSION,
    name = "GTNH Prospector",
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:gregtech;required-after:visualprospecting;required-after:navigator")
public final class GTNHProspector {

    public static final String MOD_ID = "gtnhprospector";
    public static final Logger LOG = LogManager.getLogger(MOD_ID);

    @SidedProxy(clientSide = "com.gtnhprospector.ClientProxy", serverSide = "com.gtnhprospector.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }
}
