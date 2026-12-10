package com.macro.mixin;

import com.macro.MacroMod;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class ClickSlotMixin {
    @Inject(method = "clickSlot", at = @At("HEAD"))
    private void macro$record(int syncId, int slotId, int button, SlotActionType type, PlayerEntity player, CallbackInfo ci) {
        MacroMod.engine.recordClick(slotId, button, type, player);
    }
}
