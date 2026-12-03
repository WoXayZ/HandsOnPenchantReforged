package com.woxayz.handsonpenchant.client;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Penchant Forge 1.20.1 opens its menu with a buffer of unlocks. Diegesis creates the menu
 * without that buffer, so the bytes are held here for the one call that needs them.
 */
public final class PenchantOpenBuffer {
    private static final ThreadLocal<FriendlyByteBuf> CURRENT = new ThreadLocal<>();

    private PenchantOpenBuffer() {
    }

    public static void use(FriendlyByteBuf buf) {
        CURRENT.set(buf);
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static FriendlyByteBuf get() {
        return CURRENT.get();
    }
}
