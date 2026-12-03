package com.woxayz.handsonpenchant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;
import net.neoforged.fml.common.Mod;

@Mod(HandsOnPenchant.MOD_ID)
public class HandsOnPenchant {
    public static final String MOD_ID = "handsonpenchant";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public HandsOnPenchant() {
        LOGGER.info("Hands-On Penchant Reforged is present");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
