package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraSlotHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin implements AuraSlotHolder {
    @Unique
    private final AuraData kiaura$data = new AuraData();

    @Override
    public AuraData kiaura$getAuraData() {
        return kiaura$data;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void kiaura$saveAura(CompoundTag tag, CallbackInfo ci) {
        tag.put("KiAuraData", kiaura$data.saveToTag());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void kiaura$loadAura(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains("KiAuraData")) {
            kiaura$data.loadFromTag(tag.getCompoundOrEmpty("KiAuraData"));
        }
    }
}
