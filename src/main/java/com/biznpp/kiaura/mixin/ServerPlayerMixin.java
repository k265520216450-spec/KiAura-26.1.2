package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraSlotHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
    private void kiaura$saveAura(ValueOutput output, CallbackInfo ci) {
        CompoundTag tag = kiaura$data.saveToTag();
        output.store("KiAuraData", CompoundTag.CODEC, tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void kiaura$loadAura(ValueInput input, CallbackInfo ci) {
        input.read("KiAuraData", CompoundTag.CODEC).ifPresent(kiaura$data::loadFromTag);
    }
}
