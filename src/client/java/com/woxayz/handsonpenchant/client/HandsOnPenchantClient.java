package com.woxayz.handsonpenchant.client;

import com.woxayz.handsonpenchant.HandsOnPenchant;

import archives.tater.penchant.registry.PenchantFlag;
import archives.tater.penchant.registry.PenchantMenus;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.MenuBinding;
import com.pockyl.diegesis.api.station.StationType;

import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;


@Mod.EventBusSubscriber(modid = HandsOnPenchant.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HandsOnPenchantClient {
    public static final String ITEM = "item";
    public static final String LAPIS = "lapis";

    private HandsOnPenchantClient() {
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(HandsOnPenchantClient::register);
    }

    private static void register() {
        Diegesis.station(HandsOnPenchant.id("enchanting_table"))
                .blocks(Blocks.ENCHANTING_TABLE)
                .orientation(StationType.Orientation.PLAYER_FREE)
                .reach(4.5)
                .schema(StationSchema.builder().slots(ITEM, 1).slots(LAPIS, 1).build())
                .menu(MenuBinding.of(PenchantMenus.PENCHANTMENT_MENU.get()).slots(ITEM, 0, 1).slots(LAPIS, 1, 1).build())
                .openWhen((player, pos, state) -> PenchantFlag.REWORKED_TABLE_MENU.isEnabled())
                .register();
        DiegesisClient.registerBehavior(HandsOnPenchant.id("enchanting_table"), view -> new EnchantingBehavior());
    }
}
