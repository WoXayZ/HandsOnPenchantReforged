package com.woxayz.handsonpenchant.mixin;

import java.util.Optional;

import com.woxayz.handsonpenchant.HandsOnPenchant;

import archives.tater.penchant.registry.PenchantFlag;

import com.pockyl.diegesis.api.station.StationType;
import com.pockyl.diegesis.impl.StationRegistry;
import com.pockyl.diegesis.impl.client.DiegesisClientRuntime;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Diegesis keeps the first station registered on a block, and does not try the next one when that station's
 * {@code openWhen} says no. Hands-On Vanilla registers the enchanting table first. This pick still asks every station,
 * and prefers ours while Penchant's table rework is on. With the rework off, Hands-On Vanilla keeps the table.
 */
@Mixin(value = DiegesisClientRuntime.class, remap = false)
public class DiegesisPickMixin {
    private static Player player;
    private static BlockPos pos;

    @Inject(method = "onUseBlock", at = @At("HEAD"))
    private static void onUse(LocalPlayer user, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<?> cir) {
        arm(user, hit.getBlockPos());
    }

    @Inject(method = "beforeUseBlock", at = @At("HEAD"))
    private static void beforeUse(LocalPlayer user, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<?> cir) {
        arm(user, hit.getBlockPos());
    }

    @Inject(method = "goOver", at = @At("HEAD"))
    private static void goOver(BlockPos target, float seconds, CallbackInfoReturnable<Boolean> cir) {
        arm(Minecraft.getInstance().player, target);
    }

    @Redirect(
            method = {"onUseBlock", "beforeUseBlock", "goOver"},
            at = @At(value = "INVOKE", target = "Lcom/pockyl/diegesis/impl/StationRegistry;find(Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;")
    )
    private static Optional<StationType> pick(BlockState state) {
        StationType ours = null;
        StationType other = null;
        for (StationType type : StationRegistry.all()) {
            if (!type.matches(state) || !opens(type, state)) continue;
            if (HandsOnPenchant.MOD_ID.equals(type.id().getNamespace())) {
                if (ours == null) ours = type;
            } else if (other == null) {
                other = type;
            }
        }
        if (PenchantFlag.REWORKED_TABLE_MENU.isEnabled() && ours != null) return Optional.of(ours);
        if (other != null) return Optional.of(other);
        return ours == null ? Optional.empty() : Optional.of(ours);
    }

    private static void arm(Player user, BlockPos at) {
        player = user;
        pos = at;
    }

    private static boolean opens(StationType type, BlockState state) {
        if (player == null || pos == null) return true;
        try {
            return type.openCondition().test(player, pos, state);
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
