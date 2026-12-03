package com.woxayz.handsonpenchant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.Mod;

@Mod(HandsOnPenchant.MOD_ID)
public class HandsOnPenchant {
    public static final String MOD_ID = "handsonpenchant";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public HandsOnPenchant() {
        LOGGER.info("Hands-On Penchant Reforged is present");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
