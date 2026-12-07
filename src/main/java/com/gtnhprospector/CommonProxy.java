package com.gtnhprospector;

import cpw.mods.fml.common.event.FMLPostInitializationEvent;

/** Dedicated servers load nothing: the mod is client-only. */
public class CommonProxy {

    public void postInit(FMLPostInitializationEvent event) {}
}
