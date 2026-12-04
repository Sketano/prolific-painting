package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.HeldToolClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The use key (hold-to-paint with the roller, spray can and paint gun): NeoForge reports it through
 * its input event; Fabric doesn't report it at all. (Ctrl + pick block on painted blocks uses Fabric
 * API's pick event instead, see ProlificPaintingFabricClient.)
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
}
