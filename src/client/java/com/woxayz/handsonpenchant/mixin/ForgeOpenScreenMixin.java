package com.woxayz.handsonpenchant.mixin;

import com.woxayz.handsonpenchant.client.PenchantOpenBuffer;

import com.pockyl.diegesis.impl.client.menu.MenuSession;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.network.PlayMessages;

/**
 * Penchant Forge opens its menu with Forge's own container packet, not the vanilla open-screen packet
 * Diegesis listens for. When a station is waiting for that menu, keep Diegesis's scene and skip the GUI.
 */
@Mixin(value = PlayMessages.OpenContainer.class, remap = false)
public class ForgeOpenScreenMixin {
    @Inject(method = "lambda$handle$0", at = @At("HEAD"), cancellable = true)
    private static void takeStationMenu(PlayMessages.OpenContainer message, MenuScreens.ScreenConstructor<?, ?> factory, CallbackInfo ci) {
        PenchantOpenBuffer.use(message.getAdditionalData());
        boolean taken;
        try {
            taken = MenuSession.get().onOpenScreen(message.getType(), message.getWindowId());
        } finally {
            PenchantOpenBuffer.clear();
        }
        if (taken) ci.cancel();
    }
}
