package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.HeldToolClient;
import com.sketano.prolificpainting.painted.client.PaintedBlockPick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Two key presses NeoForge reports through its input event and Fabric doesn't report at all:
 * the use key (hold-to-paint with the roller, spray can and paint gun) and creative Ctrl + pick
 * block on a painted block (gives the painted block item).
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow
    public LocalPlayer player;

    /** Use key: right where NeoForge fires its event (after vanilla's click delay is set). */
    @Inject(method = "startUseItem", cancellable = true,
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
                    ordinal = 0, shift = At.Shift.AFTER))
    private void prolificpainting$useKey(CallbackInfo ci) {
        if (player != null && !player.isHandsBusy() && HeldToolClient.onUseKey()) ci.cancel();
    }

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void prolificpainting$pickPainted(CallbackInfo ci) {
        if (PaintedBlockPick.tryPick((state, hit, level, pos, picker) -> state.getBlock().getCloneItemStack(level, pos, state))) ci.cancel();
    }
}
