package com.woxayz.handsonpenchant.mixin;

import com.woxayz.handsonpenchant.client.PenchantOpenBuffer;

import archives.tater.penchant.menu.PenchantmentMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Diegesis builds the menu with no buffer. Penchant's unlocks, book count and grindstone flag travel in the
 * Forge open packet, so that buffer is used for this one call.
 */
@Mixin(value = PenchantmentMenu.class, remap = false)
public class PenchantMenuOpenMixin {
    @ModifyVariable(method = "fromNetwork", at = @At("HEAD"), argsOnly = true)
    private static FriendlyByteBuf openBuffer(FriendlyByteBuf buf) {
        return buf != null ? buf : PenchantOpenBuffer.get();
    }
}
