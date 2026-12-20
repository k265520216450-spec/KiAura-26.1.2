package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.server.AuraServerHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void kiaura$reapplyAfterRespawn(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        AuraServerHandler.tickPlayer((ServerPlayer) (Object) this);
    }
}
